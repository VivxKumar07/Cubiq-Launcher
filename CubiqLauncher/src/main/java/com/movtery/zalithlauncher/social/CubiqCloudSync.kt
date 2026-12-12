package com.movtery.zalithlauncher.social

import android.content.Context
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.AccountType
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.wardrobe.SkinModelType
import com.movtery.zalithlauncher.game.account.wardrobe.getLocalUUIDWithSkinModel
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.ui.screens.content.minecraft.MillidaWardrobeCatalog
import com.movtery.zalithlauncher.ui.theme.CubiqCustomizationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Syncs Cubiq user customizations, wardrobe (skins/capes/cosmetics), and key launcher toggles
 * to/from the user's Supabase Auth user_metadata whenever signed in with a Cubiq account.
 */
object CubiqCloudSync {
    private const val PREFS_SYNC = "cubiq_cloud_sync_meta"
    private const val KEY_UPDATED_AT = "last_updated_at"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pushJob: Job? = null
    @Volatile
    internal var appContext: Context? = null
    @Volatile
    private var suppressPush = false

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /**
     * Ensures a Room Account exists and is selected for the signed-in Cubiq ID so Play,
     * Skins, Capes, Java Edition, and Rust Edition all recognize the Cubiq account.
     */
    fun ensureLinkedRoomAccount(session: CubiqSocialSession, selectIfUnsetOrCubiq: Boolean = true) {
        val uniqueId = "cubiq-${session.userId}"
        val existing = AccountsManager.accountsFlow.value.find { it.uniqueUUID == uniqueId }
        val target = if (existing != null) {
            if (existing.username != session.username) {
                existing.username = session.username
                existing.profileId = getLocalUUIDWithSkinModel(session.username, existing.skinModelType)
                AccountsManager.saveAccount(existing)
            }
            existing
        } else {
            val created = Account(
                uniqueUUID = uniqueId,
                username = session.username,
                profileId = getLocalUUIDWithSkinModel(session.username, SkinModelType.NONE),
                accountType = AccountType.LOCAL.tag,
            )
            AccountsManager.saveAccount(created)
            created
        }
        val current = AccountsManager.currentAccountFlow.value
        if (selectIfUnsetOrCubiq && (current == null || current.uniqueUUID.startsWith("cubiq-"))) {
            AccountsManager.setCurrentAccount(target)
        }
    }

    fun notifyChanged(context: Context? = appContext) {
        if (suppressPush) return
        val ctx = context?.applicationContext ?: appContext ?: return
        appContext = ctx
        val now = System.currentTimeMillis()
        ctx.getSharedPreferences(PREFS_SYNC, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_UPDATED_AT, now)
            .apply()

        val session = CubiqSessionStore.session.value ?: return
        pushJob?.cancel()
        pushJob = scope.launch {
            delay(1200L)
            val payload = buildSyncPayload(ctx, now)
            CubiqFriendsClient.pushCloudSync(session, payload)
        }
    }

    fun pullAndApply(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        val session = CubiqSessionStore.session.value ?: return
        ensureLinkedRoomAccount(session, selectIfUnsetOrCubiq = true)

        scope.launch {
            val remote = CubiqFriendsClient.pullCloudSync(session).getOrNull()
            val localTs = ctx.getSharedPreferences(PREFS_SYNC, Context.MODE_PRIVATE)
                .getLong(KEY_UPDATED_AT, 0L)
            val remoteTs = remote?.optLong("updatedAt", 0L) ?: 0L

            if (remote != null && remoteTs > localTs) {
                suppressPush = true
                try {
                    applySyncPayload(ctx, remote)
                    ctx.getSharedPreferences(PREFS_SYNC, Context.MODE_PRIVATE)
                        .edit()
                        .putLong(KEY_UPDATED_AT, remoteTs)
                        .apply()
                } finally {
                    suppressPush = false
                }
            } else if (remote == null || remoteTs == 0L) {
                val ts = if (localTs > 0L) localTs else System.currentTimeMillis()
                val payload = buildSyncPayload(ctx, ts)
                CubiqFriendsClient.pushCloudSync(session, payload)
            }
        }
    }

    private fun buildSyncPayload(context: Context, updatedAt: Long): JSONObject {
        val customJson = CubiqCustomizationManager.exportSyncJson()
        val wardrobePrefs = context.getSharedPreferences("cubiq_millida_wardrobe", Context.MODE_PRIVATE)
        val wardrobeJson = JSONObject().apply {
            put("anim_cape_id", wardrobePrefs.getString("anim_cape_id", "").orEmpty())
            put("anim_cape_url", wardrobePrefs.getString("anim_cape_url", "").orEmpty())
            put("equipped_cosmetics_json", wardrobePrefs.getString("equipped_cosmetics_json", "").orEmpty())
            put("guest_skin_url", wardrobePrefs.getString("guest_skin_url", "").orEmpty())
            put("guest_skin_slim", wardrobePrefs.getBoolean("guest_skin_slim", false))
        }
        val settingsJson = JSONObject().apply {
            put("resolutionRatio", AllSettings.resolutionRatio.getValue())
            put("ramAllocation", AllSettings.ramAllocation.getValue() ?: -1)
            put("mouseControlMode", AllSettings.mouseControlMode.getValue().name)
            put("horizonMouseControlMode", AllSettings.horizonMouseControlMode.getValue().name)
            put("customCursorPack", AllSettings.customCursorPack.getValue())
            put("hudScreenCaptureTools", AllSettings.hudScreenCaptureTools.getValue())
            put("showThermalHud", AllSettings.showThermalHud.getValue())
            put("showMenuBall", AllSettings.showMenuBall.getValue())
            put("gyroscopeControl", AllSettings.gyroscopeControl.getValue())
            put("autoHideTouchOnExternalInput", AllSettings.autoHideTouchOnExternalInput.getValue())
        }
        return JSONObject().apply {
            put("updatedAt", updatedAt)
            put("customizations", customJson)
            put("wardrobe", wardrobeJson)
            put("settings", settingsJson)
        }
    }

    private suspend fun applySyncPayload(context: Context, root: JSONObject) {
        root.optJSONObject("customizations")?.let { customJson ->
            CubiqCustomizationManager.importSyncJson(customJson)
        }
        root.optJSONObject("settings")?.let { s ->
            if (s.has("resolutionRatio")) AllSettings.resolutionRatio.save(s.optInt("resolutionRatio", 100))
            val ram = s.optInt("ramAllocation", -1)
            if (ram >= 256) AllSettings.ramAllocation.save(ram)
            s.optString("mouseControlMode").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { com.movtery.zalithlauncher.setting.enums.MouseControlMode.valueOf(raw) }
                    .getOrNull()?.let { AllSettings.mouseControlMode.save(it) }
            }
            s.optString("horizonMouseControlMode").takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { com.movtery.zalithlauncher.setting.enums.MouseControlMode.valueOf(raw) }
                    .getOrNull()?.let { AllSettings.horizonMouseControlMode.save(it) }
            }
            s.optString("customCursorPack").takeIf { it.isNotBlank() }?.let {
                AllSettings.customCursorPack.save(it)
            }
            if (s.has("hudScreenCaptureTools")) AllSettings.hudScreenCaptureTools.save(s.optBoolean("hudScreenCaptureTools", true))
            if (s.has("showThermalHud")) AllSettings.showThermalHud.save(s.optBoolean("showThermalHud", true))
            if (s.has("showMenuBall")) AllSettings.showMenuBall.save(s.optBoolean("showMenuBall", true))
            if (s.has("gyroscopeControl")) AllSettings.gyroscopeControl.save(s.optBoolean("gyroscopeControl", false))
            if (s.has("autoHideTouchOnExternalInput")) AllSettings.autoHideTouchOnExternalInput.save(s.optBoolean("autoHideTouchOnExternalInput", true))
        }
        root.optJSONObject("wardrobe")?.let { w ->
            val prefs = context.getSharedPreferences("cubiq_millida_wardrobe", Context.MODE_PRIVATE)
            prefs.edit()
                .putString("anim_cape_id", w.optString("anim_cape_id", ""))
                .putString("anim_cape_url", w.optString("anim_cape_url", ""))
                .putString("equipped_cosmetics_json", w.optString("equipped_cosmetics_json", ""))
                .putString("guest_skin_url", w.optString("guest_skin_url", ""))
                .putBoolean("guest_skin_slim", w.optBoolean("guest_skin_slim", false))
                .apply()
            MillidaWardrobeCatalog.restoreSavedWardrobe(context)
            val skinUrl = w.optString("guest_skin_url", "")
            val acc = AccountsManager.currentAccountFlow.value
            if (skinUrl.startsWith("http") && acc != null) {
                MillidaWardrobeCatalog.downloadBitmapToFile(skinUrl, acc.getSkinFile())
                AccountsManager.refreshWardrobe()
            }
        }
    }
}

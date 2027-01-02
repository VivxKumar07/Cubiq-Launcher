package io.github.juanluci.starling;

import com.movtery.zalithlauncher.R;

import android.Manifest;
import android.app.AlertDialog;
import android.app.NativeActivity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CombinedVibration;
import android.os.Environment;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.provider.DocumentsContract;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.InputDevice;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.ViewTreeObserver;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.system.ErrnoException;
import android.system.Os;
import java.io.File;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.security.Key;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * The game runs in libsunrise_android (NativeActivity); this only does what the NDK cannot:
 * tells the game where its folder is (Starling in shared storage once the player allows it), hides the
 * system bars, keeps the screen on while the game is in front, tells the game how tall the
 * on-screen keyboard is (it no longer shrinks the window since edge-to-edge) and where the
 * camera cutout reaches into the window, and ends the process with the activity, since the
 * game's event loop cannot start twice in one process.
 * The game calls the public methods from its own thread (android_lib.rs): the file manager, the
 * file picker, the clipboard, the keyboard's editor (TextMirror), the browser, the keystore, the
 * mouse's capture and the controllers' makers and motors.
 */
public class StarlingActivity extends NativeActivity {
    private DisplayPreferences displayPreferences;
    private static final int PICK_FILE = 1;
    /** Horizon Android's folder picked: its worlds and packs come over (SunriseImport). */
    private static final int PICK_SUNRISE = 2;
    /** Android's answer to the permissions the running build's mods need. */
    private static final int MOD_PERMISSIONS = 3;
    /** The launcher's file picker (Horizon Android's): its answer goes to nativeDocumentResult. */
    private static final int PICK_DOCUMENT = 4101;

    /** The build with native mods this game runs (loadGame), or null for the APK's own. */
    private File modBuild;

    /** The build with native mods loaded in place of the APK's library (android_lib.rs). */
    private static final String GAME_LIBRARY = "STARLING_GAME_LIBRARY";
    /** This install of the APK (NativeMods.stamp), for game/native_builds.rs. */
    private static final String APK_STAMP = "STARLING_APK";

    /**
     * Loads the game library with this class loader, so the native methods resolve: a build with
     * native mods when one is chosen (NativeMods), else the APK's own. NativeActivity then loads
     * the APK's library, whose entry point (starling_on_create, android_lib.rs) hands over to the
     * build named by GAME_LIBRARY, the very library loaded here.
     */
    private void loadGame() {
        // The game's thread (android_main, which android-activity starts with std's default 2 MiB
        // stack) builds the game and the world renderer in frames of about a megabyte each since
        // Sunrise of 2026-11, past that stack's end. Rust's threads take this size unless they ask
        // for one, and std reads it once, at the first thread: before the library is loaded. As
        // Linux gives a desktop game's main thread; the player's own setting is kept.
        try {
            Os.setenv("RUST_MIN_STACK",
                    android.os.Process.is64Bit() ? "16777216" : "8388608", false);
        } catch (ErrnoException e) {
            // std's default then.
        }
        String stamp = NativeMods.stamp(this);
        if (stamp != null) {
            try {
                // The game writes it beside the builds it downloads, and tells an old build by it.
                Os.setenv(APK_STAMP, stamp, true);
            } catch (ErrnoException e) {
                // The game then marks no build as made for this install: none loads.
            }
        }
        File build = NativeMods.chosen(this, versionName());
        if (build != null) {
            try {
                Os.setenv(GAME_LIBRARY, build.getPath(), true);
                System.load(build.getPath());
                modBuild = build;
                return;
            } catch (UnsatisfiedLinkError | ErrnoException e) {
                try {
                    Os.unsetenv(GAME_LIBRARY);
                } catch (ErrnoException ignored) {
                    // Nothing was set.
                }
                NativeMods.failed(this, e.getMessage());
            }
        }
        System.loadLibrary("sunrise_android");
    }

    /** The keyboard's height in window pixels, 0 when it is hidden (android_lib.rs). */
    private static native void onImeHeight(int pixels);

    /** How far the camera cutout reaches into the window from each edge, in window pixels;
     *  all 0 without one, and before Android 9 (android_lib.rs). */
    private static native void onSafeInsets(int left, int top, int right, int bottom);

    /** The game folder in shared storage, or null to keep it in the app's own files. */
    private static native void onStorage(String folder);

    /** Android took back the pointer the game had captured (android_lib.rs). */
    private static native void onPointerCaptureLost();

    /** The launcher's picker answered: its request, its result code and the document (android_lib.rs). */
    private native void nativeDocumentResult(int request, int result, String uri);

    /** The game holds the pointer (capturePointer); on the UI thread only. */
    private boolean pointerWanted;

    private ClipboardManager clipboard;

    /** The game has drawn: the window may show (firstFrame). */
    private volatile boolean drawn;

    /** Shared storage's Starling folder when the player allowed the app to use it, else null:
     *  StarlingDev for Starling Dev (build_apk.py --dev) and StarlingPreview for Starling Preview
     *  (--preview), which keep out of the release's. */
    static String sharedFolder(Context context) {
        boolean allowed = Build.VERSION.SDK_INT >= 30
                ? Environment.isExternalStorageManager()
                : context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        == PackageManager.PERMISSION_GRANTED;
        String id = context.getPackageName();
        String name = id.endsWith(".dev") ? "StarlingDev"
                : id.endsWith(".preview") ? "StarlingPreview" : "Starling";
        return allowed
                ? new File(Environment.getExternalStorageDirectory(), name).getPath()
                : null;
    }

    public void openDiagnostics() {
        runOnUiThread(new Runnable() {
            @Override public void run() { startActivity(new Intent(StarlingActivity.this, DiagnosticsActivity.class)); }
        });
    }

    /** Only the explicitly exported diagnostic ZIP is shared; no app data directory grant. */
    public void shareDiagnostic(final String name) {
        if (!name.matches("starling-diagnostics-[0-9]+\\.zip")) return;
        runOnUiThread(new Runnable() {
            @Override public void run() {
                Uri uri = Uri.parse("content://" + getPackageName() + ".updates/diagnostics/" + name);
                Intent send = new Intent(Intent.ACTION_SEND).setType("application/zip");
                send.putExtra(Intent.EXTRA_STREAM, uri);
                send.setClipData(ClipData.newRawUri("diagnostic report", uri));
                send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try { startActivity(Intent.createChooser(send, null)); }
                catch (ActivityNotFoundException e) { android.util.Log.w("starling", "No report sharing activity", e); }
            }
        });
    }

    private android.app.Dialog cubiqSetupDialog;
    private android.widget.TextView cubiqSetupStatus;
    private android.widget.TextView cubiqSetupMeta;
    private android.widget.ProgressBar cubiqSetupBar;
    private android.widget.Button cubiqSetupRetry;
    private final android.os.Handler cubiqOverlayHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean cubiqOverlayActive = false;
    private boolean cubiqSetupMode = false;
    private android.animation.ObjectAnimator cubiqPulseAnim;

    private void applyCubiqAccountEnv() {
        Intent intent = getIntent();
        if (intent == null) return;
        String name = intent.getStringExtra("EXTRA_CUBIQ_PLAYER_NAME");
        String uuid = intent.getStringExtra("EXTRA_CUBIQ_PLAYER_UUID");
        String token = intent.getStringExtra("EXTRA_CUBIQ_ACCESS_TOKEN");
        String type = intent.getStringExtra("EXTRA_CUBIQ_ACCOUNT_TYPE");
        try {
            if (name != null && !name.isEmpty()) Os.setenv("CUBIQ_PLAYER_NAME", name, true);
            if (uuid != null) Os.setenv("CUBIQ_PLAYER_UUID", uuid, true);
            if (token != null) Os.setenv("CUBIQ_ACCESS_TOKEN", token, true);
            if (type != null) Os.setenv("CUBIQ_ACCOUNT_TYPE", type, true);
        } catch (ErrnoException ignored) {
        }
    }

    private void maybeShowCubiqSetupOverlay() {
        File resourcesManifest = new File(new File(getFilesDir(), "resources"), "sunrise-resources.json");
        cubiqSetupMode = !resourcesManifest.isFile();
        cubiqOverlayActive = true;
        int bgColor = 0xFF121318;
        int cardColor = 0xFF1B1D24;
        int accent = 0xFF22C55E;

        android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        root.setBackgroundColor(bgColor);
        root.setClickable(true);
        root.setFocusable(true);

        android.widget.LinearLayout card = new android.widget.LinearLayout(this);
        card.setOrientation(android.widget.LinearLayout.VERTICAL);
        card.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        card.setPadding(pad, pad, pad, pad);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(cardColor);
        cardBg.setCornerRadius(16 * getResources().getDisplayMetrics().density);
        cardBg.setStroke((int) (1.5f * getResources().getDisplayMetrics().density), 0xFF2E323D);
        card.setBackground(cardBg);

        android.widget.ImageView icon = new android.widget.ImageView(this);
        icon.setImageResource(R.drawable.img_cubiq_emblem);
        int iconSize = (int) (64 * getResources().getDisplayMetrics().density);
        android.widget.LinearLayout.LayoutParams iconLp = new android.widget.LinearLayout.LayoutParams(iconSize, iconSize);
        iconLp.bottomMargin = (int) (12 * getResources().getDisplayMetrics().density);
        card.addView(icon, iconLp);

        // Gentle breathing pulse animation while Minecraft Cubiq Edition loads.
        cubiqPulseAnim = android.animation.ObjectAnimator.ofFloat(icon, "alpha", 1.0f, 0.55f);
        cubiqPulseAnim.setDuration(850);
        cubiqPulseAnim.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        cubiqPulseAnim.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        cubiqPulseAnim.start();

        android.widget.TextView title = new android.widget.TextView(this);
        title.setText("Minecraft Cubiq Edition");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(title);

        cubiqSetupStatus = new android.widget.TextView(this);
        cubiqSetupStatus.setText(cubiqSetupMode ? "Setting up 26.3 for first launch..." : "Loading Minecraft Cubiq Edition (26.3)...");
        cubiqSetupStatus.setTextColor(0xFFD1D5DB);
        cubiqSetupStatus.setTextSize(13);
        android.widget.LinearLayout.LayoutParams statusLp = new android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = (int) (8 * getResources().getDisplayMetrics().density);
        statusLp.bottomMargin = (int) (14 * getResources().getDisplayMetrics().density);
        card.addView(cubiqSetupStatus, statusLp);

        cubiqSetupBar = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        cubiqSetupBar.setMax(1000);
        cubiqSetupBar.setIndeterminate(true);
        cubiqSetupBar.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(accent));
        cubiqSetupBar.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
        int barW = (int) (320 * getResources().getDisplayMetrics().density);
        int barH = (int) (8 * getResources().getDisplayMetrics().density);
        card.addView(cubiqSetupBar, new android.widget.LinearLayout.LayoutParams(barW, barH));

        cubiqSetupMeta = new android.widget.TextView(this);
        cubiqSetupMeta.setText(cubiqSetupMode ? "One-time setup" : "Preparing textures & world engine...");
        cubiqSetupMeta.setTextColor(0xFF9CA3AF);
        cubiqSetupMeta.setTextSize(11);
        android.widget.LinearLayout.LayoutParams metaLp = new android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        metaLp.topMargin = (int) (8 * getResources().getDisplayMetrics().density);
        card.addView(cubiqSetupMeta, metaLp);

        cubiqSetupRetry = new android.widget.Button(this);
        cubiqSetupRetry.setText("Retry");
        cubiqSetupRetry.setVisibility(View.GONE);
        cubiqSetupRetry.setOnClickListener(v -> {
            try {
                new File(getFilesDir(), "cubiq-setup-retry").createNewFile();
            } catch (Exception ignored) {
            }
            cubiqSetupRetry.setVisibility(View.GONE);
            cubiqSetupStatus.setText("Retrying setup...");
            cubiqSetupBar.setIndeterminate(true);
        });
        android.widget.LinearLayout.LayoutParams retryLp = new android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        retryLp.topMargin = (int) (12 * getResources().getDisplayMetrics().density);
        card.addView(cubiqSetupRetry, retryLp);

        android.widget.FrameLayout.LayoutParams cardLp = new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.CENTER);
        root.addView(card, cardLp);

        cubiqSetupDialog = new android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        cubiqSetupDialog.setContentView(root);
        cubiqSetupDialog.setCancelable(false);
        if (cubiqSetupDialog.getWindow() != null) {
            cubiqSetupDialog.getWindow().setLayout(
                    android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.MATCH_PARENT);
            cubiqSetupDialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        cubiqSetupDialog.show();
        if (cubiqSetupMode) {
            cubiqOverlayHandler.postDelayed(cubiqOverlayPoll, 250);
        }
    }

    private final Runnable cubiqOverlayPoll = new Runnable() {
        @Override
        public void run() {
            if (!cubiqOverlayActive || cubiqSetupDialog == null) return;
            File resourcesManifest = new File(new File(getFilesDir(), "resources"), "sunrise-resources.json");
            File progressFile = new File(getFilesDir(), "cubiq-setup-progress.json");
            if (progressFile.isFile()) {
                try {
                    java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                    try (java.io.FileInputStream fis = new java.io.FileInputStream(progressFile)) {
                        byte[] buf = new byte[4096];
                        int n;
                        while ((n = fis.read(buf)) > 0) bos.write(buf, 0, n);
                    }
                    org.json.JSONObject json = new org.json.JSONObject(bos.toString("UTF-8"));
                    String stage = json.optString("stage", "");
                    String label = json.optString("label", "Preparing...");
                    long done = json.optLong("done", 0);
                    long total = json.optLong("total", 0);
                    int files = json.optInt("files", 0);
                    int filesTotal = json.optInt("files_total", 0);

                    cubiqSetupStatus.setText(label);
                    if ("failed".equals(stage)) {
                        cubiqSetupBar.setIndeterminate(false);
                        cubiqSetupRetry.setVisibility(View.VISIBLE);
                        cubiqSetupMeta.setText("Tap Retry to continue");
                    } else if (total > 0) {
                        cubiqSetupRetry.setVisibility(View.GONE);
                        cubiqSetupBar.setIndeterminate(false);
                        int permille = (int) Math.min(1000, (done * 1000L) / total);
                        cubiqSetupBar.setProgress(permille);
                        long doneMb = done / (1024L * 1024L);
                        long totalMb = total / (1024L * 1024L);
                        cubiqSetupMeta.setText(filesTotal > 0
                                ? (doneMb + " / " + totalMb + " MB  •  " + files + " / " + filesTotal + " files")
                                : (doneMb + " / " + totalMb + " MB"));
                    } else {
                        cubiqSetupRetry.setVisibility(View.GONE);
                        cubiqSetupBar.setIndeterminate(true);
                        cubiqSetupMeta.setText("One-time setup");
                    }
                    if ("done".equals(stage) && resourcesManifest.isFile()) {
                        dismissCubiqSetupOverlay();
                        return;
                    }
                } catch (Exception ignored) {
                }
            }
            if (resourcesManifest.isFile() && drawn) {
                dismissCubiqSetupOverlay();
                return;
            }
            cubiqOverlayHandler.postDelayed(this, 300);
        }
    };

    private void dismissCubiqSetupOverlay() {
        cubiqOverlayActive = false;
        cubiqOverlayHandler.removeCallbacks(cubiqOverlayPoll);
        if (cubiqPulseAnim != null) {
            cubiqPulseAnim.cancel();
            cubiqPulseAnim = null;
        }
        if (cubiqSetupDialog != null) {
            final android.app.Dialog d = cubiqSetupDialog;
            cubiqSetupDialog = null;
            try {
                if (d.isShowing()) d.dismiss();
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        StartupRecovery.begin(this);
        applyCubiqAccountEnv();
        loadGame();
        // Before super.onCreate starts the game's thread, which reads it first thing.
        onStorage(sharedFolder(this));
        super.onCreate(savedInstanceState);
        maybeShowCubiqSetupOverlay();
        displayPreferences = new DisplayPreferences(this);
        // Made here, on the UI thread: the game reads and writes it from its own.
        clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        // As games do: watching, a controller or a benchmark can go minutes without a touch.
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        // A NativeActivity's window counts as drawn at once, so the system's starting window (the
        // app icon) went and the screen behind showed until the game's first frame: the window
        // is held back until the game says it has drawn, or ten seconds at most.
        final View decor = getWindow().getDecorView();
        decor.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                if (!drawn) {
                    return false;
                }
                decor.getViewTreeObserver().removeOnPreDrawListener(this);
                return true;
            }
        });
        decor.postDelayed(new Runnable() {
            @Override
            public void run() {
                showFirstFrame();
            }
        }, 10000);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams attributes = getWindow().getAttributes();
            attributes.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(attributes);
        }
        if (Build.VERSION.SDK_INT >= 28) {
            getWindow().getDecorView().setOnApplyWindowInsetsListener(
                    new View.OnApplyWindowInsetsListener() {
                        @Override
                        public WindowInsets onApplyWindowInsets(View view, WindowInsets insets) {
                            view.post(() -> displayPreferences.layout());
                            if (Build.VERSION.SDK_INT >= 30) {
                                onImeHeight(insets.getInsets(WindowInsets.Type.ime()).bottom);
                                // The keyboard brings the navigation bar back, and it stayed
                                // after the keyboard went: home sat beside the chat's keys.
                                if (insets.isVisible(WindowInsets.Type.navigationBars())
                                        || insets.isVisible(WindowInsets.Type.statusBars())) {
                                    view.post(new Runnable() {
                                        @Override
                                        public void run() {
                                            hideSystemBars();
                                        }
                                    });
                                }
                            }
                            return view.onApplyWindowInsets(insets);
                        }
                    });
        }
        hideSystemBars();
    }

    /**
     * Tells the game where the camera cutout reaches into the window (in landscape, along the
     * short edge it sits on), so the touch controls and the chat keep clear of it (#166).
     */
    void reportCutout(int left, int top, int right, int bottom) {
        try {
            onSafeInsets(left, top, right, bottom);
        } catch (UnsatisfiedLinkError e) {
            // A build of the game from before the insets: it draws as it always did.
        }
    }

    public void setDisplayPreferences(int cutout, int orientations, int rotation, int width, int height) {
        runOnUiThread(() -> displayPreferences.set(cutout, orientations, rotation, width, height));
    }

    @Override
    protected void onResume() {
        super.onResume();
        displayPreferences.listen(true);
        displayPreferences.layout();
    }

    @Override
    protected void onPause() {
        displayPreferences.listen(false);
        super.onPause();
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration configuration) {
        super.onConfigurationChanged(configuration);
        getWindow().getDecorView().post(() -> displayPreferences.layout());
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemBars();
        }
    }

    /**
     * Capture the mouse for the game's mouse look, or let it go (the game's MouseHandler.grabMouse
     * and releaseMouse): captured, its pointer hides and its moves come to the game as relative
     * motion, through NativeActivity's input queue like every other event.
     */
    public void capturePointer(final boolean capture) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                pointerWanted = capture;
                View decor = getWindow().getDecorView();
                if (capture) {
                    decor.requestPointerCapture();
                } else {
                    decor.releasePointerCapture();
                }
            }
        });
    }

    @Override
    public void onPointerCaptureChanged(boolean hasCapture) {
        super.onPointerCaptureChanged(hasCapture);
        // Lost while the game holds it (the window's focus went): the game lets go too.
        if (!hasCapture && pointerWanted) {
            pointerWanted = false;
            onPointerCaptureLost();
        }
    }

    /** A controller's maker (its USB vendor id), for the game's button pictures; 0 unknown. */
    public int padVendor(int deviceId) {
        InputDevice device = InputDevice.getDevice(deviceId);
        return device == null ? 0 : device.getVendorId();
    }

    /** A controller's name, for the game's log; null once it is gone. */
    public String padName(int deviceId) {
        InputDevice device = InputDevice.getDevice(deviceId);
        return device == null ? null : device.getName();
    }

    /**
     * Vibrate a controller for `millis` ms, its heavy motor at `strong` and its light one at
     * `weak` (0 to 255, 0 still): each of its motors from Android 12, before that its one
     * vibrator at the stronger. A pad without motors stays still.
     */
    @SuppressWarnings("deprecation")
    public void vibratePad(int deviceId, int millis, int strong, int weak) {
        InputDevice device = InputDevice.getDevice(deviceId);
        if (device == null || millis <= 0) {
            return;
        }
        if (Build.VERSION.SDK_INT >= 31) {
            VibratorManager motors = device.getVibratorManager();
            int[] ids = motors.getVibratorIds();
            CombinedVibration.ParallelCombination all = CombinedVibration.startParallel();
            boolean any = false;
            for (int i = 0; i < ids.length; i++) {
                // A pad's first motor is its heavy one (the evdev rumble's strong magnitude).
                int level = Math.min(i == 0 ? strong : weak, 255);
                if (level > 0) {
                    all.addVibrator(ids[i], VibrationEffect.createOneShot(millis, level));
                    any = true;
                }
            }
            if (any) {
                motors.vibrate(all.combine());
            }
            return;
        }
        Vibrator motor = device.getVibrator();
        int level = Math.min(Math.max(strong, weak), 255);
        if (motor.hasVibrator() && level > 0) {
            motor.vibrate(VibrationEffect.createOneShot(millis, level));
        }
    }

    /** The sensors, for the gyroscope the touch controls can aim with. */
    private SensorManager sensors;
    /** What the gyroscope turned since the game last took it: radians about the device's own x
     *  and y (those of its natural portrait). */
    private final float[] gyroTurned = new float[2];
    /** The last gyroscope event's time (ns), 0 before the first one since it started. */
    private long gyroLast;
    private final SensorEventListener gyroListener = new SensorEventListener() {
        @Override
        public void onSensorChanged(SensorEvent event) {
            long last = gyroLast;
            gyroLast = event.timestamp;
            float seconds = (event.timestamp - last) * 1e-9f;
            // The first event, or one after a gap: nothing to integrate over.
            if (last == 0 || seconds <= 0 || seconds > 0.1f) {
                return;
            }
            synchronized (gyroTurned) {
                gyroTurned[0] += event.values[0] * seconds;
                gyroTurned[1] += event.values[1] * seconds;
            }
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {
        }
    };

    /** Start or stop listening to the gyroscope; false when the phone has none. */
    public boolean gyroscope(boolean on) {
        if (sensors == null) {
            sensors = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        }
        Sensor gyro = sensors == null ? null : sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        if (gyro == null) {
            return false;
        }
        if (on) {
            gyroLast = 0;
            // Every 5 ms (200 Hz, the most an app gets without asking for more): a frame at
            // 120 fps still has a turn to take.
            sensors.registerListener(gyroListener, gyro, 5000);
        } else {
            sensors.unregisterListener(gyroListener);
        }
        synchronized (gyroTurned) {
            gyroTurned[0] = 0;
            gyroTurned[1] = 0;
        }
        return true;
    }

    /** What the gyroscope turned since the last call (radians about the device's x and y) and
     *  the display's rotation (Surface.ROTATION_*); it counts again from there. */
    @SuppressWarnings("deprecation")
    public float[] takeGyro() {
        int rotation = getWindowManager().getDefaultDisplay().getRotation();
        synchronized (gyroTurned) {
            float[] taken = {gyroTurned[0], gyroTurned[1], rotation};
            gyroTurned[0] = 0;
            gyroTurned[1] = 0;
            return taken;
        }
    }

    /**
     * Buzz the phone itself for `millis` ms at its default strength: the touch controls'
     * feedback (a block broken, a stack split), as Bedrock's. A phone without a motor stays still;
     * 0 stops a buzz under way (vibration just turned off).
     */
    @SuppressWarnings("deprecation")
    public void vibrate(int millis) {
        Vibrator motor;
        if (Build.VERSION.SDK_INT >= 31) {
            VibratorManager motors =
                (VibratorManager) getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            motor = motors == null ? null : motors.getDefaultVibrator();
        } else {
            motor = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        }
        if (motor == null || !motor.hasVibrator()) {
            return;
        }
        if (millis <= 0) {
            motor.cancel();
        } else {
            motor.vibrate(VibrationEffect.createOneShot(millis, VibrationEffect.DEFAULT_AMPLITUDE));
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_FILE && resultCode == RESULT_OK && data != null
                && data.getData() != null) {
            // The game shows the copy arriving in its inbox, then the import.
            LauncherActivity.receive(this, data.getData(), null);
        } else if (requestCode == PICK_SUNRISE && resultCode == RESULT_OK && data != null
                && data.getData() != null) {
            SunriseImport.start(this, data.getData());
        } else if (requestCode == PICK_DOCUMENT) {
            nativeDocumentResult(requestCode, resultCode,
                    data == null || data.getData() == null ? null : data.getData().toString());
        }
    }

    @Override
    protected void onDestroy() {
        // The world was saved when the game left the screen (game/saving.rs, save_for_background).
        android.os.Process.killProcess(android.os.Process.myPid());
        super.onDestroy();
    }

    /** Put the on-screen keyboard away, however it was shown. */
    public void hideKeyboard() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                InputMethodManager keyboard =
                        (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (keyboard != null) {
                    keyboard.hideSoftInputFromWindow(getWindow().getDecorView().getWindowToken(), 0);
                }
            }
        });
    }

    /** The editor behind the keyboard (TextMirror), made the first time the game asks for it. */
    private TextMirror mirror;

    /**
     * The game's text field in the keyboard's editor, which takes the focus and shows the keyboard
     * (game/touch/text_mirror.rs; TextMirror.update says what the numbers are).
     */
    public void showTextMirror(final String text, final int cursor, final int anchor,
            final int maxLength, final int flags, final int generation) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (mirror == null) {
                    mirror = new TextMirror(StarlingActivity.this);
                    addContentView(mirror, new android.view.ViewGroup.LayoutParams(1, 1));
                }
                mirror.show(text, cursor, anchor, maxLength, flags, generation);
            }
        });
    }

    /** The game changed its field itself (Tab, the history, a line sent): the editor follows. */
    public void updateTextMirror(final String text, final int cursor, final int anchor,
            final int maxLength, final int flags, final int generation) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (mirror != null) {
                    mirror.update(text, cursor, anchor, maxLength, flags, generation);
                }
            }
        });
    }

    /** The keyboard and its editor put away. */
    public void hideTextMirror() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (mirror != null) {
                    mirror.hide();
                    android.view.View game = getWindow().getDecorView();
                    game.setFocusableInTouchMode(true);
                    game.requestFocus();
                }
            }
        });
    }

    /** The game drew its first frame: let the window show. */
    public void firstFrame() {
        StartupRecovery.shown(this);
        showFirstFrame();
    }

    private void showFirstFrame() {
        NativeMods.started(this);
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                drawn = true;
                getWindow().getDecorView().invalidate();
                if (!cubiqSetupMode) {
                    dismissCubiqSetupOverlay();
                }
                askModPermissions();
            }
        });
    }

    /** Android's permission for each of build.json's (native_mod_permissions.py), and its words. */
    private static final String[][] MOD_PERMISSION_NAMES = {
        {"microphone", Manifest.permission.RECORD_AUDIO, "the microphone"},
    };

    /** Asked once a run, on the first frame (firstFrame may come twice). */
    private boolean modPermissionsAsked;

    /**
     * The permissions the running build's mods need and do not hold (NativeMods.permissions),
     * asked once the game shows, saying which mod wants what: Continue hands them to Android's own
     * question; Not now leaves them, and this build does not ask again. The mods themselves are as
     * their makers wrote them: a mod that opens the microphone without the permission only gets
     * silence.
     */
    private void askModPermissions() {
        if (modPermissionsAsked || modBuild == null || NativeMods.permissionsDeclined(modBuild)) {
            return;
        }
        modPermissionsAsked = true;
        Map<String, List<String>> wanted = NativeMods.permissions(modBuild);
        final List<String> missing = new ArrayList<>();
        StringBuilder said = new StringBuilder();
        for (String[] known : MOD_PERMISSION_NAMES) {
            List<String> mods = wanted.get(known[0]);
            if (mods == null || checkSelfPermission(known[1]) == PackageManager.PERMISSION_GRANTED) {
                continue;
            }
            missing.add(known[1]);
            if (said.length() > 0) {
                said.append('\n');
            }
            said.append(modNames(mods)).append(mods.size() == 1 ? " wants " : " want ")
                    .append(known[2]).append('.');
        }
        if (missing.isEmpty()) {
            return;
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("A native mod needs a permission")
                .setMessage(said + "\n\nAndroid asks you next. You can change it later in the "
                        + "app's settings.")
                .setPositiveButton("Continue", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        requestPermissions(missing.toArray(new String[0]), MOD_PERMISSIONS);
                    }
                })
                .setNegativeButton("Not now", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        NativeMods.declinePermissions(modBuild);
                    }
                })
                .show();
    }

    /**
     * The player's own build server for native mods (game/native_builds.rs): only ever typed here,
     * so no link or file can choose it. The game it sends back runs inside this app, so the warning
     * says that plainly.
     */
    public void askBuildServer(final String current) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                showBuildServerDialog(current);
            }
        });
    }

    private void showBuildServerDialog(String current) {
        final EditText address = new EditText(this);
        address.setSingleLine(true);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setHint("https://example.com");
        address.setText(current);
        float dp = getResources().getDisplayMetrics().density;
        // The game's own look, not the system's white box; the keyboard leaves the warning in view.
        GradientDrawable box = new GradientDrawable();
        box.setColor(0xFF1E2127);
        box.setCornerRadius(8 * dp);
        box.setStroke(Math.round(dp), 0xFF8B7CF6);
        address.setBackground(box);
        address.setTextColor(0xFFFFFFFF);
        address.setHintTextColor(0xFF8A8F98);
        address.setPadding(Math.round(12 * dp), Math.round(10 * dp), Math.round(12 * dp),
                Math.round(10 * dp));
        address.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_DONE);
        FrameLayout frame = new FrameLayout(this);
        int side = Math.round(20 * dp);
        frame.setPadding(side, 0, side, 0);
        frame.addView(address);

        String warning = "WE TAKE NO RESPONSIBILITY FOR OTHER BUILD SERVERS";
        SpannableStringBuilder message = new SpannableStringBuilder(warning);
        message.setSpan(new ForegroundColorSpan(0xFFFF5252), 0, warning.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        message.setSpan(new RelativeSizeSpan(1.3f), 0, warning.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        message.setSpan(new StyleSpan(Typeface.BOLD), 0, warning.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        message.append("\n\nThe game another server sends back runs inside Starling with full "
                + "access, including your worlds and your signed-in account. Only use a server you "
                + "run yourself or fully trust. Your native mods are the only files sent to it.");

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Build server")
                .setMessage(message)
                .setView(frame)
                .setPositiveButton("Use this server", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String typed = address.getText().toString();
                        if (NativeMods.isBuildServer(typed)) {
                            NativeMods.chooseBuildServer(StarlingActivity.this, typed);
                        } else {
                            Toast.makeText(StarlingActivity.this,
                                    "That is not an https:// address. Nothing changed.",
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                })
                .setNeutralButton("Use Starling's", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        NativeMods.chooseBuildServer(StarlingActivity.this, null);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** Mod ids as the player reads them: "voicechat" is Voicechat, two are "A and B". */
    private static String modNames(List<String> ids) {
        StringBuilder names = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            if (i > 0) {
                names.append(i == ids.size() - 1 ? " and " : ", ");
            }
            names.append(id.isEmpty() ? id : Character.toUpperCase(id.charAt(0)) + id.substring(1));
        }
        return names.toString();
    }

    /** Whether the player allowed the Starling folder (they may have just come back from it). */
    public boolean fileAccessAllowed() {
        return sharedFolder(this) != null;
    }

    /**
     * Android's setting that allows the Starling folder, in a task of its own: home and Starling's
     * icon bring the player back to the game, not to the setting.
     */
    public void openFileAccessSettings() {
        if (Build.VERSION.SDK_INT < 30) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    requestPermissions(
                            new String[] {Manifest.permission.WRITE_EXTERNAL_STORAGE}, 2);
                }
            });
            return;
        }
        Intent[] settings = {
            new Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + getPackageName())),
            new Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
        };
        for (Intent intent : settings) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                startActivity(intent);
                return;
            } catch (ActivityNotFoundException e) {
                // The general list, then.
            }
        }
    }

    /**
     * Start the game again in a new process (the game folder is chosen at start): LauncherActivity,
     * in a process of its own, waits for this one to end.
     */
    public void restart() {
        restart(null);
    }

    /**
     * As {@link #restart()}, with what the restart screen says meanwhile (the reason, in the
     * player's language: the world's mods, the launcher, the files moving); null for the default.
     */
    public void restart(String message) {
        Intent again = new Intent(this, LauncherActivity.class);
        again.putExtra(LauncherActivity.AFTER, android.os.Process.myPid());
        if (message != null && !message.isEmpty()) {
            again.putExtra(LauncherActivity.MESSAGE, message);
        }
        again.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(again);
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                finish();
                // Straight to the launcher's restart screen, no window animation between.
                overridePendingTransition(0, 0);
            }
        });
    }

    /**
     * The launcher's file picker (Horizon Android's): the document chosen goes to the launcher,
     * which reads it through the content resolver and puts it where it belongs.
     */
    public void pickDocument() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                try {
                    startActivityForResult(intent, PICK_DOCUMENT);
                } catch (ActivityNotFoundException e) {
                    nativeDocumentResult(PICK_DOCUMENT, RESULT_CANCELED, null);
                }
            }
        });
    }

    /** The system's file picker; the file chosen goes to the game's import inbox. */
    public boolean pickFile() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                try {
                    startActivityForResult(intent, PICK_FILE);
                } catch (ActivityNotFoundException e) {
                    // No picker: nothing to show.
                }
            }
        });
        return true;
    }

    /** Whether Horizon Android is on the phone, so its worlds can come over (the setup asks). */
    public boolean sunriseAndroidInstalled() {
        return SunriseImport.installed(this);
    }

    /**
     * The system's folder picker on Horizon Android's folder; its worlds and packs go to the
     * game's import inbox (SunriseImport). False when it is not installed or nothing can pick.
     */
    public boolean importFromSunriseAndroid() {
        if (!SunriseImport.installed(this)) {
            return false;
        }
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    startActivityForResult(SunriseImport.picker(), PICK_SUNRISE);
                } catch (ActivityNotFoundException e) {
                    // No folder picker: nothing to show.
                }
            }
        });
        return true;
    }

    /**
     * The system's file manager on a folder; false where none can show it. A folder of the game's
     * opens through this app's own provider (GameFolderProvider), which shows it in shared storage
     * and in the app's own files alike, as Horizon Android did. Another one of shared storage opens
     * through the storage's provider. When nothing opens, the player is told where to look.
     */
    public boolean openFolder(String path) {
        File target = new File(path);
        String id = GameFolder.choose(getFilesDir(), sharedFolder(this)).idOf(target);
        if (id != null
                && viewFolder(DocumentsContract.buildDocumentUri(getPackageName() + ".documents", id))) {
            return true;
        }
        String root = Environment.getExternalStorageDirectory().getPath();
        boolean shared = path.startsWith(root + "/");
        if (shared) {
            String relative = path.substring(root.length() + 1);
            Uri folder = DocumentsContract.buildDocumentUri(
                    "com.android.externalstorage.documents", "primary:" + relative);
            if (viewFolder(folder)) {
                return true;
            }
        }
        // A folder the Files app can't show at all (the app's own native mods) is the game's to
        // explain: it offers the Starling folder.
        if (id != null || shared) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Toast.makeText(StarlingActivity.this, R.string.open_folder_failed,
                            Toast.LENGTH_LONG).show();
                }
            });
        }
        return false;
    }

    /**
     * A folder document in the system's Files app, which shows any provider's, else in any file
     * manager that takes one. Some phones' own file managers take the intent and show nothing for
     * another app's documents, so the system's goes first.
     */
    private boolean viewFolder(Uri folder) {
        String[] packages = {"com.google.android.documentsui", "com.android.documentsui", null};
        for (String app : packages) {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(folder, DocumentsContract.Document.MIME_TYPE_DIR);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            if (app != null) {
                intent.setPackage(app);
            }
            try {
                startActivity(intent);
                return true;
            } catch (ActivityNotFoundException | SecurityException e) {
                android.util.Log.i("starling", "No folder view in " + app + ": " + e);
            }
        }
        return false;
    }

    /**
     * Keeps the process in the foreground (WorkService) while the game waits for `reason`
     * (the sign-in in the browser, a download), with `line` in its notification; `on` false lets
     * that reason go.
     */
    public void keepWorking(String reason, String line, boolean on) {
        WorkService.hold(this, reason, line, on);
    }

    /** The system's browser on an https:// page (the Microsoft sign-in); false where none can. */
    public boolean openLink(String url) {
        if (!url.startsWith("https://")) {
            return false;
        }
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    /** The active network's DNS servers, for the SRV records that name most big servers
     * (Android has no resolv.conf to read them from); empty when there is no network. */
    public String[] dnsServers() {
        ConnectivityManager connectivity =
                (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        Network network = connectivity == null ? null : connectivity.getActiveNetwork();
        LinkProperties link = network == null ? null : connectivity.getLinkProperties(network);
        if (link == null) {
            return new String[0];
        }
        List<InetAddress> servers = link.getDnsServers();
        String[] out = new String[servers.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = servers.get(i).getHostAddress();
        }
        return out;
    }

    /** The clipboard's text, or null when it holds none. */
    public String clipboardText() {
        ClipData clip = clipboard == null ? null : clipboard.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) {
            return null;
        }
        CharSequence text = clip.getItemAt(0).coerceToText(this);
        return text == null ? null : text.toString();
    }

    public boolean setClipboardText(String text) {
        if (clipboard == null) {
            return false;
        }
        clipboard.setPrimaryClip(ClipData.newPlainText("Starling", text));
        return true;
    }

    /** The display's fastest refresh rate (Hz), which a game without a frame cap asks for: left
     * to itself, a phone's own policy may hold a game at 60 Hz on a 120 or 144 Hz screen. 0 where
     * Android does not say. */
    @SuppressWarnings("deprecation")
    public float maxRefreshRate() {
        android.view.Display display = Build.VERSION.SDK_INT >= 30
                ? getDisplay()
                : getWindowManager().getDefaultDisplay();
        float best = 0;
        if (display != null) {
            for (android.view.Display.Mode mode : display.getSupportedModes()) {
                best = Math.max(best, mode.getRefreshRate());
            }
        }
        return best;
    }

    /**
     * The display mode of the screen's size whose refresh rate is the slowest at or above `hz`
     * (the fastest when `hz` is 0 or none reaches it), asked of the window. ANativeWindow's frame
     * rate vote alone left a OnePlus (#1346) at 60 Hz with the game drawing 200 frames a second;
     * the window's preferred mode is what such phones follow.
     */
    @SuppressWarnings("deprecation")
    public void preferRefreshRate(final float hz) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                android.view.Display display = Build.VERSION.SDK_INT >= 30
                        ? getDisplay()
                        : getWindowManager().getDefaultDisplay();
                if (display == null || getWindow() == null) {
                    return;
                }
                android.view.Display.Mode current = display.getMode();
                android.view.Display.Mode fastest = null;
                android.view.Display.Mode fitting = null;
                for (android.view.Display.Mode mode : display.getSupportedModes()) {
                    if (mode.getPhysicalWidth() != current.getPhysicalWidth()
                            || mode.getPhysicalHeight() != current.getPhysicalHeight()) {
                        continue;
                    }
                    float rate = mode.getRefreshRate();
                    if (fastest == null || rate > fastest.getRefreshRate()) {
                        fastest = mode;
                    }
                    if (hz > 0 && rate >= hz - 0.5f
                            && (fitting == null || rate < fitting.getRefreshRate())) {
                        fitting = mode;
                    }
                }
                android.view.Display.Mode chosen = fitting != null ? fitting : fastest;
                if (chosen == null) {
                    return;
                }
                android.view.WindowManager.LayoutParams params = getWindow().getAttributes();
                if (params.preferredDisplayModeId != chosen.getModeId()) {
                    params.preferredDisplayModeId = chosen.getModeId();
                    getWindow().setAttributes(params);
                }
            }
        });
    }

    /** This APK's version (versionName), which the update prompt compares with the latest
     * release's; null where Android does not say. */
    public String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    /** Whether this is a release (signed with the release key, not debuggable): only a release
     * can install the next one over itself. */
    public boolean releaseBuild() {
        return (getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)
                == 0;
    }

    /**
     * Android's package installer on an update the game downloaded to files/updates/: it asks the
     * player to allow installing from Starling the first time, then to update; once installed it
     * offers to open the game again. False where no installer takes it.
     */
    public boolean installUpdate(String name) {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(UpdateProvider.uri(getPackageName(), name), UpdateProvider.TYPE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    /** The Android Keystore key the account's tokens are sealed with; it never leaves the
     * Keystore. */
    private static final String SECRET_KEY = "starling-account";

    private static SecretKey secretKey() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        Key key = store.getKey(SECRET_KEY, null);
        if (key instanceof SecretKey) {
            return (SecretKey) key;
        }
        KeyGenerator generator =
                KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(SECRET_KEY,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return generator.generateKey();
    }

    /** `data` sealed with the Keystore key (AES-GCM): the IV's length, the IV, then the
     * ciphertext and its tag. Null when the Keystore refused. */
    public byte[] sealSecret(byte[] data) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, secretKey());
            byte[] iv = cipher.getIV();
            byte[] sealed = cipher.doFinal(data);
            byte[] out = new byte[1 + iv.length + sealed.length];
            out[0] = (byte) iv.length;
            System.arraycopy(iv, 0, out, 1, iv.length);
            System.arraycopy(sealed, 0, out, 1 + iv.length, sealed.length);
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    /** What sealSecret sealed, or null when it was not sealed here (or was changed). */
    public byte[] openSecret(byte[] sealed) {
        try {
            int ivLength = sealed[0] & 0xFF;
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, secretKey(),
                    new GCMParameterSpec(128, sealed, 1, ivLength));
            return cipher.doFinal(sealed, 1 + ivLength, sealed.length - 1 - ivLength);
        } catch (Exception e) {
            return null;
        }
    }

    @SuppressWarnings("deprecation")
    private void hideSystemBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.systemBars());
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }
}

package io.github.juanluci.starling;

import com.movtery.zalithlauncher.R;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/** A system window in its own process. Opening it does not load the game or create a GPU. */
public final class DiagnosticsActivity extends Activity {
    /**
     * The graphics API the next start uses, chosen here (Vasysik's idea, 2026-11-12): a phone whose
     * driver takes the game down before Video Settings can be reached can still try the other one.
     * It is `graphicsApi` in the game folder's settings file, the value Video Settings writes; the
     * marker of a start that died in the driver goes too, or that start would turn the choice back
     * into OpenGL ES (graphics.rs `RENDERER_MARKER`, `after_driver_crash`).
     */
    private static final String GRAPHICS_FILE = "sunrise-graphics.txt";
    private static final String GRAPHICS_KEY = "graphicsApi:";
    private static final String RENDERER_MARKER = "sunrise-renderer-pending";
    /** The launcher's own (ha_launcher/mod.rs `graphics_startup::MARKER`), beside android-launcher.json. */
    private static final String LAUNCHER_MARKER = "sunrise-launcher-renderer-pending";
    private static final String[] APIS = {"auto", "vulkan", "opengl"};
    private static final int[] API_LABELS = {
        R.string.diagnostics_api_auto, R.string.diagnostics_api_vulkan, R.string.diagnostics_api_opengl,
    };
    private final Button[] apiButtons = new Button[APIS.length];
    private TextView status;
    private final ArrayList<Button> actions = new ArrayList<Button>();
    private String latest;
    private boolean recovery;
    private int intro;
    private Typeface regular, semibold;
    private int color(int id) { return getResources().getColor(id, getTheme()); }
    private int dp(float value) { return (int) (value * getResources().getDisplayMetrics().density + .5f); }
    private GradientDrawable shape(int fill, int radius, boolean border) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radius));
        if (border) drawable.setStroke(dp(1), color(R.color.starling_rule));
        return drawable;
    }
    private LinearLayout row(LinearLayout parent) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        parent.addView(row);
        return row;
    }
    private native String makeReport(String privateFolder, String gameFolder, boolean export)
            throws java.io.IOException;
    /**
     * The one thread that loads the native library and calls into it, alive as long as the process.
     * The library's allocator (mimalloc) takes the thread that loads it as the process's main thread
     * and releases the main heap when that thread ends, but keeps its id: with a new thread per
     * report, a later one that got the dead thread's thread pointer counted as main and crashed in
     * `mi_thread_init` (SIGSEGV at 0x18) on the second report of the window.
     */
    private static final ExecutorService NATIVE = Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override public Thread newThread(Runnable work) {
            return new Thread(work, "diagnostic-export");
        }
    });

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        recovery = getIntent().getBooleanExtra(StartupRecovery.RECOVERY, false);
        intro = recovery ? R.string.diagnostics_recovery_intro : R.string.diagnostics_intro;
        regular = Typeface.createFromAsset(getAssets(), "diagnostic-fonts/Geist-Regular.ttf");
        semibold = Typeface.createFromAsset(getAssets(), "diagnostic-fonts/Geist-SemiBold.ttf");
        FrameLayout backdrop = new FrameLayout(this);
        backdrop.setBackgroundColor(color(R.color.starling_page));
        backdrop.setPadding(dp(24), dp(24), dp(24), dp(24));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(24);
        root.setPadding(pad, pad, pad, pad);
        root.setBackground(shape(color(R.color.starling_page), 14, true));
        TextView title = new TextView(this);
        title.setText(R.string.diagnostics_title);
        title.setTextSize(18);
        title.setTextColor(color(R.color.starling_ink));
        title.setTypeface(semibold);
        root.addView(title);
        status = new TextView(this);
        status.setTextSize(14);
        status.setTextColor(color(R.color.starling_ink_soft));
        status.setTypeface(regular);
        status.setPadding(0, dp(18), 0, dp(18));
        status.setText(intro);
        root.addView(status);
        View.OnClickListener retry = new View.OnClickListener() {
            @Override public void onClick(View view) {
                startActivity(new Intent(DiagnosticsActivity.this, GameActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                finish();
            }
        };
        if (recovery) add(row(root), R.string.diagnostics_start, retry);
        LinearLayout reports = row(root);
        add(reports, R.string.diagnostics_view_log, new View.OnClickListener() {
            @Override public void onClick(View view) { report(false); }
        });
        add(reports, R.string.diagnostics_export, new View.OnClickListener() {
            @Override public void onClick(View view) { report(true); }
        });
        LinearLayout launching = row(root);
        add(launching, R.string.diagnostics_share, new View.OnClickListener() {
            @Override public void onClick(View view) { share(); }
        });
        if (!recovery) add(launching, R.string.diagnostics_start, retry);
        TextView apiTitle = new TextView(this);
        apiTitle.setText(R.string.diagnostics_api);
        apiTitle.setTextSize(14);
        apiTitle.setTextColor(color(R.color.starling_ink_soft));
        apiTitle.setTypeface(regular);
        apiTitle.setPadding(0, dp(12), 0, 0);
        root.addView(apiTitle);
        LinearLayout apis = row(root);
        for (int i = 0; i < APIS.length; i++) {
            final String api = APIS[i];
            apiButtons[i] = add(apis, API_LABELS[i], new View.OnClickListener() {
                @Override public void onClick(View view) { chooseApi(api); }
            });
        }
        showApi(graphicsApi());
        LinearLayout drivers = row(root);
        add(drivers, R.string.diagnostics_reset_gpu_driver, new View.OnClickListener() {
            @Override public void onClick(View view) { resetGpuDriver(); }
        });
        add(row(root), R.string.diagnostics_close, new View.OnClickListener() {
            @Override public void onClick(View view) { finish(); }
        });
        ScrollView page = new ScrollView(this);
        page.addView(root);
        int available = getResources().getDisplayMetrics().widthPixels - dp(48);
        FrameLayout.LayoutParams card = new FrameLayout.LayoutParams(Math.min(dp(520), available), -2, Gravity.CENTER);
        backdrop.addView(page, card);
        setContentView(backdrop);
        if (recovery) StartupRecovery.offered(this);
        File[] files = new File(getFilesDir(), "performance").listFiles();
        if (files != null) for (File file : files) {
            if (file.isFile() && file.getName().matches("starling-diagnostics-[0-9]+\\.zip")
                    && (latest == null || latest.compareTo(file.getName()) < 0)) latest = file.getName();
        }
    }
    private Button add(LinearLayout root, int text, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setTypeface(semibold);
        button.setMinHeight(dp(40));
        button.setMinimumHeight(dp(40));
        button.setPadding(dp(12), dp(8), dp(12), dp(8));
        style(button, text == (recovery ? R.string.diagnostics_start : R.string.diagnostics_export));
        button.setOnClickListener(listener);
        actions.add(button);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(0, -2, 1);
        layout.setMargins(root.getChildCount() == 0 ? 0 : dp(6), dp(6), 0, dp(6));
        root.addView(button, layout);
        return button;
    }
    /** The accent for the primary action (and the graphics API in use), the soft fill for the rest. */
    private void style(Button button, boolean primary) {
        int ink = color(primary ? R.color.starling_on_accent : R.color.starling_ink);
        button.setTextColor(new ColorStateList(new int[][] {new int[] {-android.R.attr.state_enabled}, new int[] {}}, new int[] {(ink & 0xffffff) | 0x66000000, ink}));
        int fill = primary ? color(R.color.starling_accent) : ((color(R.color.starling_ink) & 0xffffff) | 0x14000000);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x24ecedf3), shape(fill, 10, false), null));
    }
    private void busy(boolean value) {
        for (Button button : actions) button.setEnabled(!value);
    }
    private File gameFolder() {
        return GameFolder.choose(getFilesDir(), StarlingActivity.sharedFolder(this)).root();
    }
    /**
     * The instance the game plays in, where its settings and renderer marker are: the game folder
     * for the launcher's first profile, `profiles/profile-N` for another (`profile` in
     * `android-launcher.json`, as `ha_launcher::chosen_instance` reads it).
     */
    private File instanceFolder() {
        File root = gameFolder();
        StringBuilder text = new StringBuilder();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(new File(root, "android-launcher.json")), StandardCharsets.UTF_8))) {
            for (String line = in.readLine(); line != null; line = in.readLine()) text.append(line).append('\n');
        } catch (IOException missing) {
            return root;
        }
        int profile;
        try {
            profile = new org.json.JSONObject(text.toString()).optInt("profile", 0);
        } catch (org.json.JSONException unreadable) {
            return root;
        }
        return profile <= 0 ? root : new File(new File(root, "profiles"), "profile-" + profile);
    }
    /** `graphicsApi` in the instance's settings file; Auto without one, as the game reads it. */
    private String graphicsApi() {
        File file = new File(instanceFolder(), GRAPHICS_FILE);
        try (BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                if (line.startsWith(GRAPHICS_KEY)) return line.substring(GRAPHICS_KEY.length()).trim();
            }
        } catch (IOException ignored) {
            // No settings file yet, or unreadable: the game's default.
        }
        return "auto";
    }
    private void showApi(String api) {
        for (int i = 0; i < APIS.length; i++) style(apiButtons[i], APIS[i].equals(api));
    }
    /** Writes `api` as the settings file's `graphicsApi` (every other line kept) and drops the marker. */
    private void chooseApi(String api) {
        File folder = instanceFolder();
        File file = new File(folder, GRAPHICS_FILE);
        StringBuilder text = new StringBuilder();
        boolean found = false;
        try {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
                for (String line = in.readLine(); line != null; line = in.readLine()) {
                    if (line.startsWith(GRAPHICS_KEY)) {
                        if (found) continue;
                        line = GRAPHICS_KEY + api;
                        found = true;
                    }
                    text.append(line).append('\n');
                }
            } catch (FileNotFoundException missing) {
                // The game hasn't written its settings yet: this line is the file.
            }
            if (!found) text.append(GRAPHICS_KEY).append(api).append('\n');
            folder.mkdirs();
            try (OutputStream out = new FileOutputStream(file)) {
                out.write(text.toString().getBytes(StandardCharsets.UTF_8));
            }
            new File(folder, RENDERER_MARKER).delete();
            new File(gameFolder(), LAUNCHER_MARKER).delete();
            chooseLauncherRenderer(api);
        } catch (IOException error) {
            status.setText(getString(R.string.diagnostics_failed, String.valueOf(error.getMessage())));
            return;
        }
        showApi(api);
        for (int i = 0; i < APIS.length; i++) {
            if (APIS[i].equals(api)) status.setText(getString(R.string.diagnostics_api_set, getString(API_LABELS[i])));
        }
    }
    /**
     * The launcher's own renderer (`renderer` in `android-launcher.json`, ha_launcher/catalog.rs's
     * `RendererMode`) to go with `api`: the launcher draws with it, and Play writes it into the instance
     * again. A launcher on OpenGL ES that draws black (a Mali-G52, 29/11) was out of reach: Vulkan chosen
     * here changed only the game's file. OpenGL ES here is the launcher's "open-gl"; Auto or Vulkan takes
     * it off "open-gl" (to its default, "vulkan-compatibility") and leaves the Vulkan modes as they are.
     */
    private void chooseLauncherRenderer(String api) throws IOException {
        File file = new File(gameFolder(), "android-launcher.json");
        StringBuilder text = new StringBuilder();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            for (String line = in.readLine(); line != null; line = in.readLine()) text.append(line).append('\n');
        } catch (FileNotFoundException missing) {
            // No launcher settings yet: the launcher starts on its default, Vulkan, unless OpenGL ES is chosen
            // here (a launcher whose driver dies before it saves anything, a PowerVR BXM on 29/11).
            if (!"opengl".equals(api)) return;
            text.append("{}");
        }
        org.json.JSONObject config;
        try {
            config = new org.json.JSONObject(text.toString());
        } catch (org.json.JSONException unreadable) {
            return;
        }
        // No renderer saved: the launcher is not on OpenGL ES, and its own default (from gpu_batching, the ABI) stays.
        if (!config.has("renderer") && !"opengl".equals(api)) return;
        String now = config.optString("renderer", "vulkan-compatibility");
        String next = "opengl".equals(api) ? "open-gl" : "open-gl".equals(now) ? "vulkan-compatibility" : now;
        if (next.equals(now) && config.has("renderer")) return;
        String written;
        try {
            config.put("renderer", next);
            written = config.toString(2);
        } catch (org.json.JSONException impossible) {
            return;
        }
        File part = new File(file.getParentFile(), "android-launcher.partial");
        file.getParentFile().mkdirs();
        try (OutputStream out = new FileOutputStream(part)) {
            out.write(written.getBytes(StandardCharsets.UTF_8));
        }
        if (!part.renameTo(file)) {
            part.delete();
            throw new IOException("could not write " + file.getName());
        }
    }
    private void report(final boolean export) {
        busy(true);
        status.setText(R.string.diagnostics_working);
        final String privateFolder = getFilesDir().getAbsolutePath();
        String shared = StarlingActivity.sharedFolder(this);
        final String game = shared == null ? privateFolder : shared;
        NATIVE.execute(new Runnable() {
            @Override public void run() {
                try {
                    // Lazy: even a broken native library cannot prevent the system window opening.
                    System.loadLibrary("sunrise_android");
                    final String result = makeReport(privateFolder, game, export);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (isFinishing() || isDestroyed()) return;
                            busy(false);
                            if (export) {
                                latest = result;
                                status.setText(R.string.diagnostics_exported);
                            } else {
                                showLog(result);
                                status.setText(intro);
                            }
                        }
                    });
                } catch (final Throwable error) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (isFinishing() || isDestroyed()) return;
                            busy(false);
                            status.setText(getString(R.string.diagnostics_failed, String.valueOf(error.getMessage())));
                        }
                    });
                }
            }
        });
    }
    private void showLog(String result) {
        final Dialog dialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout backdrop = new FrameLayout(this);
        backdrop.setBackgroundColor(color(R.color.starling_page));
        backdrop.setPadding(dp(24), dp(24), dp(24), dp(24));
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(24), dp(24), dp(24), dp(24));
        card.setBackground(shape(color(R.color.starling_page), 14, true));
        TextView title = new TextView(this);
        title.setText(R.string.diagnostics_view_log);
        title.setTextSize(18);
        title.setTypeface(semibold);
        title.setTextColor(color(R.color.starling_ink));
        card.addView(title);
        TextView text = new TextView(this);
        text.setTextIsSelectable(true);
        text.setText(result);
        text.setTypeface(Typeface.MONOSPACE);
        text.setTextSize(12);
        text.setTextColor(color(R.color.starling_ink_soft));
        text.setPadding(0, dp(18), 0, dp(18));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(text);
        card.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        final Button close = add(row(card), R.string.diagnostics_close, new View.OnClickListener() {
            @Override public void onClick(View view) { dialog.dismiss(); }
        });
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface ignored) { actions.remove(close); }
        });
        int width = Math.min(dp(900), getResources().getDisplayMetrics().widthPixels - dp(48));
        int height = Math.min(dp(600), getResources().getDisplayMetrics().heightPixels - dp(48));
        backdrop.addView(card, new FrameLayout.LayoutParams(width, height, Gravity.CENTER));
        dialog.setContentView(backdrop);
        dialog.show();
    }
    private void share() {
        if (latest == null) { status.setText(R.string.diagnostics_no_report); return; }
        Uri uri = Uri.parse("content://" + getPackageName() + ".updates/diagnostics/" + latest);
        Intent send = new Intent(Intent.ACTION_SEND).setType("application/zip");
        send.putExtra(Intent.EXTRA_STREAM, uri);
        send.setClipData(ClipData.newRawUri(getString(R.string.diagnostics_title), uri));
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { startActivity(Intent.createChooser(send, null)); }
        catch (android.content.ActivityNotFoundException error) {
            status.setText(getString(R.string.diagnostics_failed, String.valueOf(error.getMessage())));
        }
    }
    /** Back to the system GPU driver without starting the game: forget the chosen custom
     *  driver and its crash count. The installed drivers stay for the next pick. */
    private void resetGpuDriver() {
        File drivers = new File(getFilesDir(), "gpu-drivers");
        boolean reset = new File(drivers, "current").delete() | new File(drivers, "starts").delete();
        status.setText(reset ? R.string.diagnostics_gpu_driver_reset : R.string.diagnostics_gpu_driver_system);
    }
}

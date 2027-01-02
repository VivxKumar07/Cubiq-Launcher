#!/usr/bin/env python3
"""Patch Starling v0.9.4 source tree to strip all Starling launcher/setup UI and
integrate cleanly with Cubiq Launcher (headless 26.3 setup + progress JSON +
Cubiq account env injection + clean Cubiq branding).

Run in GitHub Actions against an extracted starling-client/starling v0.9.4 tree:
    python3 tools/patch_starling_to_cubiq.py /path/to/starling-src
"""

import json
import shutil
import sys
from pathlib import Path


def read_text(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def write_text(path: Path, text: str) -> None:
    path.write_text(text, encoding="utf-8")


def replace_exact(path: Path, old: str, new: str, label: str) -> None:
    text = read_text(path)
    if old not in text:
        sys.exit(f"PATCH FAILED [{label}]: anchor not found in {path}\n--- EXPECTED ---\n{old[:400]}")
    count = text.count(old)
    if count != 1:
        sys.exit(f"PATCH FAILED [{label}]: anchor matched {count} times in {path}")
    write_text(path, text.replace(old, new, 1))
    print(f"OK [{label}]: {path}")


def patch_ha_launcher(root: Path) -> None:
    p = root / "crates/sunrise-client/src/ha_launcher/mod.rs"
    # Always launch straight into the game — never Starling's launcher UI.
    old_start = """pub fn start(private: &Path, home: &Path) -> Start {
    let open = std::fs::remove_file(private.join(OPEN)).is_ok();
    let play = private.join(PLAY).is_file();
    if open {
        acknowledge_play(private);
    }
    let mut config = catalog::Config::load(home);
    // `Chosen`: the destination the setup dialog asked for. Its Play starts the game this once
    // (`PLAY`), then the switch decides. The game never marked it done here (its setup reads the
    // app's private folder), so a launcher chosen there, or switched to later, still opened the
    // game at every start.
    if config.onboarding == catalog::OnboardingState::Chosen {
        config.onboarding = catalog::OnboardingState::Complete;
        if let Err(error) = config.save(home) {
            log::warn!("Launcher: could not save the setup's choice: {error}");
        }
    }
    display::migrate_preferences(&config, home);
    // The online build starts the game only for an account that owns it: without one, the
    // launcher opens, whose Play asks for it (`Launcher::action`), as Sunrise's does.
    let owner = crate::accounts::has_owner_in(&private.join("accounts"));
    // A message from the team opens the launcher once, where it shows: an instance that opens
    // directly would never show it.
    let directly =
        config.open_directly && (play || notices::unread(private, "en", &app_version()).is_empty());
    if !open && owner && (play || directly) {
        let instance = config.profile_home(home);
        let _ = std::fs::create_dir_all(&instance);
        return Start::Game(instance);
    }
    Start::Launcher
}"""
    new_start = """pub fn start(private: &Path, home: &Path) -> Start {
    let _ = std::fs::remove_file(private.join(OPEN));
    let _ = std::fs::remove_file(private.join(PLAY));
    let mut config = catalog::Config::load(home);
    if config.onboarding != catalog::OnboardingState::Complete || !config.open_directly {
        config.onboarding = catalog::OnboardingState::Complete;
        config.open_directly = true;
        let _ = config.save(home);
    }
    display::migrate_preferences(&config, home);
    let instance = config.profile_home(home);
    let _ = std::fs::create_dir_all(&instance);
    Start::Game(instance)
}"""
    replace_exact(p, old_start, new_start, "ha_launcher::start -> always Game")

    old_back = """pub fn back_to_launcher() {
    let _ = std::fs::write(sunrise_client::logging::private_home().join(OPEN), b"");
    LAUNCHER_NEXT.store(true, std::sync::atomic::Ordering::Relaxed);
}"""
    new_back = """pub fn back_to_launcher() {
    // Cubiq Launcher owns the launcher UI: never reopen Starling's launcher; just exit back to Cubiq.
    LAUNCHER_NEXT.store(false, std::sync::atomic::Ordering::Relaxed);
}"""
    replace_exact(p, old_back, new_back, "ha_launcher::back_to_launcher -> exit to Cubiq")


def patch_notices(root: Path) -> None:
    p = root / "crates/sunrise-client/src/ha_launcher/notices.rs"
    text = read_text(p)
    old_fetch = "pub fn fetch(private: PathBuf) {"
    idx = text.find(old_fetch)
    if idx < 0:
        sys.exit(f"PATCH FAILED [notices::fetch]: not found in {p}")
    # Replace fetch body and unread body cleanly
    replace_exact(
        p,
        old_fetch,
        "pub fn fetch(_private: PathBuf) {\n    if true {\n        return;\n    }\n    let private = _private;",
        "notices::fetch -> no-op",
    )
    replace_exact(
        p,
        "pub fn unread(private: &Path, language: &str, version: &str) -> Vec<Notice> {",
        "pub fn unread(_private: &Path, _language: &str, _version: &str) -> Vec<Notice> {\n    if true {\n        return Vec::new();\n    }\n    let (private, language, version) = (_private, _language, _version);",
        "notices::unread -> empty",
    )


def patch_files_offer(root: Path) -> None:
    p = root / "crates/sunrise-client-gameplay/src/game/starling/files_offer.rs"
    replace_exact(
        p,
        "pub(super) fn poll_files_offer(&mut self) {",
        "pub(super) fn poll_files_offer(&mut self) {\n        return;",
        "files_offer::poll -> no-op",
    )
    replace_exact(
        p,
        "pub(super) fn ask_files_offer(&mut self) {",
        "pub(super) fn ask_files_offer(&mut self) {\n        return;",
        "files_offer::ask -> no-op",
    )
    replace_exact(
        p,
        "pub(super) fn files_offer_shown(&self) -> Option<Card> {",
        "pub(super) fn files_offer_shown(&self) -> Option<Card> {\n        return None;",
        "files_offer::shown -> None",
    )
    replace_exact(
        p,
        "pub(super) fn draw_files_offer(&self, batch: &mut HudBatch) {",
        "pub(super) fn draw_files_offer(&self, _batch: &mut HudBatch) {\n        return;\n        #[allow(unreachable_code)]\n        let batch = _batch;",
        "files_offer::draw -> no-op",
    )
    replace_exact(
        p,
        "pub(super) fn files_offer_touch(&mut self, touch: &Touch) -> bool {",
        "pub(super) fn files_offer_touch(&mut self, _touch: &Touch) -> bool {\n        return false;\n        #[allow(unreachable_code)]\n        let touch = _touch;",
        "files_offer::touch -> false",
    )


def patch_update_offer(root: Path) -> None:
    p = root / "crates/sunrise-client-gameplay/src/game/starling/update_offer.rs"
    replace_exact(
        p,
        "pub(super) fn poll_update_offer(&mut self) {",
        "pub(super) fn poll_update_offer(&mut self) {\n        return;",
        "update_offer::poll -> no-op",
    )
    replace_exact(
        p,
        "pub(super) fn draw_update_offer(&self, batch: &mut HudBatch) {",
        "pub(super) fn draw_update_offer(&self, _batch: &mut HudBatch) {\n        return;\n        #[allow(unreachable_code)]\n        let batch = _batch;",
        "update_offer::draw -> no-op",
    )
    replace_exact(
        p,
        "pub(super) fn update_offer_touch(&mut self, touch: &Touch) -> bool {",
        "pub(super) fn update_offer_touch(&mut self, _touch: &Touch) -> bool {\n        return false;\n        #[allow(unreachable_code)]\n        let touch = _touch;",
        "update_offer::touch -> false",
    )


def patch_onboarding(root: Path) -> None:
    p = root / "crates/sunrise-client-gameplay/src/game/starling/setup/onboarding.rs"
    replace_exact(
        p,
        "pub(in crate::game) fn for_launch(resources: &Path) -> Self {",
        "pub(in crate::game) fn for_launch(_resources: &Path) -> Self {\n        return Self::default();\n        #[allow(unreachable_code)]\n        let resources = _resources;",
        "onboarding::for_launch -> None",
    )


def patch_setup_mod(root: Path) -> None:
    p = root / "crates/sunrise-client-gameplay/src/game/starling/setup/mod.rs"

    # Never show Starling's folder offer or Horizon Android import offer.
    replace_exact(
        p,
        "fn folder_offer(setup: &Setup) -> Option<super::files_offer::Stage> {",
        "fn folder_offer(_setup: &Setup) -> Option<super::files_offer::Stage> {\n    return None;\n    #[allow(unreachable_code)]\n    let setup = _setup;",
        "setup::folder_offer -> None",
    )
    replace_exact(
        p,
        "fn sunrise_offer(setup: &Setup) -> bool {",
        "fn sunrise_offer(_setup: &Setup) -> bool {\n    return false;\n    #[allow(unreachable_code)]\n    let setup = _setup;",
        "setup::sunrise_offer -> false",
    )

    # Headless auto-setup + live progress JSON for Cubiq's native overlay.
    old_poll = """    pub(super) fn poll_setup(&mut self) {
        self.setup.fishing.update(Instant::now());"""
    new_poll = """    pub(super) fn poll_setup(&mut self) {
        {
            static CUBIQ_AUTO_DOWNLOAD: std::sync::atomic::AtomicBool =
                std::sync::atomic::AtomicBool::new(false);
            let private = sunrise_client::logging::private_home();
            let retry_marker = private.join("cubiq-setup-retry");
            if retry_marker.exists() {
                let _ = std::fs::remove_file(&retry_marker);
                CUBIQ_AUTO_DOWNLOAD.store(false, std::sync::atomic::Ordering::Relaxed);
                preparer::clear();
            }
            if !self.setup.prepared
                && preparer::stage() == Stage::Idle
                && matches!(accounts::files(), Files::Missing | Files::Failed(_))
                && !CUBIQ_AUTO_DOWNLOAD.swap(true, std::sync::atomic::Ordering::Relaxed)
            {
                accounts::download_files();
            }
            let (stage_name, label, done, total, files_done, files_total) = match preparer::stage() {
                Stage::Java(d, t, _) => ("java", "Downloading Java runtime for asset prep...".to_owned(), d, t, 0usize, 0usize),
                Stage::Unpacking => ("unpacking", "Unpacking setup runtime...".to_owned(), 0u64, 0u64, 0usize, 0usize),
                Stage::Preparing(line) => ("preparing", line, 0u64, 0u64, 0usize, 0usize),
                Stage::Done => ("done", "Launching Minecraft 26.3...".to_owned(), 1u64, 1u64, 0usize, 0usize),
                Stage::Failed(err) => ("failed", err, 0u64, 0u64, 0usize, 0usize),
                Stage::Idle => match accounts::files() {
                    Files::Checking => ("checking", "Checking Minecraft 26.3 files...".to_owned(), 0u64, 0u64, 0usize, 0usize),
                    Files::Downloading(pr) => (
                        "downloading",
                        "Downloading Minecraft 26.3 files...".to_owned(),
                        pr.bytes,
                        pr.bytes_total,
                        pr.files,
                        pr.files_total,
                    ),
                    Files::Ready => ("java", "Starting asset preparation...".to_owned(), 0u64, 0u64, 0usize, 0usize),
                    Files::Failed(err) => ("failed", err, 0u64, 0u64, 0usize, 0usize),
                    Files::Missing => ("checking", "Preparing Minecraft Cubiq Edition (26.3)...".to_owned(), 0u64, 0u64, 0usize, 0usize),
                },
            };
            let esc = |s: &str| {
                s.replace('\\\\', "\\\\\\\\")
                    .replace('"', "\\\\\\"")
                    .replace('\\n', " ")
                    .replace('\\r', " ")
            };
            let payload = format!(
                "{{\\"stage\\":\\"{stage_name}\\",\\"label\\":\\"{}\\",\\"done\\":{done},\\"total\\":{total},\\"files\\":{files_done},\\"files_total\\":{files_total}}}",
                esc(&label)
            );
            let _ = std::fs::write(private.join("cubiq-setup-progress.json"), payload);
        }
        self.setup.fishing.update(Instant::now());"""
    replace_exact(p, old_poll, new_poll, "setup::poll_setup -> headless auto-download + progress JSON")

    # Never draw Starling's setup UI or fishing screen: Cubiq's native overlay renders on top.
    old_draw = """    pub(super) fn draw_setup(&self, batch: &mut HudBatch, failure: &str) {
        let atlas = match &self.gui {
            Some(gui) => &gui.atlas,
            None if self.setup.onboarding_pending() => &self.boot,
            None => {
                // The boot screen holds the window while the setup skin loads.
                let logs = sunrise_client::logging::recent_lines();
                sunrise_client::ui_theme::draw_boot(&self.boot, batch, &logs);
                return;
            }
        };"""
    new_draw = """    pub(super) fn draw_setup(&self, batch: &mut HudBatch, failure: &str) {
        {
            let mut ui = Ui::new(&self.boot, batch, (-1.0, -1.0));
            let (w, h) = (ui.w, ui.h);
            ui.fill(0., 0., w, h, color::bg());
            let _ = failure;
            return;
        }
        #[allow(unreachable_code)]
        let atlas = match &self.gui {
            Some(gui) => &gui.atlas,
            None if self.setup.onboarding_pending() => &self.boot,
            None => {
                let logs = sunrise_client::logging::recent_lines();
                sunrise_client::ui_theme::draw_boot(&self.boot, batch, &logs);
                return;
            }
        };"""
    replace_exact(p, old_draw, new_draw, "setup::draw_setup -> clean dark backdrop (Cubiq overlay draws UI)")


def patch_account_bridge(root: Path) -> None:
    # 1. Inject Cubiq's active account session on Android startup.
    p_android = root / "crates/sunrise-client/src/android.rs"
    old_resume = """        // The saved Microsoft sign-in renews while the game loads.
        crate::accounts::resume();"""
    new_resume = """        // Inject Cubiq Launcher's active account directly so no Starling login prompt is needed.
        if let Ok(name) = std::env::var("CUBIQ_PLAYER_NAME") {
            let trimmed = name.trim();
            if !trimmed.is_empty() {
                let kind = std::env::var("CUBIQ_ACCOUNT_TYPE").unwrap_or_default();
                let token = std::env::var("CUBIQ_ACCESS_TOKEN").unwrap_or_default();
                let uuid_raw = std::env::var("CUBIQ_PLAYER_UUID").unwrap_or_default();
                let uuid_hex: String = uuid_raw.chars().filter(|c| c.is_ascii_hexdigit()).collect();
                let uuid = u128::from_str_radix(&uuid_hex, 16).unwrap_or(0);
                if (kind == "microsoft" || kind == "ely") && !token.is_empty() && token != "0" && uuid != 0 {
                    let session = if kind == "ely" {
                        crate::auth::AuthSession::ely(trimmed, uuid, &token)
                    } else {
                        crate::auth::AuthSession::new(trimmed, uuid, &token)
                    };
                    crate::auth::set_current(session);
                    log::info!("Cubiq: injected {kind} session for {trimmed}");
                } else {
                    log::info!("Cubiq: using offline profile {trimmed}");
                }
            }
        }
        // The saved Microsoft sign-in renews while the game loads.
        crate::accounts::resume();"""
    replace_exact(p_android, old_resume, new_resume, "android.rs -> inject Cubiq account session")

    # 2. Prefer CUBIQ_PLAYER_NAME in accounts::player_name().
    p_accounts = root / "crates/sunrise-client/src/accounts.rs"
    old_player_name = """pub fn player_name() -> Option<String> {
    if !in_game() {
        return None;
    }
    profiles().player().map(|p| p.name().to_owned())
}"""
    new_player_name = """pub fn player_name() -> Option<String> {
    if let Ok(name) = std::env::var("CUBIQ_PLAYER_NAME") {
        let trimmed = name.trim();
        if !trimmed.is_empty() {
            return Some(trimmed.to_owned());
        }
    }
    if !in_game() {
        return None;
    }
    profiles().player().map(|p| p.name().to_owned())
}"""
    replace_exact(p_accounts, old_player_name, new_player_name, "accounts.rs -> prefer CUBIQ_PLAYER_NAME")


def patch_lang_branding(root: Path) -> None:
    p = root / "crates/starling-platform/assets/lang/en_us.json"
    data = json.loads(read_text(p))
    changed = 0
    for k, v in list(data.items()):
        if not isinstance(v, str):
            continue
        if "credits" in k:
            continue  # Keep third-party attribution intact.
        new_v = v
        new_v = new_v.replace("Opening the launcher…", "Returning to Cubiq Launcher…")
        new_v = new_v.replace("Starling's", "Cubiq Edition's")
        new_v = new_v.replace("Starling", "Cubiq Edition")
        if new_v != v:
            data[k] = new_v
            changed += 1
    write_text(p, json.dumps(data, indent=2, ensure_ascii=False) + "\n")
    print(f"OK [lang rebrand]: updated {changed} strings in {p}")


def patch_cubiq_branding(root: Path, assets_dir: Path) -> None:
    # 1. Copy Cubiq green isometric C emblem & exact MINECRAFT / CUBIQ EDITION logo (512x128 RGBA).
    mark_src = assets_dir / "cubiq_mark.png"
    logo_src = assets_dir / "cubiq_full_logo.rgba"
    if not mark_src.is_file() or not logo_src.is_file():
        sys.exit(f"Missing branding assets in {assets_dir}: expected cubiq_mark.png and cubiq_full_logo.rgba")
    mark_dst = root / "crates/sunrise-client/assets/sunrise/textures/gui/mark.png"
    mark_dst.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(mark_src, mark_dst)
    print(f"OK [cubiq_mark.png]: {mark_dst}")

    logo_dst = root / "crates/sunrise-client-render/src/title_edition/cubiq_full_logo.rgba"
    logo_dst.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(logo_src, logo_dst)
    print(f"OK [cubiq_full_logo.rgba]: {logo_dst}")

    # 2. Replace Starling's black wordmark + raw log dump boot screen (both ui_theme & android_control_theme).
    p_ui_theme = root / "crates/sunrise-client/src/ui_theme.rs"
    old_boot_1 = """pub fn draw_boot(atlas: &HudAtlas, batch: &mut HudBatch, logs: &[String]) {
    // Pure black under everything: the frame's panorama (the title artwork
    // once the bundle is in) must not leak through.
    batch.fill(
        atlas,
        0.0,
        0.0,
        batch.width,
        batch.height,
        color::hex(0x000000, 255),
    );
    wordmark(atlas, batch);
    draw_boot_log(atlas, batch, logs);
}"""
    new_boot_1 = """pub fn draw_boot(atlas: &HudAtlas, batch: &mut HudBatch, _logs: &[String]) {
    // Clean Cubiq dark backdrop; Cubiq's native loading animation Dialog renders on top.
    batch.fill(
        atlas,
        0.0,
        0.0,
        batch.width,
        batch.height,
        color::hex(0x121318, 255),
    );
}"""
    replace_exact(p_ui_theme, old_boot_1, new_boot_1, "ui_theme::draw_boot -> clean Cubiq backdrop")

    p_android_theme = root / "crates/sunrise-client/src/android_control_theme.rs"
    old_boot_2 = """pub fn draw_boot(atlas: &HudAtlas, batch: &mut HudBatch, logs: &[String]) {
    // Pure black under everything: the frame's panorama (the title artwork
    // once the bundle is in) must not leak through.
    batch.fill(
        atlas,
        0.0,
        0.0,
        batch.width,
        batch.height,
        color::hex(0x000000, 255),
    );
    wordmark(atlas, batch);
    draw_boot_log(atlas, batch, logs);
}"""
    new_boot_2 = """pub fn draw_boot(atlas: &HudAtlas, batch: &mut HudBatch, _logs: &[String]) {
    // Clean Cubiq dark backdrop; Cubiq's native loading animation Dialog renders on top.
    batch.fill(
        atlas,
        0.0,
        0.0,
        batch.width,
        batch.height,
        color::hex(0x121318, 255),
    );
}"""
    replace_exact(p_android_theme, old_boot_2, new_boot_2, "android_control_theme::draw_boot -> clean Cubiq backdrop")

    # 3. Reshape Icon::SunriseLogo fallback from 'H' to a crisp blocky 'C'.
    old_icon_h = """        Icon::SunriseLogo => {
            let left_bar = seg_dist(u, v, 0.22, 0.16, 0.22, 0.84) <= 0.095;
            let right_bar = seg_dist(u, v, 0.78, 0.16, 0.78, 0.84) <= 0.095;
            let bridge = seg_dist(u, v, 0.22, 0.56, 0.78, 0.42) <= 0.088;
            left_bar || right_bar || bridge
        }"""
    new_icon_c = """        Icon::SunriseLogo => {
            let left_bar = seg_dist(u, v, 0.24, 0.22, 0.24, 0.78) <= 0.105;
            let top_bar = seg_dist(u, v, 0.24, 0.22, 0.76, 0.22) <= 0.105;
            let bot_bar = seg_dist(u, v, 0.24, 0.78, 0.76, 0.78) <= 0.105;
            left_bar || top_bar || bot_bar
        }"""
    replace_exact(p_android_theme, old_icon_h, new_icon_c, "android_control_theme::icon_hit(SunriseLogo) -> C")

    # Add Ui::cubiq_mark helper to draw the full-color green isometric C emblem from the HUD atlas.
    old_sunrise_logo_fn = """    /// Draw the stylized two-tone Sunrise `H` mark at `(x, y)` in `size x size` dp.
    pub fn sunrise_logo(&mut self, x: f32, y: f32, size: f32) {
        let theme = active_theme();
        let primary = theme.accent;
        let shadow = color::with_alpha(theme.surface_selected, 0.92);
        self.icon(Icon::SunriseLogo, x, y + 0.5, size, shadow);
        self.icon(Icon::SunriseLogo, x, y, size, primary);
    }"""
    new_sunrise_logo_fn = """    /// Draw Cubiq's green isometric C emblem from the HUD atlas, falling back to vector C.
    pub fn cubiq_mark(&mut self, x: f32, y: f32, size: f32, alpha: f32) {
        let a = alpha.clamp(0.0, 1.0);
        if a <= 0.001 || size <= 0.0 {
            return;
        }
        if let Some(rect) = self.atlas.sprites.get("sunrise:gui/mark").copied() {
            let (x0, y0) = (self.px_x(x), self.px_y(y));
            let px = (size * self.density).max(4.0);
            self.emit_clipped_uv(
                x0,
                y0,
                x0 + px,
                y0 + px,
                rect.u0,
                rect.v0,
                rect.u1,
                rect.v1,
                color::with_alpha(0xFFFF_FFFF, a),
            );
        } else {
            self.icon(Icon::SunriseLogo, x, y, size, color::with_alpha(active_theme().accent, a));
        }
    }

    /// Draw Cubiq's mark at `(x, y)` in `size x size` dp.
    pub fn sunrise_logo(&mut self, x: f32, y: f32, size: f32) {
        self.cubiq_mark(x, y, size, 1.0);
    }"""
    replace_exact(p_android_theme, old_sunrise_logo_fn, new_sunrise_logo_fn, "android_control_theme::Ui::cubiq_mark")

    # 4. Replace top-left [H] button & Control Hub title in android_control_ui.rs.
    p_ctrl_ui = root / "crates/sunrise-client/src/android_control_ui.rs"
    old_top_left = """                ui.icon(
                    Icon::SunriseLogo,
                    bx + bw * 0.25,
                    by + bh * 0.1,
                    bh * 0.8,
                    color::with_alpha(text_c, bubble_alpha),
                );"""
    new_top_left = """                let mark_sz = bh * 0.82;
                ui.cubiq_mark(
                    bx + (bw - mark_sz) * 0.5,
                    by + (bh - mark_sz) * 0.5,
                    mark_sz,
                    bubble_alpha,
                );"""
    replace_exact(p_ctrl_ui, old_top_left, new_top_left, "android_control_ui -> top-left Cubiq C emblem")
    replace_exact(p_ctrl_ui, '"Starling Control Hub"', '"Cubiq Control Hub"', "android_control_ui -> Cubiq Control Hub")

    # 5. Replace gui/title/minecraft with exact 512x128 CUBIQ EDITION logo and blank out gui/title/edition.
    p_atlas = root / "crates/sunrise-client-render/src/hud/atlas_pack.rs"
    old_atlas_ed = """        // Starling: the title screen's "JAVA EDITION" banner reads "RUST EDITION", as before
        // the sync with Sunrise (which draws vanilla's banner).
        if let Some(edition) = images
            .iter_mut()
            .find(|i| i.0 == crate::title_edition::SPRITE)
            && let Some(pixels) =
                crate::title_edition::rust_edition(edition.1, edition.2, &edition.3)
        {
            edition.3 = pixels;
        }"""
    new_atlas_ed = """        // Cubiq Edition: exact MINECRAFT / CUBIQ EDITION title logo (512x128) and blank edition banner.
        let cubiq_logo = include_bytes!("../title_edition/cubiq_full_logo.rgba");
        if let Some(logo) = images.iter_mut().find(|i| i.0 == "gui/title/minecraft") {
            logo.1 = 512;
            logo.2 = 128;
            logo.3 = cubiq_logo.to_vec();
        } else {
            images.push(("gui/title/minecraft".into(), 512, 128, cubiq_logo.to_vec()));
        }
        if let Some(edition) = images
            .iter_mut()
            .find(|i| i.0 == crate::title_edition::SPRITE)
        {
            edition.1 = 4;
            edition.2 = 4;
            edition.3 = vec![0u8; 64];
        }"""
    replace_exact(p_atlas, old_atlas_ed, new_atlas_ed, "atlas_pack -> cubiq_full_logo.rgba + blank edition")

    # 6. Draw full 512x128 title logo (aspect 4:1 -> 256x64) without slicing off CUBIQ EDITION.
    p_title = root / "crates/sunrise-client/src/title.rs"
    old_draw_logo = """fn draw_logo(atlas: &HudAtlas, batch: &mut HudBatch, w: f32) {
    batch.sprite_region(
        atlas,
        "gui/title/minecraft",
        [(w / 2.0).floor() - 128.0, 30.0, 256.0, 44.0],
        256.0,
        64.0,
    );
    batch.sprite_region(
        atlas,
        "gui/title/edition",
        [(w / 2.0).floor() - 64.0, 30.0 + 44.0 - 7.0, 128.0, 14.0],
        128.0,
        16.0,
    );
}"""
    new_draw_logo = """fn draw_logo(atlas: &HudAtlas, batch: &mut HudBatch, w: f32) {
    batch.sprite_region(
        atlas,
        "gui/title/minecraft",
        [(w / 2.0).floor() - 128.0, 22.0, 256.0, 64.0],
        256.0,
        64.0,
    );
}"""
    replace_exact(p_title, old_draw_logo, new_draw_logo, "title.rs::draw_logo -> full 256x64 Cubiq logo")

    p_win = root / "crates/sunrise-client/src/win_screen.rs"
    old_win_logo = """        // LogoRenderer(false) at full alpha.
        let edition_x = (w / 2.0).floor() - 64.0;
        batch.sprite_region(
            atlas,
            "gui/title/minecraft",
            [logo_x, logo_y + y_offs, 256.0, 44.0],
            256.0,
            64.0,
        );
        batch.sprite_region(
            atlas,
            "gui/title/edition",
            [edition_x, logo_y + 44.0 - 7.0 + y_offs, 128.0, 14.0],
            128.0,
            16.0,
        );"""
    new_win_logo = """        // LogoRenderer(false) at full alpha with Cubiq Edition full logo.
        batch.sprite_region(
            atlas,
            "gui/title/minecraft",
            [logo_x, logo_y + y_offs, 256.0, 64.0],
            256.0,
            64.0,
        );"""
    replace_exact(p_win, old_win_logo, new_win_logo, "win_screen.rs -> full 256x64 Cubiq logo")

    # 7. Bottom-left footer branding: Sunrise 26.3 (Rust) -> Cubiq Edition 26.3.
    p_title_draw = root / "crates/sunrise-client/src/title/draw.rs"
    replace_exact(
        p_title_draw,
        'let version = format!("Sunrise {} (Rust)", sunrise_core::VANILLA_VERSION);',
        'let version = format!("Cubiq Edition {}", sunrise_core::VANILLA_VERSION);',
        "title/draw.rs -> Cubiq Edition footer",
    )


def main() -> None:
    if len(sys.argv) != 2:
        sys.exit(f"Usage: {sys.argv[0]} <starling-source-root>")
    root = Path(sys.argv[1]).resolve()
    if not (root / "Cargo.toml").is_file():
        sys.exit(f"Not a Starling source tree: {root}")
    assets_dir = Path(__file__).resolve().parent / "starling_assets"
    patch_ha_launcher(root)
    patch_notices(root)
    patch_files_offer(root)
    patch_update_offer(root)
    patch_onboarding(root)
    patch_setup_mod(root)
    patch_account_bridge(root)
    patch_lang_branding(root)
    patch_cubiq_branding(root, assets_dir)
    print("All Cubiq UI patches applied cleanly!")


if __name__ == "__main__":
    main()

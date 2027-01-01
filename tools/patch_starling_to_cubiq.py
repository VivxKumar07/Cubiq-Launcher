#!/usr/bin/env python3
"""Patch Starling v0.9.4 source tree to strip all Starling launcher/setup UI and
integrate cleanly with Cubiq Launcher (headless 26.3 setup + progress JSON +
Cubiq account env injection + clean Cubiq branding).

Run in GitHub Actions against an extracted starling-client/starling v0.9.4 tree:
    python3 tools/patch_starling_to_cubiq.py /path/to/starling-src
"""

import json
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


def main() -> None:
    if len(sys.argv) != 2:
        sys.exit(f"Usage: {sys.argv[0]} <starling-source-root>")
    root = Path(sys.argv[1]).resolve()
    if not (root / "Cargo.toml").is_file():
        sys.exit(f"Not a Starling source tree: {root}")
    patch_ha_launcher(root)
    patch_notices(root)
    patch_files_offer(root)
    patch_update_offer(root)
    patch_onboarding(root)
    patch_setup_mod(root)
    patch_account_bridge(root)
    patch_lang_branding(root)
    print("All Cubiq UI patches applied cleanly!")


if __name__ == "__main__":
    main()

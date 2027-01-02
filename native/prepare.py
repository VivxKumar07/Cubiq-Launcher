from pathlib import Path
import shutil

root = Path("engine")
shutil.copytree("native/horizon", root / "crates/cubiq-horizon-android")
manifest = root / "Cargo.toml"
data = manifest.read_text()
assert data.count("\nmembers = [") == 1
manifest.write_text(data.replace("\nmembers = [", '\nmembers = [\n    "crates/cubiq-horizon-android",'))
client = root / "crates/horizon-client/src"
with (client / "lib.rs").open("a") as out:
    out.write("""
#[cfg(target_os = "android")]
pub mod cubiq_android {
    use winit::platform::android::{activity::AndroidApp, EventLoopBuilderExtAndroid};
    use winit::{event_loop::EventLoop, error::EventLoopError};
    pub static APP: std::sync::OnceLock<AndroidApp> = std::sync::OnceLock::new();
    pub fn event_loop() -> Result<EventLoop<()>, EventLoopError> {
        EventLoop::builder().with_android_app(APP.get().expect("missing activity").clone()).build()
    }
}
""")
for name in ("loading_screen", "no_resources", "resource_loader"):
    file = client / f"game/runtime/{name}.rs"
    data = file.read_text()
    assert data.count("EventLoop::new()?") == 1
    file.write_text(data.replace("EventLoop::new()?", "crate::cubiq_android::event_loop()?"))

# Starling f1a187f, third_party/android-activity/src/native_activity/glue.rs:
# reserve the guest stack plus host headroom on the thread that owns the looper.
import hashlib
import io
import tarfile
import urllib.request

archive = urllib.request.urlopen(
    "https://static.crates.io/crates/android-activity/android-activity-0.6.1.crate", timeout=60
).read()
assert hashlib.sha256(archive).hexdigest() == "0f2a1bb052857d5dd49572219344a7332b31b76405648eabac5bc68978251bcd"
with tarfile.open(fileobj=io.BytesIO(archive)) as tar:
    tar.extractall(root / "third_party", filter="data")
glue = root / "third_party/android-activity-0.6.1/src/native_activity/glue.rs"
data = glue.read_text()
start = data.index("std::thread::spawn(move || {")
end = data.index("});", start)
data = (data[:start] + "std::thread::Builder::new().name(String::from(\"android_main\")).stack_size(136 * 1024 * 1024).spawn(move || {" +
        data[start + len("std::thread::spawn(move || {"):end] +
        '}).expect("spawn Android game thread");' + data[end+3:])
glue.write_text(data)
data = manifest.read_text()
assert data.count("[patch.crates-io]") == 1
manifest.write_text(data.replace("[patch.crates-io]", '[patch.crates-io]\nandroid-activity = { path = "third_party/android-activity-0.6.1" }'))

# Bionic provides pthread_getattr_np, but Horizon only queries it on desktop.
# Keep the reservation check for both the server and client worker threads.
stack = root / "crates/horizon-guest-stack/src/lib.rs"
data = stack.read_text()
anchor = "fn inspect(frame: usize) -> Measured {"
assert data.count(anchor) == 1
data = data.replace(anchor, r'''
#[cfg(target_os = "android")]
fn inspect(frame: usize) -> Measured {
    let mut attrs = std::mem::MaybeUninit::<libc::pthread_attr_t>::uninit();
    let mut base = std::ptr::null_mut();
    let mut size = 0;
    // SAFETY: the calling thread is live. The attribute object is initialized
    // on success, read exactly once, then destroyed before returning.
    unsafe {
        if libc::pthread_getattr_np(libc::pthread_self(), attrs.as_mut_ptr()) != 0 {
            return Err((usize::MAX, "GuestStackUnavailable: pthread_getattr_np failed"));
        }
        let status = libc::pthread_attr_getstack(attrs.as_ptr(), &mut base, &mut size);
        libc::pthread_attr_destroy(attrs.as_mut_ptr());
        if status != 0 || base.is_null() {
            return Err((usize::MAX, "GuestStackUnavailable: pthread_attr_getstack failed"));
        }
    }
    let low = base as usize;
    if size < REQUIRED || !(low..low.saturating_add(size)).contains(&frame) {
        return Err((usize::MAX, "GuestStackUnavailable: insufficient Android stack"));
    }
    Ok(0)
}

#[cfg(not(target_os = "android"))]
fn inspect(frame: usize) -> Measured {''')
stack.write_text(data)

# Feed Cubiq's existing GLFW layout events to winit on the Android looper.
winit = root / "third_party/winit-0.30.13"
archive = urllib.request.urlopen("https://static.crates.io/crates/winit/winit-0.30.13.crate", timeout=60).read()
assert hashlib.sha256(archive).hexdigest() == "a6755fa58a9f8350bd1e472d4c3fcc25f824ec358933bba33306d0b63df5978d"
with tarfile.open(fileobj=io.BytesIO(archive)) as tar:
    tar.extractall(winit.parent, filter="data")
manifest.write_text(manifest.read_text().replace("[patch.crates-io]", '[patch.crates-io]\nwinit = { path = "third_party/winit-0.30.13" }'))
shutil.copy("native/cubiq.rs",winit/"src/cubiq.rs")
with (winit/"src/lib.rs").open("a") as out:
    out.write('\n#[cfg(target_os="android")]\n#[allow(missing_docs)] pub mod cubiq;\n')
keys = {32:"Space",39:"Quote",44:"Comma",45:"Minus",46:"Period",47:"Slash",59:"Semicolon",61:"Equal",91:"BracketLeft",92:"Backslash",93:"BracketRight",96:"Backquote"}
for start, names in [
    (48,["Digit"+str(i) for i in range(10)]),
    (65,["Key"+chr(i) for i in range(65,91)]),
    (256,"Escape Enter Tab Backspace Insert Delete ArrowRight ArrowLeft ArrowDown ArrowUp PageUp PageDown Home End".split()),
    (280,"CapsLock ScrollLock NumLock PrintScreen Pause".split()),
    (290,["F"+str(i) for i in range(1,26)]),
    (320,["Numpad"+str(i) for i in range(10)]),
    (330,"NumpadDecimal NumpadDivide NumpadMultiply NumpadSubtract NumpadAdd NumpadEnter NumpadEqual".split()),
    (340,"ShiftLeft ControlLeft AltLeft SuperLeft ShiftRight ControlRight AltRight SuperRight ContextMenu".split())
]:
    keys.update(enumerate(names,start))
events = Path("native/events.inc").read_text().replace("CUBIQ_KEYS","\n".join(f"{i} => KeyCode::{k}," for i,k in keys.items()))
backend = winit/"src/platform_impl/android/mod.rs"
data=backend.read_text()
anchor="            pending_redraw |= self.redraw_flag.get_and_reset();"
assert data.count(anchor)==1
data=data.replace(anchor,events+"\n"+anchor)
anchor="pub fn set_cursor_grab(&self, _: CursorGrabMode) -> Result<(), error::ExternalError> {"
assert data.count(anchor)==1
backend.write_text(data.replace(anchor,anchor.replace("_: CursorGrabMode","mode: CursorGrabMode")+"""
        if crate::cubiq::active() {
            crate::cubiq::GRAB.store(!matches!(mode, CursorGrabMode::None), std::sync::atomic::Ordering::Relaxed);
            return Ok(());
        }"""))
touch=client/"game/interface/android_touch.rs"
anchor="fn touch_seen(&mut self) {"
assert touch.read_text().count(anchor)==1
touch.write_text(touch.read_text().replace(anchor,anchor+"\n        if winit::cubiq::active() { return; }"))

# --- Cubiq Edition branding: replace H mark with green C emblem & RUST/JAVA EDITION with CUBIQ EDITION ---
import json
mark_dst = root / "crates/horizon-client/assets/horizon/textures/gui/mark.png"
shutil.copy("native/assets/cubiq_mark.png", mark_dst)

profile_lines = root / "crates/horizon-client-gameplay/src/profile_lines.rs"
pl_text = profile_lines.read_text(encoding="utf-8")
assert 'fallback: "H".into()' in pl_text
profile_lines.write_text(pl_text.replace('fallback: "H".into()', 'fallback: "C".into()', 1), encoding="utf-8")

settings_draw = root / "crates/horizon-client-ui/src/settings_shell/draw.rs"
sd_text = settings_draw.read_text(encoding="utf-8")
old_mark = '''pub(crate) fn mark(batch: &mut HudBatch, atlas: &HudAtlas, cols: &Columns, title: &str) {
    let (x, y) = (cols.side_x, cols.side_y);
    style::fill(batch, atlas, [x, y + 2.0, 6.0, 6.0], style::accent());
    let horizon = Text::literal("Horizon");
    batch.text_styled(atlas, &horizon, x + 10.0, y, style::WHITE, true);
    let title = Text::literal(title);
    batch.text_styled(atlas, &title, x, y + 10.0, style::muted(), true);
}'''
new_mark = '''pub(crate) fn mark(batch: &mut HudBatch, atlas: &HudAtlas, cols: &Columns, title: &str) {
    let (x, y) = (cols.side_x, cols.side_y);
    if let Some(r) = atlas.sprites.get("horizon:gui/mark").copied() { batch.rect_uv(x, y, 9.0, 9.0, r, u32::MAX); }
    let cubiq = Text::literal("Cubiq");
    batch.text_styled(atlas, &cubiq, x + 12.0, y, style::WHITE, true);
    let title = Text::literal(title);
    batch.text_styled(atlas, &title, x, y + 10.0, style::muted(), true);
}'''
assert sd_text.count(old_mark) == 1
settings_draw.write_text(sd_text.replace(old_mark, new_mark, 1), encoding="utf-8")

logo_dst = root / "crates/horizon-client-render/src/title_edition/cubiq_full_logo.rgba"
shutil.copy("native/assets/cubiq_full_logo.rgba", logo_dst)
atlas_rs = root / "crates/horizon-client-render/src/hud/atlas.rs"
at_text = atlas_rs.read_text(encoding="utf-8")
old_ed_block = '''        let extras_enabled =
            crate::extras::HORIZON_EXTRAS.load(std::sync::atomic::Ordering::Relaxed);
        let live_edition = extras_enabled
            && !images
                .iter()
                .any(|i| i.0 == crate::title_edition::LIVE_SPRITE);
        let edition_palette = if extras_enabled
            && let Some(edition) = images
                .iter_mut()
                .find(|i| i.0 == crate::title_edition::SPRITE)
            && let Some((pixels, palette)) =
                crate::title_edition::rust_edition_with_palette(edition.1, edition.2, &edition.3)
        {
            edition.3 = pixels;
            live_edition.then_some(palette)
        } else {
            None
        };'''
new_ed_block = '''        let cubiq_logo_rgba = include_bytes!("../title_edition/cubiq_full_logo.rgba");
        if let Some(logo) = images.iter_mut().find(|i| i.0 == "gui/title/minecraft") {
            logo.1 = 512;
            logo.2 = 128;
            logo.3 = cubiq_logo_rgba.to_vec();
        } else {
            images.push(("gui/title/minecraft".into(), 512, 128, cubiq_logo_rgba.to_vec()));
        }
        if let Some(edition) = images
            .iter_mut()
            .find(|i| i.0 == crate::title_edition::SPRITE)
        {
            edition.1 = 4;
            edition.2 = 4;
            edition.3 = vec![0u8; 64];
        }
        let edition_palette: Option<crate::title_edition::Palette> = None;'''
assert at_text.count(old_ed_block) == 1
atlas_rs.write_text(at_text.replace(old_ed_block, new_ed_block, 1), encoding="utf-8")

logo_rs = root / "crates/horizon-client/src/title/logo.rs"
lr_text = logo_rs.read_text(encoding="utf-8")
old_lr = '''pub(super) fn draw_minecraft_logo(atlas: &HudAtlas, batch: &mut HudBatch, w: f32) {
    batch.texture_blit(
        atlas,
        "gui/title/minecraft",
        [(w / 2.0).floor() - 128.0, 30.0, 256.0, 44.0],
        [0.0; 2],
        [256.0, 64.0],
    );
}

pub(super) fn draw_static_edition(atlas: &HudAtlas, batch: &mut HudBatch, rect: [f32; 4]) {
    // The edition banner is generated in the atlas for Horizon's branding.
    batch.sprite_region(atlas, crate::title_edition::SPRITE, rect, 128.0, 16.0);
}'''
new_lr = '''pub(super) fn draw_minecraft_logo(atlas: &HudAtlas, batch: &mut HudBatch, w: f32) {
    batch.texture_blit(
        atlas,
        "gui/title/minecraft",
        [(w / 2.0).floor() - 128.0, 22.0, 256.0, 64.0],
        [0.0; 2],
        [256.0, 64.0],
    );
}

pub(super) fn draw_static_edition(_atlas: &HudAtlas, _batch: &mut HudBatch, _rect: [f32; 4]) {
    // Cubiq Edition banner is baked directly into gui/title/minecraft (512x128).
}'''
assert lr_text.count(old_lr) == 1
logo_rs.write_text(lr_text.replace(old_lr, new_lr, 1), encoding="utf-8")

win_rs = root / "crates/horizon-client/src/win_screen.rs"
wr_text = win_rs.read_text(encoding="utf-8")
old_wr = '''        // LogoRenderer(false) at full alpha.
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
            crate::title_edition::SPRITE,
            [edition_x, logo_y + 44.0 - 7.0 + y_offs, 128.0, 14.0],
            128.0,
            16.0,
        );'''
new_wr = '''        // LogoRenderer(false) at full alpha with Cubiq Edition full logo.
        batch.sprite_region(
            atlas,
            "gui/title/minecraft",
            [logo_x, logo_y + y_offs, 256.0, 64.0],
            256.0,
            64.0,
        );'''
assert wr_text.count(old_wr) == 1
win_rs.write_text(wr_text.replace(old_wr, new_wr, 1), encoding="utf-8")

# Rebrand user-visible Horizon labels in en_us.json to Cubiq Edition (keep URLs/commands/keys intact).
lang_path = root / "crates/horizon-client/assets/horizon/lang/en_us.json"
lang = json.loads(lang_path.read_text(encoding="utf-8"))
for k, v in list(lang.items()):
    if isinstance(v, str) and "http" not in v and "horizon-prepare" not in v:
        lang[k] = v.replace("Horizon's", "Cubiq's").replace("Horizon", "Cubiq")
lang_path.write_text(json.dumps(lang, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
print("Applied Cubiq C mark, CUBIQ EDITION title banner, and Cubiq UI labels!")

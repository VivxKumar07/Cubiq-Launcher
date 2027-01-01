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

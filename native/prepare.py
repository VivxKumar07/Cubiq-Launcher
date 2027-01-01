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

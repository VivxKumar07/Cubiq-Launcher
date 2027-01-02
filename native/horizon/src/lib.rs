// NativeActivity entry adapted from Starling's sunrise-client/src/android_lib.rs
// (f1a187f08476fd77fd866b426e273d811cc119e7, LGPL-3.0-or-later).
mod controls;
use winit::platform::android::activity::AndroidApp;

#[no_mangle]
fn android_main(app: AndroidApp) {
    let Some(files) = app.internal_data_path() else { return };
    let err_path = files.join("android-error.txt");
    std::panic::set_hook(Box::new(move |info| {
        let _ = std::fs::write(&err_path, format!("26.4.1 panic: {info}"));
    }));
    winit::cubiq::ACTIVE.store(std::env::var_os("CUBIQ_OVERLAY").is_some(), std::sync::atomic::Ordering::Relaxed);
    let home = files.join("app_data/26.4.1");
    if std::fs::create_dir_all(&home).and_then(|_| std::env::set_current_dir(&home)).is_err() {
        return;
    }
    let resources = files.join(".local/horizon-client/26.4.1");
    let mut args = vec![
        "--resources".into(), resources.display().to_string(),
        "--game-dir".into(), home.display().to_string(),
        "--home".into(), home.display().to_string(),
    ];
    if !home.join("options.txt").exists() {
        args.extend(["--render-distance".into(),"5".into()]);
    }
    horizon_client::entry::set_args(args);
    if horizon_client::cubiq_android::APP.set(app).is_err() { return; }
    horizon_mod_host::register_platform();
    let startup = horizon_client::entry::prepare();
    horizon_mod_host::main_with(Vec::new(), &[], &[], startup);
    // NativeActivity has a dedicated process. A second game cannot reuse winit or the engine singletons.
    std::process::exit(0);
}

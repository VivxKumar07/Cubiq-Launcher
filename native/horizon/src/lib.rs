// NativeActivity entry adapted from Starling's sunrise-client/src/android_lib.rs
// (f1a187f08476fd77fd866b426e273d811cc119e7, LGPL-3.0-or-later).
use winit::platform::android::activity::AndroidApp;

#[no_mangle]
fn android_main(app: AndroidApp) {
    let Some(files) = app.internal_data_path() else { return };
    let home = files.join("app_data/26.4.1");
    if std::fs::create_dir_all(&home).and_then(|_| std::env::set_current_dir(&home)).is_err() {
        return;
    }
    let args = std::fs::read_to_string(home.join("horizon-args.txt")).unwrap_or_default();
    horizon_client::entry::set_args(args.lines().filter(|s| !s.is_empty()).map(str::to_owned).collect());
    horizon_client::cubiq_android::APP.set(app).expect("duplicate Android activity");
    horizon_mod_host::register_platform();
    let startup = horizon_client::entry::prepare();
    horizon_mod_host::main_with(Vec::new(), &[], &[], startup);
}

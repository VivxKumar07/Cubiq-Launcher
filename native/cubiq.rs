use std::sync::{Mutex,atomic::{AtomicBool,Ordering}};
pub static GRAB: AtomicBool = AtomicBool::new(false);
pub static ACTIVE: AtomicBool = AtomicBool::new(false);
pub enum Input {
    Key(i32,bool), Position(f64,f64), Delta(f64,f64), Button(i32,bool), Scroll(f32,f32), Text(String)
}
static EVENTS: Mutex<Vec<Input>> = Mutex::new(Vec::new());
pub fn push(input: Input) {
    let mut q = EVENTS.lock().unwrap_or_else(|e| e.into_inner());
    match (q.last_mut(), &input) {
        (Some(Input::Delta(x,y)),Input::Delta(dx,dy)) => { *x += dx; *y += dy; }
        (Some(Input::Position(x,y)),Input::Position(nx,ny)) => { *x = *nx; *y = *ny; }
        _ => q.push(input)
    }
}
pub(crate) fn drain() -> Vec<Input> {
    std::mem::take(&mut *EVENTS.lock().unwrap_or_else(|e| e.into_inner()))
}
pub fn active() -> bool { ACTIVE.load(Ordering::Relaxed) }

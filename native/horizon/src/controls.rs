use jni::{JNIEnv,objects::{JObject,JString}};
use winit::cubiq::{push,Input,GRAB};
use std::sync::atomic::Ordering;

#[no_mangle]
pub extern "system" fn Java_dev_horizon_android_HorizonActivity_nativeIsCursorGrabbed(_:JNIEnv,_:JObject)->u8 {
    GRAB.load(Ordering::Relaxed) as u8
}
#[no_mangle]
pub extern "system" fn Java_dev_horizon_android_HorizonActivity_nativeSendKey(_:JNIEnv,_:JObject,k:i32,d:u8){push(Input::Key(k,d!=0))}
#[no_mangle]
pub extern "system" fn Java_dev_horizon_android_HorizonActivity_nativeSendMouseButton(_:JNIEnv,_:JObject,k:i32,d:u8){push(Input::Button(k,d!=0))}
#[no_mangle]
pub extern "system" fn Java_dev_horizon_android_HorizonActivity_nativeSendCursorDelta(_:JNIEnv,_:JObject,x:f32,y:f32){push(Input::Delta(x.into(),y.into()))}
#[no_mangle]
pub extern "system" fn Java_dev_horizon_android_HorizonActivity_nativeSendCursorPos(_:JNIEnv,_:JObject,x:f32,y:f32){push(Input::Position(x.into(),y.into()))}
#[no_mangle]
pub extern "system" fn Java_dev_horizon_android_HorizonActivity_nativeSendScroll(_:JNIEnv,_:JObject,x:f64,y:f64){push(Input::Scroll(x as f32,y as f32))}
#[no_mangle]
pub extern "system" fn Java_dev_horizon_android_HorizonActivity_nativeSendText(mut env:JNIEnv,_:JObject,value:JString){
    if let Ok(s)=env.get_string(&value){push(Input::Text(s.into()))};
}

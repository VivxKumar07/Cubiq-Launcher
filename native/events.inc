            for input in crate::cubiq::drain() {
                use crate::cubiq::Input;
                use crate::event::{ElementState, MouseButton, WindowEvent};
                use crate::keyboard::{Key, KeyCode, NativeKey, PhysicalKey, KeyLocation};
                let device_id = event::DeviceId(DeviceId(0));
                let state = |down| if down { ElementState::Pressed } else { ElementState::Released };
                let message = match input {
                    Input::Delta(x,y) => {
                        callback(event::Event::DeviceEvent { device_id, event: event::DeviceEvent::MouseMotion {delta:(x,y)} }, self.window_target());
                        continue
                    }
                    Input::Position(x,y) => WindowEvent::CursorMoved { device_id,position:PhysicalPosition::new(x,y) },
                    Input::Button(b,down) => WindowEvent::MouseInput {device_id,state:state(down),button:match b {
                        0=>MouseButton::Left,1=>MouseButton::Right,2=>MouseButton::Middle,3=>MouseButton::Back,4=>MouseButton::Forward,_=>MouseButton::Other(b as u16)
                    }},
                    Input::Scroll(x,y) => WindowEvent::MouseWheel {device_id,delta:event::MouseScrollDelta::LineDelta(x,y),phase:event::TouchPhase::Moved},
                    Input::Text(s) => WindowEvent::Ime(event::Ime::Commit(s)),
                    Input::Key(code,down) => {
                        let key = match code {
                            CUBIQ_KEYS
                            _=>continue
                        };
                        let logical_key = if (32..=96).contains(&code) {
                            Key::Character((code as u8 as char).to_ascii_lowercase().to_string().into())
                        } else { Key::Unidentified(NativeKey::Unidentified) };
                        WindowEvent::KeyboardInput {device_id, is_synthetic:false, event:event::KeyEvent {
                            state:state(down),physical_key:PhysicalKey::Code(key),logical_key,
                            location:KeyLocation::Standard,repeat:false,text:None,platform_specific:KeyEventExtra {}
                        }}
                    }
                };
                callback(event::Event::WindowEvent{window_id:window::WindowId(WindowId),event:message},self.window_target());
            }

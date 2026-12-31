# Cubiq Launcher issue audit

Based on the working tree at 70e8640d including local edits, the December 17–25 tester chat and both December 26 Discord summaries. The summaries cover selected threads. A code path alone does not establish that a report is resolved on a phone.

## Changes in this pass

| Report | Source finding and change | Acceptance check |
| --- | --- | --- |
| Keyboard opens by itself | VMActivity previously recorded every down and up for 1.5 seconds. FieldTapGate now checks one pointer down against editor bounds for up to 400 ms. TouchController keeps pending text for later taps. SdlImeController respects the SDL auto-show preference. Four explicit launcher Search actions disable keyboard-on-focus. | Enter a menu without touching a field. Wait, then tap the field and type. Dismiss, tap again, change screens and test manual keyboard and physical input. Repeat with SDL auto-show off and on. Missing or placeholder bounds require manual input. |
| Two FPS readouts | GameMenuViewWrapper kept the stats window alive independently of button visibility. ZL1InGameController now disables the whole window when leaving ZL1. | Enable FPS and memory, switch ZL1 to ZL2 and back, background and resume. Expect one active overlay and preserved settings. Check mod HUDs separately. |

## Vulkan and game exit follow-up

**Explicit Vulkan selection in Java Edition.** VMActivity requests a SurfaceView and sets its buffer on the UI thread. Before JVM startup it waits up to two seconds for Android to acknowledge the requested dimensions, waiting for a valid surface if it was destroyed. GameLauncher supplies both landscape orientations to SDL. GameResolution uses landscape dimensions for percentage and custom resolutions without changing preferences. If a portrait window persists for 500 ms, the landscape image is fitted inside it. Input and rendering use the same viewport.

**Returning to the launcher.** The close dialog previously terminated the process directly, while a normal JVM return could leave the old VM alive. Normal return, the native exit hook and menu closure now use ZLNativeInvoker. It claims the session once, starts the launcher or error screen before cleanup, then terminates the isolated VM process. Intentional early menu closes bypass the short-session crash heuristic. No changes were made to the separate Horizon process.

**Device acceptance checks still open**

1. Select Vulkan in the affected Java profile. Launch from portrait with rotation locked. Check the menu, world, corners and hotbar. Repeat with rotation enabled, a custom resolution, and after backgrounding and resuming.
2. Save and quit the world, then quit Minecraft. Confirm the launcher appears once, the game notification clears, and another launch succeeds. Repeat with the close dialog from the title screen and the ZL1 close action.
3. Confirm a real failed launch still opens the crash screen. Compare the same profile on OpenGL. The two supplied logs cover other crashes and cannot verify these symptoms.

## Existing work to verify

| Report | Evidence and remaining check |
| --- | --- |
| Settings reset | Tester confirmed fixed December 18. Retest after upgrade and restart. |
| Invisible or duplicated controls | GameHandler selects a single active ZL1 host. ControlLayout initializes visibility and ObservableNormalData avoids double layer switches. Test default and imported layouts after migration and world entry. |
| Rust cursor, typing, physical mouse and keys | HorizonActivity has input forwarding and visibility logic. Verify menu hover, click, text entry and world controls with and without external devices. |
| Swipe and TAB | ControlLayout checks swipeable flags and InputMap maps TAB. Test crossing ELYTRA, AXE and MACE while pressed and verify TAB down and up in game. |
| Recording duration and freeze | DualTrackMuxer subtracts each track's first timestamp. Compare real time and saved duration with and without microphone. Test the freeze separately with recording disabled. |
| Rust versions | HorizonManager allows a bundled 26.3 engine. 26.4 has no engine URL and disallows the bundled binary. It requires a compatible local engine. Verify both on a clean install. |
| OpenGL | HorizonManager accepts gl for WGPU_BACKEND. GameHandler also has Java OpenGL paths. Verify backend initialization on a non-Vulkan device. |
| Discord presence | DiscordRpcManager is wired to ZLApplication, VMActivity and settings. Verify actual status changes and disconnects. |
| Performance | PowerProfile and sustained performance settings exist. Benchmark frame times before adding options. |
| TouchController and Bedrock-style controls | A proxy exists. Swimming, riding, white pressed and latched toggle visuals were not established by this review. Check game-state signals before implementing. |

## December 17 crash logs reviewed

Both supplied logs are from a OnePlus CPH2613 running Fabric 0.20.1 on Minecraft 26.3 with MobileGlues. They show distinct failures.

- **World entry, latest_game (1).log** — At 23:02:59 the hand render pass received a 7956 × 3564 depth attachment for a 3978 × 1782 target. Polypheides reported SCALE 2.0 and BetterResolution wrapped world rendering. ResolutionCompatibility reads Fabric metadata for active top-level jars. With BetterResolution 1.1.0 and resolutionscaler 1.2.3+mc26.3 together on 26.3, Cubiq adds resolutionscaler to Fabric's disabled IDs for this JVM. It preserves existing disabled IDs and leaves files intact. To test both mods together again, use the profile JVM argument `-Dcubiq.allowStackedScalers=true`. This is a targeted workaround pending device confirmation.
- **Fabulously Optimized, latest_game.log** — At 22:49:00 the process jumped to address zero from libpojavexec.so in pojavGetCurrentContext. SDL had initialized the game window. The native bridge now reports no GLFW context when its callback is absent. Companion calls also check their function pointers. The earlier Realms and CrashAssistant messages were separate from the fatal native frame.

On the tester's device, start the original 26.3 profile, verify the skip message in the log, enter a copy of the affected world, and check first-person items and terrain. Then start the original Fabulously Optimized profile, wait for resource loading and enter a world. Keep MobileGlues selected for both comparisons. Collect fresh logs separately if either fails.

## Open investigations

- For Forge 1.20.4, compare a clean Forge profile and vanilla with the same runtime and renderer. Keep the black screen separate from the other crash report.
- Email rate limiting requires backend evidence. The cape thread lacks visible reproduction details.
- No dedicated anti-aliasing option or local music import flow was identified in the settings reviewed. Music station selection alone does not establish file import.

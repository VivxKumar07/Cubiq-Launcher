package com.movtery.zalithlauncher.ui.control.input;

import static android.content.Context.INPUT_METHOD_SERVICE;

import android.content.Context;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.movtery.zalithlauncher.game.sdl.SdlBridge;

import org.libsdl.app.SDLActivity;

/**
 * [From PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher/blob/v3_openjdk/app_pojavlauncher/src/main/java/net/kdt/pojavlaunch/customcontrols/keyboard/TouchCharInput.java)
 * This class is intended for sending characters used in chat via the virtual keyboard
 */
public class TouchCharInput extends androidx.appcompat.widget.AppCompatEditText {
    public static final String TEXT_FILLER = "                              ";
    public TouchCharInput(@NonNull Context context) {
        this(context, null);
    }
    public TouchCharInput(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, androidx.appcompat.R.attr.editTextStyle);
    }
    public TouchCharInput(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setup();
    }


    private static TouchCharInput sActiveInput;
    private boolean mIsDoingInternalChanges = false;
    private String mReplacedBefore = "";
    private InputListener mListener;

    public void enableKeyboard() {
        // 仅当游戏运行在 SDL 渲染路径（MC 26.3+）时由 SDL 输入框接管；
        // 仅手柄子系统初始化 SDL 时（如 MC 26.2 挂 Controlify）游戏输入仍走 GLFW 桥，
        // 委托给 SDL 通道只会被拒绝，须回落到启动器侧输入
        if (SdlBridge.getSdlEnabled() && SdlBridge.isSdlRenderActive()) {
            SDLActivity.enableSDLEditKeyboard();
            return;
        }
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(INPUT_METHOD_SERVICE);
        enable();
        sActiveInput = this;
        // Bug 12 & 14b: Release virtual modifier keys when typing so toggle-sprint doesn't trigger Ctrl+A/Ctrl+W in chat!
        try {
            org.lwjgl.glfw.CallbackBridge.sendKeyPress(net.kdt.pojavlaunch.LwjglGlfwKeycode.GLFW_KEY_LEFT_CONTROL, 0, false);
            org.lwjgl.glfw.CallbackBridge.sendKeyPress(net.kdt.pojavlaunch.LwjglGlfwKeycode.GLFW_KEY_RIGHT_CONTROL, 0, false);
            org.lwjgl.glfw.CallbackBridge.sendKeyPress(net.kdt.pojavlaunch.LwjglGlfwKeycode.GLFW_KEY_LEFT_ALT, 0, false);
            org.lwjgl.glfw.CallbackBridge.sendKeyPress(net.kdt.pojavlaunch.LwjglGlfwKeycode.GLFW_KEY_RIGHT_ALT, 0, false);
        } catch (Throwable ignored) {}
        SdlBridge.requestComposeFocus();
        clear();
        if (imm != null && !imm.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)) {
            post(() -> {
                if (sActiveInput == this && hasFocus()) {
                    imm.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT);
                }
            });
        }
    }

    public static void disableActiveInput() {
        if (sActiveInput != null) {
            sActiveInput.disableKeyboard();
        }
    }

    /**
     * 当前是否存在活跃的输入栏编辑器
     */
    public static boolean isActive() {
        return sActiveInput != null;
    }

    public void disableKeyboard() {
        // 与 enableKeyboard 同条件分流：非 SDL 渲染路径时输入走的是启动器侧编辑器，
        // 此时把关闭动作委托给 SDL 通道只会落空
        if (SdlBridge.getSdlEnabled() && SdlBridge.isSdlRenderActive()) {
            SDLActivity.disableSDLEditKeyboard();
            if (sActiveInput == this) {
                sActiveInput = null;
            }
            return;
        }
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(getWindowToken(), 0);
        clearFocus();
        setFocusable(false);
        setFocusableInTouchMode(false);
        setVisibility(GONE);
        setEnabled(false);
        if (sActiveInput == this) {
            sActiveInput = null;
        }
        SdlBridge.requestComposeFocus();
    }

    /**
     * Clear the EditText from any leftover inputs
     * It does not affect the in-game input
     */
    public void clear() {
        mIsDoingInternalChanges = true;
        setText(TEXT_FILLER);
        setSelection(TEXT_FILLER.length());
        mIsDoingInternalChanges = false;
    }

    /** Regain ability to exist, take focus and have some text being input */
    private void enable(){
        setEnabled(true);
        setFocusableInTouchMode(true);
        setFocusable(true);
        setVisibility(VISIBLE);
        requestFocus();
    }

    public void setListener(InputListener listener){
        mListener = listener;
    }

    @Override
    public boolean onKeyPreIme(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP) {
            disableKeyboard();
        }
        return super.onKeyPreIme(keyCode, event);
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (!hasWindowFocus) {
            disableKeyboard();
        }
    }

    /** This function deals with anything that has to be executed when the constructor is called */
    private void setup() {
        installBeforeWatcher();
        setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                | android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        setOnEditorActionListener((textView, i, keyEvent) -> {
            if (keyEvent != null && keyEvent.getAction() != KeyEvent.ACTION_DOWN) {
                return true;
            }
            InputMethodManager imm = (InputMethodManager) getContext().getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(getWindowToken(), 0);
            }
            if (mListener != null) {
                mListener.onEnter();
            }
            clear();
            return true;
        });
        clear();
        disableKeyboard();
    }

    /**
     * We take the new chars, and send them to the game.
     * If less chars are present, remove some.
     * The text is always cleaned up.
     */
    @Override
    protected void onTextChanged(CharSequence text, int start, int lengthBefore, int lengthAfter) {
        super.onTextChanged(text, start, lengthBefore, lengthAfter);
        if (mIsDoingInternalChanges)
            return;
        if (mListener != null) {
            int safeEnd = Math.min(text.length(), start + lengthAfter);
            int safeStart = Math.min(start, safeEnd);
            CharSequence afterSlice = text.subSequence(safeStart, safeEnd);
            TextDiff diff = TextDiff.compute(mReplacedBefore, afterSlice);
            for (int i = 0; i < diff.backspaces; ++i) {
                mListener.onBackspace();
            }
            for (int i = 0; i < diff.textToSend.length(); ++i) {
                mListener.onSend(diff.textToSend.charAt(i));
            }
        }
        mReplacedBefore = "";

        // Reset the keyboard state
        if (text.length() < 1)
            clear();
    }

    private void installBeforeWatcher() {
        addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                if (mIsDoingInternalChanges || s == null) {
                    mReplacedBefore = "";
                    return;
                }
                int safeStart = Math.max(0, Math.min(start, s.length()));
                int safeEnd = Math.max(safeStart, Math.min(safeStart + count, s.length()));
                mReplacedBefore = s.subSequence(safeStart, safeEnd).toString();
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(android.text.Editable s) {}
        });
    }
}

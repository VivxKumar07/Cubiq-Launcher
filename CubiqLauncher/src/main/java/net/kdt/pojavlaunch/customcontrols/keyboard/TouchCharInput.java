package net.kdt.pojavlaunch.customcontrols.keyboard;

import static android.content.Context.INPUT_METHOD_SERVICE;

import android.content.Context;
import android.text.Editable;
import android.text.Selection;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.movtery.zalithlauncher.game.sdl.SdlBridge;

import net.kdt.pojavlaunch.LwjglGlfwKeycode;

import org.libsdl.app.SDLActivity;
import org.lwjgl.glfw.CallbackBridge;

/**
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

    private boolean mIsDoingInternalChanges = false;
    private String mReplacedBefore = "";
    private CharacterSenderStrategy mCharacterSender;

    /**
     * When we change from app to app, the keyboard gets disabled.
     * So, we disable the object
     */
    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (!hasWindowFocus) {
            disable();
        }
    }

    /**
     * Intercepts the back key to disable focus
     * Does not affect the rest of the activity.
     */
    @Override
    public boolean onKeyPreIme(final int keyCode, final KeyEvent event) {
        if (event.getKeyCode() == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP) {
            disable();
        }
        return super.onKeyPreIme(keyCode, event);
    }

    /**
     * Toggle on and off the soft keyboard, depending of the state
     */
    public void switchKeyboardState() {
        if (SdlBridge.getSdlEnabled() && SdlBridge.isSdlRenderActive()) {
            // Do not focus this EditText when SDL owns text input; a focused hidden
            // EditText makes Android re-open the IME on resume or window focus changes.
            if (SDLActivity.isSDLTextInputActive() || hasFocus()) {
                SDLActivity.disableSDLEditKeyboard();
                disable();
            } else {
                disable();
                SDLActivity.enableSDLEditKeyboard();
            }
            return;
        }
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(INPUT_METHOD_SERVICE);
        if (hasFocus()) {
            if (imm != null) {
                imm.hideSoftInputFromWindow(getWindowToken(), 0);
            }
            clear();
            disable();
        } else {
            enable();
            try {
                CallbackBridge.sendKeyPress(LwjglGlfwKeycode.GLFW_KEY_LEFT_CONTROL, 0, false);
                CallbackBridge.sendKeyPress(LwjglGlfwKeycode.GLFW_KEY_RIGHT_CONTROL, 0, false);
                CallbackBridge.sendKeyPress(LwjglGlfwKeycode.GLFW_KEY_LEFT_ALT, 0, false);
                CallbackBridge.sendKeyPress(LwjglGlfwKeycode.GLFW_KEY_RIGHT_ALT, 0, false);
            } catch (Throwable ignored) {}
            clear();
            if (imm != null && !imm.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)) {
                post(() -> {
                    if (hasFocus() && getVisibility() == VISIBLE) {
                        imm.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT);
                    }
                });
            }
        }
    }

    /**
     * Clear the EditText from any leftover inputs
     * It does not affect the in-game input
     */
    public void clear() {
        mIsDoingInternalChanges = true;
        Editable editable = getEditableText();
        editable.clear();
        editable.append(TEXT_FILLER);
        Selection.setSelection(editable, TEXT_FILLER.length());
        mIsDoingInternalChanges = false;
    }

    /** Regain ability to exist, take focus and have some text being input */
    public void enable() {
        setEnabled(true);
        setFocusableInTouchMode(true);
        setFocusable(true);
        setVisibility(VISIBLE);
        requestFocus();
    }

    /** Lose ability to exist, take focus and have some text being input */
    public void disable() {
        clear();
        setVisibility(GONE);
        clearFocus();
        setFocusable(false);
        setFocusableInTouchMode(false);
        setEnabled(false);
    }

    /** Send the enter key. */
    private void sendEnter() {
        if (mCharacterSender != null) {
            mCharacterSender.sendEnter();
        }
        clear();
    }

    /** Just sets the char sender that should be used. */
    public void setCharacterSender(CharacterSenderStrategy characterSender) {
        mCharacterSender = characterSender;
    }

    /** This function deals with anything that has to be executed when the constructor is called */
    private void setup() {
        setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                | android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        addTextChangedListener(new InputTextWatcher());
        setOnEditorActionListener((textView, i, keyEvent) -> {
            if (keyEvent != null && keyEvent.getAction() != KeyEvent.ACTION_DOWN) {
                return true;
            }
            sendEnter();
            clear();
            disable();
            return true;
        });
        clear();
        disable();
    }

    private class InputTextWatcher implements android.text.TextWatcher {
        @Override
        public void beforeTextChanged(CharSequence charSequence, int start, int count, int after) {
            if (mIsDoingInternalChanges || charSequence == null) {
                mReplacedBefore = "";
                return;
            }
            int safeStart = Math.max(0, Math.min(start, charSequence.length()));
            int safeEnd = Math.max(safeStart, Math.min(safeStart + count, charSequence.length()));
            mReplacedBefore = charSequence.subSequence(safeStart, safeEnd).toString();
        }

        @Override
        public void onTextChanged(CharSequence text, int start, int lengthBefore, int lengthAfter) {
            if (mIsDoingInternalChanges) return;
            if (mCharacterSender != null) {
                int safeEnd = Math.min(text.length(), start + lengthAfter);
                int safeStart = Math.min(start, safeEnd);
                CharSequence afterSlice = text.subSequence(safeStart, safeEnd);
                com.movtery.zalithlauncher.ui.control.input.TextDiff diff =
                        com.movtery.zalithlauncher.ui.control.input.TextDiff.compute(mReplacedBefore, afterSlice);
                for (int i = 0; i < diff.backspaces; ++i) {
                    mCharacterSender.sendBackspace();
                }
                for (int i = 0; i < diff.textToSend.length(); ++i) {
                    mCharacterSender.sendChar(diff.textToSend.charAt(i));
                }
            }
            mReplacedBefore = "";
        }

        @Override
        public void afterTextChanged(Editable editable) {
            if (mIsDoingInternalChanges) return;
            if (editable.length() < 1) clear();
        }
    }
}


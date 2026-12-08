package net.kdt.pojavlaunch.customcontrols.buttons;

import static net.kdt.pojavlaunch.LwjglGlfwKeycode.GLFW_KEY_UNKNOWN;
import static org.lwjgl.glfw.CallbackBridge.sendKeyPress;
import static org.lwjgl.glfw.CallbackBridge.sendMouseButton;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;

import com.movtery.zalithlauncher.R;
import com.movtery.zalithlauncher.setting.AllSettings;

import net.kdt.pojavlaunch.LwjglGlfwKeycode;
import net.kdt.pojavlaunch.customcontrols.ControlData;
import net.kdt.pojavlaunch.customcontrols.ControlLayout;
import net.kdt.pojavlaunch.customcontrols.handleview.EditControlPopup;

import org.lwjgl.glfw.CallbackBridge;

@SuppressLint({"ViewConstructor", "AppCompatCustomView"})
public class ControlButton extends TextView implements ControlInterface {
    private final Paint mRectPaint = new Paint();
    protected ControlData mProperties;
    private final ControlLayout mControlLayout;

    /* Cache value from the ControlData radius for drawing purposes */
    private float mComputedRadius;

    protected boolean mIsToggled = false;
    protected boolean mIsPointerOutOfBounds = false;

    public ControlButton(ControlLayout layout, ControlData properties) {
        super(layout.getContext());
        mControlLayout = layout;
        setGravity(Gravity.CENTER);
        setAllCaps(AllSettings.getButtonAllCaps().getValue());
        setTextColor(Color.WHITE);
        setPadding(4, 4, 4, 4);
        setTextSize(14); // Nullify the default size setting
        setOutlineProvider(null); // Disable shadow casting, removing one drawing pass

        //setOnLongClickListener(this);

        //When a button is created, the width/height has yet to be processed to fit the scaling.
        setProperties(preProcessProperties(properties, layout));

        injectBehaviors();
    }

    @Override
    public View getControlView() {return this;}

    public ControlData getProperties() {
        return mProperties;
    }

    public void setProperties(ControlData properties, boolean changePos) {
        mProperties = properties;
        ControlInterface.super.setProperties(properties, changePos);
        mComputedRadius = ControlInterface.super.computeCornerRadius(mProperties.cornerRadius);

        if (mProperties.isToggle) {
            //For the toggle layer
            final TypedValue value = new TypedValue();
            getContext().getTheme().resolveAttribute(androidx.appcompat.R.attr.colorAccent, value, true);
            mRectPaint.setColor(value.data);
            mRectPaint.setAlpha(128);
        } else {
            mRectPaint.setColor(Color.WHITE);
            mRectPaint.setAlpha(60);
        }

        setText(properties.name);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (mIsToggled || (!mProperties.isToggle && isActivated()))
            canvas.drawRoundRect(0, 0, getWidth(), getHeight(), mComputedRadius, mComputedRadius, mRectPaint);
    }


    public void loadEditValues(EditControlPopup editControlPopup){
        editControlPopup.loadValues(getProperties());
    }

    /** Add another instance of the ControlButton to the parent layout */
    public void cloneButton(){
        ControlData cloneData = new ControlData(getProperties());
        cloneData.dynamicX = "0.5 * ${screen_width}";
        cloneData.dynamicY = "0.5 * ${screen_height}";
        ((ControlLayout) getParent()).addControlButton(cloneData);
    }

    /** Remove any trace of this button from the layout */
    public void removeButton() {
        getControlLayoutParent().getLayout().mControlDataList.remove(getProperties());
        getControlLayoutParent().removeView(this);
    }


    private final java.util.Set<Integer> mActivePointers = new java.util.HashSet<>();

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        int actionIndex = event.getActionIndex();

        switch (action){
            case MotionEvent.ACTION_MOVE:
                //Send the event to be taken as a mouse action
                if(getProperties().passThruEnabled && CallbackBridge.isGrabbing()){
                    View gameSurface = getControlLayoutParent().getGameSurface();
                    if(gameSurface != null) gameSurface.dispatchTouchEvent(event);
                }

                //If out of bounds of this button (local coordinates are 0..width, 0..height)
                boolean isOutOfBounds = event.getX() < 0 || event.getX() > getWidth() ||
                        event.getY() < 0 || event.getY() > getHeight();

                if(isOutOfBounds){
                    if(getProperties().isSwipeable && !mIsPointerOutOfBounds){
                        //Remove keys
                        if(!triggerToggle()) {
                            sendKeyPresses(false);
                        }
                    }
                    mIsPointerOutOfBounds = true;
                    MotionEvent parentEvent = MotionEvent.obtain(event);
                    parentEvent.offsetLocation(getX(), getY());
                    getControlLayoutParent().onTouch(this, parentEvent);
                    parentEvent.recycle();
                    break;
                }

                //Else if we now are in bounds
                if(mIsPointerOutOfBounds) {
                    MotionEvent parentEvent = MotionEvent.obtain(event);
                    parentEvent.offsetLocation(getX(), getY());
                    getControlLayoutParent().onTouch(this, parentEvent);
                    parentEvent.recycle();
                    //RE-press the button
                    if(getProperties().isSwipeable && !getProperties().isToggle){
                        sendKeyPresses(true);
                    }
                }
                mIsPointerOutOfBounds = false;
                break;

            case MotionEvent.ACTION_DOWN: // 0
                mActivePointers.add(event.getPointerId(0));
                if(!getProperties().isToggle){
                    sendKeyPresses(true);
                }
                break;
            case MotionEvent.ACTION_POINTER_DOWN: // 5
                mActivePointers.add(event.getPointerId(actionIndex));
                if(!getProperties().isToggle && mActivePointers.size() == 1){
                    sendKeyPresses(true);
                }
                break;

            case MotionEvent.ACTION_POINTER_UP: // 6
                // Only release this button when all pointers that pressed it have lifted!
                mActivePointers.remove(event.getPointerId(actionIndex));
                if (mActivePointers.isEmpty()) {
                    if(getProperties().passThruEnabled){
                        View gameSurface = getControlLayoutParent().getGameSurface();
                        if(gameSurface != null) gameSurface.dispatchTouchEvent(event);
                    }
                    if(mIsPointerOutOfBounds) {
                        MotionEvent parentEvent = MotionEvent.obtain(event);
                        parentEvent.offsetLocation(getX(), getY());
                        getControlLayoutParent().onTouch(this, parentEvent);
                        parentEvent.recycle();
                    }
                    mIsPointerOutOfBounds = false;

                    if(!triggerToggle()) {
                        sendKeyPresses(false);
                    }
                }
                break;

            case MotionEvent.ACTION_UP: // 1
            case MotionEvent.ACTION_CANCEL: // 3
                mActivePointers.clear();
                if(getProperties().passThruEnabled){
                    View gameSurface = getControlLayoutParent().getGameSurface();
                    if(gameSurface != null) gameSurface.dispatchTouchEvent(event);
                }
                if(mIsPointerOutOfBounds) {
                    MotionEvent parentEvent = MotionEvent.obtain(event);
                    parentEvent.offsetLocation(getX(), getY());
                    getControlLayoutParent().onTouch(this, parentEvent);
                    parentEvent.recycle();
                }
                mIsPointerOutOfBounds = false;

                if(!triggerToggle()) {
                    sendKeyPresses(false);
                }
                break;

            default:
                return false;
        }

        return super.onTouchEvent(event);
    }



    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    public boolean triggerToggle(){
        //returns true a the toggle system is triggered
        if(mProperties.isToggle){
            mIsToggled = !mIsToggled;
            invalidate();
            sendKeyPresses(mIsToggled);
            return true;
        }
        return false;
    }

    public void sendKeyPresses(boolean isDown){
        setActivated(isDown);
        for(int keycode : mProperties.keycodes){
            if(keycode >= GLFW_KEY_UNKNOWN){
                sendKeyPress(keycode, CallbackBridge.getCurrentMods(), isDown);
                CallbackBridge.setModifiers(keycode, isDown);
            }else{
                sendSpecialKey(keycode, isDown);
            }
        }
    }

    private void sendSpecialKey(int keycode, boolean isDown){
        switch (keycode) {
            case ControlData.SPECIALBTN_KEYBOARD:
                if(isDown) {
                    if (!com.movtery.zalithlauncher.ui.control.zl1.ZL1InGameController.toggleKeyboard()) {
                        android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getContext().getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
                        if (imm != null) imm.toggleSoftInput(android.view.inputmethod.InputMethodManager.SHOW_FORCED, 0);
                    }
                }
                break;

            case ControlData.SPECIALBTN_TOGGLECTRL:
                if(isDown) getControlLayoutParent().toggleControlVisible();
                break;

            case ControlData.SPECIALBTN_VIRTUALMOUSE:
                if(isDown) {
                    if (!com.movtery.zalithlauncher.ui.control.zl1.ZL1InGameController.toggleMouse(getContext())) {
                        int currentMode = com.movtery.zalithlauncher.bridge.ZLBridgeStates.INSTANCE.getCursorMode().getValue();
                        int nextMode = (currentMode == com.movtery.zalithlauncher.bridge.ZLBridgeStatesKt.CURSOR_ENABLED)
                                ? com.movtery.zalithlauncher.bridge.ZLBridgeStatesKt.CURSOR_DISABLED
                                : com.movtery.zalithlauncher.bridge.ZLBridgeStatesKt.CURSOR_ENABLED;
                        com.movtery.zalithlauncher.bridge.ZLBridgeStates.changeCursorMode(nextMode);
                        net.kdt.pojavlaunch.Tools.customMouse = (nextMode == com.movtery.zalithlauncher.bridge.ZLBridgeStatesKt.CURSOR_ENABLED);
                    }
                }
                break;

            case ControlData.SPECIALBTN_MOUSEPRI:
                sendMouseButton(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT, isDown);
                break;

            case ControlData.SPECIALBTN_MOUSEMID:
                sendMouseButton(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_MIDDLE, isDown);
                break;

            case ControlData.SPECIALBTN_MOUSESEC:
                sendMouseButton(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_RIGHT, isDown);
                break;

            case ControlData.SPECIALBTN_SCROLLDOWN:
                if (!isDown) CallbackBridge.sendScroll(0, 1d);
                break;

            case ControlData.SPECIALBTN_SCROLLUP:
                if (!isDown) CallbackBridge.sendScroll(0, -1d);
                break;
            case ControlData.SPECIALBTN_MENU:
                mControlLayout.notifyAppMenu();
                break;
        }
    }

    @Override
    public boolean hasOverlappingRendering() {
        return false;
    }
}

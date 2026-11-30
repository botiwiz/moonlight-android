package com.limelight.preferences;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.os.Build;
import android.preference.Preference;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.limelight.binding.input.TabletButtonMap;

// Settings entry that lets the user press a pen/tablet button and choose
// which mouse button it should act as.
public class TabletButtonMappingPreference extends Preference {
    public TabletButtonMappingPreference(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    public TabletButtonMappingPreference(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public TabletButtonMappingPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public TabletButtonMappingPreference(Context context) {
        super(context);
    }

    private TabletButtonMap loadMap() {
        return TabletButtonMap.fromString(getPersistedString(""));
    }

    private void saveMap(TabletButtonMap map) {
        persistString(map.serialize());
        notifyChanged();
    }

    @Override
    public CharSequence getSummary() {
        return loadMap().describeAll();
    }

    @Override
    protected void onClick() {
        new CaptureDialog(getContext()).show();
    }

    private class CaptureDialog extends Dialog {
        private int lastButtonState;
        private int lastToolType = -1;
        private TextView rawView;
        private final java.util.ArrayDeque<String> rawLines = new java.util.ArrayDeque<>();
        private String lastRawLine;

        // Keeps a short history of distinct input events so brief events can be read
        private void logRaw(String line) {
            if (line.equals(lastRawLine)) {
                return;
            }
            lastRawLine = line;
            rawLines.addLast(line);
            while (rawLines.size() > 15) {
                rawLines.removeFirst();
            }
            rawView.setText("Input log (newest last):\n" + android.text.TextUtils.join("\n", rawLines));
        }
        private boolean choosing;
        private TextView statusView;
        private TextView mappingsView;

        CaptureDialog(Context context) {
            super(context, android.R.style.Theme_DeviceDefault_NoActionBar_Fullscreen);

            int pad = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 24,
                    context.getResources().getDisplayMetrics());

            LinearLayout root = new LinearLayout(context);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(pad, pad, pad, pad);

            TextView title = new TextView(context);
            title.setText("Stylus button mapping");
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            root.addView(title);

            TextView instructions = new TextView(context);
            instructions.setText("Hover the pen over this screen (don't touch the tablet) and press the pen " +
                    "button you want to change. Then choose which mouse button it should act as.\n\n" +
                    "In Pen output mode, buttons left on Default stay pen buttons (Windows treats the " +
                    "barrel button as right click). In Absolute mouse mode, defaults are right/middle click.\n\n" +
                    "If a button does nothing here (the input log doesn't change when you press it), " +
                    "Android isn't reporting it to apps.");
            instructions.setPadding(0, pad / 2, 0, pad / 2);
            root.addView(instructions);

            statusView = new TextView(context);
            statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            statusView.setText("Waiting for a pen button press…");
            statusView.setPadding(0, pad / 2, 0, pad / 2);
            root.addView(statusView);

            rawView = new TextView(context);
            rawView.setText("Input log: press a pen button");
            rawView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            rawView.setAlpha(0.7f);
            root.addView(rawView);

            TextView mappingsTitle = new TextView(context);
            mappingsTitle.setText("Current mappings:");
            mappingsTitle.setPadding(0, pad / 2, 0, 0);
            root.addView(mappingsTitle);

            mappingsView = new TextView(context);
            mappingsView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            root.addView(mappingsView);

            LinearLayout buttons = new LinearLayout(context);
            buttons.setOrientation(LinearLayout.HORIZONTAL);
            buttons.setGravity(Gravity.END);
            buttons.setPadding(0, pad, 0, 0);

            Button reset = new Button(context);
            reset.setText("Reset all");
            reset.setOnClickListener(v -> {
                TabletButtonMap map = loadMap();
                map.clear();
                saveMap(map);
                refresh();
                statusView.setText("All buttons reset to defaults");
            });
            buttons.addView(reset);

            Button done = new Button(context);
            done.setText("Done");
            done.setOnClickListener(v -> dismiss());
            buttons.addView(done);

            root.addView(buttons);

            ScrollView scroll = new ScrollView(context);
            scroll.addView(root);
            setContentView(scroll, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            refresh();
        }

        private void refresh() {
            mappingsView.setText(loadMap().describeAll());
        }

        private void chooseTarget(final String buttonId) {
            if (choosing) {
                return;
            }
            choosing = true;
            final String name = TabletButtonMap.describeButton(buttonId);
            statusView.setText("Detected: " + name);
            AlertDialog dialog = new AlertDialog.Builder(getContext())
                    .setTitle(name + " acts as")
                    .setSingleChoiceItems(TabletButtonMap.TARGET_NAMES,
                            TabletButtonMap.targetIndex(loadMap().get(buttonId)),
                            (d, which) -> {
                                TabletButtonMap map = loadMap();
                                map.put(buttonId, TabletButtonMap.TARGET_VALUES[which]);
                                saveMap(map);
                                refresh();
                                statusView.setText(name + " → " + TabletButtonMap.TARGET_NAMES[which] +
                                        "\nPress another pen button to map it, or tap Done.");
                                d.dismiss();
                            })
                    .setNegativeButton(android.R.string.cancel, null)
                    .create();
            dialog.setOnDismissListener(d -> choosing = false);
            dialog.show();
        }

        // Returns true if the event was a button change we consumed
        private boolean handleMotion(MotionEvent event) {
            int buttonState = event.getButtonState();
            int pressed = buttonState & ~lastButtonState;
            lastButtonState = buttonState;

            int toolType = event.getPointerCount() > 0 ? event.getToolType(0) : MotionEvent.TOOL_TYPE_UNKNOWN;
            InputDevice dev = event.getDevice();
            logRaw((dev != null ? dev.getName() : "?") + " | " +
                    MotionEvent.actionToString(event.getActionMasked()).replace("ACTION_", "") +
                    " | tool=" + toolTypeName(toolType) + " | btn=0x" + Integer.toHexString(buttonState) +
                    " | src=0x" + Integer.toHexString(event.getSource()));

            boolean becameEraser = toolType == MotionEvent.TOOL_TYPE_ERASER && lastToolType != MotionEvent.TOOL_TYPE_ERASER;
            lastToolType = toolType;
            if (becameEraser) {
                chooseTarget(TabletButtonMap.ERASER_ID);
                return true;
            }

            for (int bit : TabletButtonMap.MAPPABLE_BUTTON_BITS) {
                if ((pressed & bit) != 0) {
                    chooseTarget(TabletButtonMap.buttonId(bit));
                    return true;
                }
            }

            int action = event.getActionMasked();
            return action == MotionEvent.ACTION_BUTTON_PRESS || action == MotionEvent.ACTION_BUTTON_RELEASE;
        }

        @Override
        public boolean dispatchGenericMotionEvent(MotionEvent event) {
            return handleMotion(event) || super.dispatchGenericMotionEvent(event);
        }

        @Override
        public boolean dispatchTrackballEvent(MotionEvent event) {
            return handleMotion(event) || super.dispatchTrackballEvent(event);
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            if (handleMotion(event)) {
                return true;
            }
            return super.dispatchTouchEvent(event);
        }

        private String toolTypeName(int toolType) {
            switch (toolType) {
                case MotionEvent.TOOL_TYPE_FINGER: return "finger";
                case MotionEvent.TOOL_TYPE_STYLUS: return "pen";
                case MotionEvent.TOOL_TYPE_MOUSE: return "mouse";
                case MotionEvent.TOOL_TYPE_ERASER: return "eraser";
                default: return "unknown";
            }
        }

        @Override
        public boolean dispatchKeyEvent(KeyEvent event) {
            InputDevice dev = event.getDevice();
            logRaw((dev != null ? dev.getName() : "?") + " | KEY " +
                    KeyEvent.keyCodeToString(event.getKeyCode()).replace("KEYCODE_", "") +
                    " scan=" + event.getScanCode() +
                    (event.getAction() == KeyEvent.ACTION_DOWN ? " down" : " up") +
                    " | src=0x" + Integer.toHexString(event.getSource()));
            boolean fromExternalDevice = dev != null && !dev.isVirtual() &&
                    (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || dev.isExternal());
            int keyCode = event.getKeyCode();
            if (fromExternalDevice && keyCode != KeyEvent.KEYCODE_BACK &&
                    keyCode != KeyEvent.KEYCODE_VOLUME_UP && keyCode != KeyEvent.KEYCODE_VOLUME_DOWN &&
                    keyCode != KeyEvent.KEYCODE_POWER) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    chooseTarget(TabletButtonMap.keyId(keyCode));
                }
                return true;
            }
            return super.dispatchKeyEvent(event);
        }
    }
}

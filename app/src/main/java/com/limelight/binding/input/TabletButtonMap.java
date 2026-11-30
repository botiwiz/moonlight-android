package com.limelight.binding.input;

import android.view.KeyEvent;
import android.view.MotionEvent;

import com.limelight.nvstream.input.MouseButtonPacket;

import java.util.LinkedHashMap;
import java.util.Map;

// User-defined mapping of graphics tablet / stylus buttons to mouse buttons.
// Buttons are identified as "b<MotionEvent button bit>" or "k<KeyEvent keycode>".
// Serialized as "b32=right,k122=middle".
public class TabletButtonMap {
    public static final String TARGET_PEN = "pen"; // default: pass through as pen button
    public static final String[] TARGET_VALUES = {TARGET_PEN, "left", "right", "middle", "x1", "x2", "none"};
    public static final String[] TARGET_NAMES = {
            "Default (pen button)", "Left click", "Right click", "Middle click",
            "Back (mouse 4)", "Forward (mouse 5)", "Disabled"
    };

    // Motion event button bits that can be remapped (primary is pen contact, so it's excluded)
    public static final int[] MAPPABLE_BUTTON_BITS = {
            MotionEvent.BUTTON_STYLUS_PRIMARY, MotionEvent.BUTTON_STYLUS_SECONDARY,
            MotionEvent.BUTTON_SECONDARY, MotionEvent.BUTTON_TERTIARY,
            MotionEvent.BUTTON_BACK, MotionEvent.BUTTON_FORWARD
    };

    // Some pens report a barrel button as switching to the eraser tool while it's held
    public static final String ERASER_ID = "t" + MotionEvent.TOOL_TYPE_ERASER;

    private final LinkedHashMap<String, String> map = new LinkedHashMap<>();

    public static TabletButtonMap fromString(String s) {
        TabletButtonMap m = new TabletButtonMap();
        if (s == null) {
            return m;
        }
        for (String entry : s.split(",")) {
            String[] kv = entry.split("=");
            if (kv.length == 2 && !kv[0].isEmpty()) {
                m.map.put(kv[0], kv[1]);
            }
        }
        return m;
    }

    public String serialize() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : map.entrySet()) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }

    public static String buttonId(int buttonBit) {
        return "b" + buttonBit;
    }

    public static String keyId(int keyCode) {
        return "k" + keyCode;
    }

    // Returns the target for this button, or null if it uses the default behavior
    public String get(String id) {
        return map.get(id);
    }

    public void put(String id, String target) {
        if (target == null || TARGET_PEN.equals(target)) {
            map.remove(id);
        }
        else {
            map.put(id, target);
        }
    }

    public void clear() {
        map.clear();
    }

    public boolean isEmpty() {
        return map.isEmpty();
    }

    public Map<String, String> entries() {
        return map;
    }

    // Bitmask of MouseButtonPacket buttons (1 << BUTTON_x), 0 for pen/none
    public static int targetToMouseMask(String target) {
        if (target == null) {
            return 0;
        }
        switch (target) {
            case "left": return 1 << MouseButtonPacket.BUTTON_LEFT;
            case "right": return 1 << MouseButtonPacket.BUTTON_RIGHT;
            case "middle": return 1 << MouseButtonPacket.BUTTON_MIDDLE;
            case "x1": return 1 << MouseButtonPacket.BUTTON_X1;
            case "x2": return 1 << MouseButtonPacket.BUTTON_X2;
            default: return 0;
        }
    }

    public static String targetName(String target) {
        for (int i = 0; i < TARGET_VALUES.length; i++) {
            if (TARGET_VALUES[i].equals(target)) {
                return TARGET_NAMES[i];
            }
        }
        return TARGET_NAMES[0];
    }

    public static int targetIndex(String target) {
        if (target == null) {
            return 0;
        }
        for (int i = 0; i < TARGET_VALUES.length; i++) {
            if (TARGET_VALUES[i].equals(target)) {
                return i;
            }
        }
        return 0;
    }

    public static String describeButton(String id) {
        if (id.equals(ERASER_ID)) {
            return "Eraser mode (button that switches the pen to eraser)";
        }
        if (id.startsWith("k")) {
            try {
                return "Key " + KeyEvent.keyCodeToString(Integer.parseInt(id.substring(1)))
                        .replace("KEYCODE_", "");
            } catch (NumberFormatException e) {
                return id;
            }
        }
        try {
            switch (Integer.parseInt(id.substring(1))) {
                case MotionEvent.BUTTON_STYLUS_PRIMARY: return "Pen button 1";
                case MotionEvent.BUTTON_STYLUS_SECONDARY: return "Pen button 2";
                case MotionEvent.BUTTON_SECONDARY: return "Pen button (reported as right button)";
                case MotionEvent.BUTTON_TERTIARY: return "Pen button (reported as middle button)";
                case MotionEvent.BUTTON_BACK: return "Back button";
                case MotionEvent.BUTTON_FORWARD: return "Forward button";
                default: return id;
            }
        } catch (NumberFormatException e) {
            return id;
        }
    }

    public String describeAll() {
        if (map.isEmpty()) {
            return "No custom mappings (all buttons use defaults)";
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : map.entrySet()) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(describeButton(e.getKey())).append(" → ").append(targetName(e.getValue()));
        }
        return sb.toString();
    }
}

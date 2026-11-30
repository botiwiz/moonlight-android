package com.limelight.binding.input;

import android.view.InputDevice;
import android.view.MotionEvent;

import java.util.Locale;

// Detection of external graphics/drawing tablets (USB or Bluetooth pen tablets)
public class TabletHelper {
    // Set by Game from preferences. When true, pointer capture is suppressed
    // while a graphics tablet is connected so the pen keeps absolute positioning.
    public static volatile boolean tabletModeEnabled = true;

    private static final String[] TABLET_NAME_HINTS = {
            "xp-pen", "xppen", "xp pen", "huion", "wacom", "gaomon", "ugee", "veikk",
            "parblo", "artisul", "turcom", "monoprice", "deco", "star g", "tablet", "stylus", " pen"
    };

    private static boolean nameLooksLikeTablet(InputDevice dev) {
        String name = dev.getName();
        if (name == null) {
            return false;
        }
        name = " " + name.toLowerCase(Locale.ROOT);
        for (String hint : TABLET_NAME_HINTS) {
            if (name.contains(hint)) {
                return true;
            }
        }
        return false;
    }

    // True for an external pen tablet (not the phone's own touchscreen)
    public static boolean isGraphicsTablet(InputDevice dev) {
        if (dev == null || dev.isVirtual()) {
            return false;
        }

        // The phone's own touchscreen may support a stylus too; that's not an external tablet
        if (dev.supportsSource(InputDevice.SOURCE_TOUCHSCREEN) && !dev.supportsSource(InputDevice.SOURCE_STYLUS)) {
            return false;
        }

        if (dev.supportsSource(InputDevice.SOURCE_STYLUS) && !dev.supportsSource(InputDevice.SOURCE_TOUCHSCREEN)) {
            return true;
        }

        // Some tablets show up as a plain absolute mouse or touchpad. Recognize them by name,
        // but only if they're pointer devices that report absolute coordinates.
        if ((dev.getSources() & (InputDevice.SOURCE_CLASS_POINTER | InputDevice.SOURCE_CLASS_POSITION)) != 0 &&
                dev.getMotionRange(MotionEvent.AXIS_X) != null && nameLooksLikeTablet(dev)) {
            return true;
        }

        return dev.supportsSource(InputDevice.SOURCE_STYLUS) && nameLooksLikeTablet(dev);
    }

    public static boolean isTabletConnected() {
        for (int id : InputDevice.getDeviceIds()) {
            if (isGraphicsTablet(InputDevice.getDevice(id))) {
                return true;
            }
        }
        return false;
    }

    // True if this event comes from a pen (built-in stylus or external tablet)
    public static boolean isTabletPenEvent(MotionEvent event) {
        if (event.getPointerCount() < 1) {
            return false;
        }
        int tool = event.getToolType(0);
        if (tool == MotionEvent.TOOL_TYPE_STYLUS || tool == MotionEvent.TOOL_TYPE_ERASER) {
            return true;
        }
        if (tool == MotionEvent.TOOL_TYPE_FINGER) {
            return false;
        }
        // Relative mouse motion (pointer capture) is never a tablet
        if (event.getSource() == InputDevice.SOURCE_MOUSE_RELATIVE) {
            return false;
        }
        return (event.getSource() & InputDevice.SOURCE_STYLUS) == InputDevice.SOURCE_STYLUS ||
                isGraphicsTablet(event.getDevice());
    }
}

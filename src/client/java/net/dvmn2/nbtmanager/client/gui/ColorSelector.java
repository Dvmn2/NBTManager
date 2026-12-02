package net.dvmn2.nbtmanager.client.gui;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * The state of one color choice and the three widgets that edit it: a saturation/value square, a hue slider and a
 * hex field. The screen places the widgets; this class keeps them in step with each other. The widgets are created
 * from the current state, so a screen that is initialised again (for example after a nested screen closes) gets
 * them back as they were. Client thread only.
 */
final class ColorSelector {

    private static final int HEX_LENGTH = 6;
    private static final int HUE_DEGREES = 360;
    private static final int RGB_MASK = 0xFFFFFF;
    private static final int COLOR_FIELD = 0xFFE0E0E0;
    private static final int COLOR_FIELD_INVALID = 0xFFFF5555;

    private int rgb;
    private float hue;
    private float saturation;
    private float value;
    private boolean syncing;
    private @Nullable ColorSquareWidget square;
    private @Nullable HueSlider hueSlider;
    private @Nullable TextFieldWidget hexField;

    ColorSelector(int initialRgb) {
        rgb = initialRgb & RGB_MASK;
        syncHsv();
    }

    /** Returns the chosen color as {@code 0xRRGGBB}. */
    int rgb() {
        return rgb;
    }

    /** Sets the color and moves every widget that exists. */
    void setRgb(int newRgb) {
        rgb = newRgb & RGB_MASK;
        syncHsv();
        syncWidgets();
        if (hexField != null) {
            setHexText(hexField);
        }
    }

    ColorSquareWidget createSquare(int x, int y, int size) {
        ColorSquareWidget created = new ColorSquareWidget(x, y, size, (pickedSaturation, pickedValue) -> {
            saturation = pickedSaturation;
            value = pickedValue;
            rgb = Hsv.toRgb(hue, saturation, value);
            if (hexField != null) {
                setHexText(hexField);
            }
        });
        created.set(hue, saturation, value);
        square = created;
        return created;
    }

    HueSlider createHueSlider(int x, int y, int width, int height) {
        HueSlider created = new HueSlider(x, y, width, height, hue,
                fraction -> Text.translatable("nbtmanager.color.hue", Math.round(fraction * HUE_DEGREES)),
                fraction -> {
                    hue = (float) fraction;
                    rgb = Hsv.toRgb(hue, saturation, value);
                    if (square != null) {
                        square.set(hue, saturation, value);
                    }
                    if (hexField != null) {
                        setHexText(hexField);
                    }
                });
        hueSlider = created;
        return created;
    }

    TextFieldWidget createHexField(TextRenderer font, int x, int y, int width, int height) {
        TextFieldWidget created = new TextFieldWidget(font, x, y, width, height,
                Text.translatable("nbtmanager.color.hex"));
        created.setMaxLength(HEX_LENGTH);
        created.setTextPredicate(text -> text.chars().allMatch(c -> Character.digit(c, 16) >= 0));
        created.setText(hex(rgb));
        created.setChangedListener(this::onHexChanged);
        hexField = created;
        return created;
    }

    /** Parses a six digit hex color; returns null when the text is not exactly six hex digits. */
    static @Nullable Integer parseHex(String text) {
        if (text.length() != HEX_LENGTH) {
            return null;
        }
        int parsed = 0;
        for (int i = 0; i < text.length(); i++) {
            int digit = Character.digit(text.charAt(i), 16);
            if (digit < 0) {
                return null;
            }
            parsed = (parsed << 4) | digit;
        }
        return parsed;
    }

    /** Formats a color as six lower-case hex digits. */
    static String hex(int rgb) {
        return String.format(Locale.ROOT, "%06x", rgb & RGB_MASK);
    }

    private void onHexChanged(String text) {
        if (syncing || hexField == null) {
            return;
        }
        @Nullable Integer parsed = parseHex(text);
        hexField.setEditableColor(parsed == null ? COLOR_FIELD_INVALID : COLOR_FIELD);
        if (parsed == null) {
            return;
        }
        rgb = parsed;
        syncHsv();
        syncWidgets();
    }

    private void syncHsv() {
        Hsv hsv = Hsv.ofRgb(rgb, hue);
        hue = hsv.hue();
        saturation = hsv.saturation();
        value = hsv.value();
    }

    private void syncWidgets() {
        if (square != null) {
            square.set(hue, saturation, value);
        }
        if (hueSlider != null) {
            hueSlider.set(hue);
        }
    }

    private void setHexText(TextFieldWidget field) {
        syncing = true;
        field.setText(hex(rgb));
        field.setEditableColor(COLOR_FIELD);
        syncing = false;
    }
}

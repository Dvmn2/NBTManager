package net.dvmn2.nbtmanager.client.gui;

/**
 * A color in hue, saturation and value, each in the range 0 to 1, with conversions from and to packed RGB.
 *
 * @param hue        the position on the color wheel; 1 is the same as 0
 * @param saturation 0 is gray, 1 is the purest color
 * @param value      0 is black, 1 is the brightest
 */
public record Hsv(float hue, float saturation, float value) {

    private static final float SECTORS = 6f;
    private static final float CHANNEL_MAX = 255f;

    /** Converts to {@code 0xRRGGBB}. */
    public static int toRgb(float hue, float saturation, float value) {
        float sector = (hue - (float) Math.floor(hue)) * SECTORS;
        int index = (int) sector;
        float fraction = sector - index;
        float low = value * (1f - saturation);
        float falling = value * (1f - saturation * fraction);
        float rising = value * (1f - saturation * (1f - fraction));
        return switch (index) {
            case 0 -> pack(value, rising, low);
            case 1 -> pack(falling, value, low);
            case 2 -> pack(low, value, rising);
            case 3 -> pack(low, falling, value);
            case 4 -> pack(rising, low, value);
            default -> pack(value, low, falling);
        };
    }

    /**
     * Converts from {@code 0xRRGGBB}.
     *
     * @param fallbackHue the hue to keep when the color is gray and has none
     */
    public static Hsv ofRgb(int rgb, float fallbackHue) {
        float red = ((rgb >> 16) & 0xFF) / CHANNEL_MAX;
        float green = ((rgb >> 8) & 0xFF) / CHANNEL_MAX;
        float blue = (rgb & 0xFF) / CHANNEL_MAX;
        float max = Math.max(red, Math.max(green, blue));
        float delta = max - Math.min(red, Math.min(green, blue));
        float saturation = max == 0f ? 0f : delta / max;
        if (delta == 0f) {
            return new Hsv(fallbackHue, saturation, max);
        }
        float sector;
        if (max == red) {
            sector = ((green - blue) / delta + SECTORS) % SECTORS;
        } else if (max == green) {
            sector = (blue - red) / delta + 2f;
        } else {
            sector = (red - green) / delta + 4f;
        }
        return new Hsv(sector / SECTORS, saturation, max);
    }

    private static int pack(float red, float green, float blue) {
        return (Math.round(red * CHANNEL_MAX) << 16) | (Math.round(green * CHANNEL_MAX) << 8)
                | Math.round(blue * CHANNEL_MAX);
    }
}

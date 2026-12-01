package net.dvmn2.nbtmanager.client.gui;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.text.Text;

/**
 * A square that picks saturation (left to right) and value (bottom to top) of one hue by clicking or dragging.
 * The columns are drawn as vertical gradients, so a frame costs one fill per pixel column.
 */
final class ColorSquareWidget extends ClickableWidget {

    /** Receives the picked saturation and value, both in 0 to 1. */
    interface Listener {
        void onPicked(float saturation, float value);
    }

    private static final int COLOR_BLACK = 0xFF000000;
    private static final int COLOR_MARKER = 0xFFFFFFFF;
    private static final int MARKER_RADIUS = 3;

    private final Listener listener;
    private float hue;
    private float saturation;
    private float value;

    ColorSquareWidget(int x, int y, int size, Listener listener) {
        super(x, y, size, size, Text.empty());
        this.listener = listener;
    }

    /** Moves the marker and recolors the square without notifying the listener. */
    void set(float hue, float saturation, float value) {
        this.hue = hue;
        this.saturation = saturation;
        this.value = value;
    }

    @Override
    protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
        for (int column = 0; column < width; column++) {
            float columnSaturation = column / (float) (width - 1);
            int top = COLOR_BLACK | Hsv.toRgb(hue, columnSaturation, 1f);
            context.fillGradient(getX() + column, getY(), getX() + column + 1, getY() + height, top, COLOR_BLACK);
        }
        int markerX = getX() + Math.round(saturation * (width - 1));
        int markerY = getY() + Math.round((1f - value) * (height - 1));
        context.fill(markerX - MARKER_RADIUS, markerY, markerX + MARKER_RADIUS + 1, markerY + 1, COLOR_MARKER);
        context.fill(markerX, markerY - MARKER_RADIUS, markerX + 1, markerY + MARKER_RADIUS + 1, COLOR_MARKER);
    }

    @Override
    public void onClick(Click click, boolean doubled) {
        pick(click.x(), click.y());
    }

    @Override
    protected void onDrag(Click click, double offsetX, double offsetY) {
        pick(click.x(), click.y());
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder builder) {
        // A pointer-only widget; the hex field next to it is the accessible way to enter a color.
    }

    private void pick(double mouseX, double mouseY) {
        saturation = clamp((float) ((mouseX - getX()) / (width - 1)));
        value = 1f - clamp((float) ((mouseY - getY()) / (height - 1)));
        listener.onPicked(saturation, value);
    }

    private static float clamp(float fraction) {
        return Math.max(0f, Math.min(1f, fraction));
    }
}

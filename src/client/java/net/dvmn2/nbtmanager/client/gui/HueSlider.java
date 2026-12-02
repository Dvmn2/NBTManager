package net.dvmn2.nbtmanager.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/**
 * A hue slider whose track is the hue map itself (full saturation and value), so the handle shows which color
 * every hue is. The handle is positioned like the vanilla slider handle, so clicks land where it is drawn.
 * Client thread only.
 */
final class HueSlider extends ValueSlider {

    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_OPAQUE = 0xFF000000;
    private static final int COLOR_HANDLE = 0xFFFFFFFF;
    private static final int COLOR_HANDLE_BORDER = 0xFF000000;
    private static final int HUE_HANDLE_HALF_WIDTH = 2;
    private static final int HUE_TRACK_INSET = 4;

    private final int[] columns;

    HueSlider(int x, int y, int width, int height, double initial, DoubleFunction<Text> labeler,
            DoubleConsumer onValue) {
        super(x, y, width, height, initial, labeler, onValue);
        columns = new int[width];
        for (int column = 0; column < width; column++) {
            columns[column] = COLOR_OPAQUE | Hsv.toRgb(column / (float) (width - 1), 1f, 1f);
        }
    }

    @Override
    public void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
        for (int column = 0; column < width; column++) {
            context.fill(getX() + column, getY(), getX() + column + 1, getY() + height, columns[column]);
        }
        int handleX = getX() + HUE_TRACK_INSET + (int) Math.round(value * (width - 2 * HUE_TRACK_INSET));
        context.fill(handleX - HUE_HANDLE_HALF_WIDTH - 1, getY() - 1, handleX + HUE_HANDLE_HALF_WIDTH + 1,
                getY() + height + 1, COLOR_HANDLE_BORDER);
        context.fill(handleX - HUE_HANDLE_HALF_WIDTH, getY(), handleX + HUE_HANDLE_HALF_WIDTH, getY() + height,
                COLOR_HANDLE);
        TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
        Text label = getMessage();
        context.drawTextWithShadow(renderer, label, getX() + (width - renderer.getWidth(label)) / 2,
                getY() + (height - renderer.fontHeight) / 2, COLOR_TEXT);
    }
}

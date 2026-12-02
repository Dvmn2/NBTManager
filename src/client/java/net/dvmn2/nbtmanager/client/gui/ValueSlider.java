package net.dvmn2.nbtmanager.client.gui;

import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/** A horizontal slider over 0 to 1 whose label is computed from the value. Client thread only. */
class ValueSlider extends SliderWidget {

    private final DoubleFunction<Text> labeler;
    private final DoubleConsumer onValue;

    ValueSlider(int x, int y, int width, int height, double initial, DoubleFunction<Text> labeler,
            DoubleConsumer onValue) {
        super(x, y, width, height, Text.empty(), initial);
        this.labeler = labeler;
        this.onValue = onValue;
        updateMessage();
    }

    /** Moves the handle without notifying the listener. */
    void set(double fraction) {
        value = Math.max(0.0, Math.min(1.0, fraction));
        updateMessage();
    }

    @Override
    protected void updateMessage() {
        setMessage(labeler.apply(value));
    }

    @Override
    protected void applyValue() {
        onValue.accept(value);
    }
}

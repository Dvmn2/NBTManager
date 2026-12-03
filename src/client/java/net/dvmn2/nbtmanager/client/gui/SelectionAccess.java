package net.dvmn2.nbtmanager.client.gui;

import net.dvmn2.nbtmanager.client.mixin.EditBoxAccessor;
import net.dvmn2.nbtmanager.client.mixin.EditBoxWidgetAccessor;
import net.dvmn2.nbtmanager.client.mixin.TextFieldWidgetAccessor;
import net.minecraft.client.gui.widget.EditBoxWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;

/**
 * Reads and sets the cursor and the selection of text widgets; the only place that touches the accessor mixins
 * of the text widgets. Client thread only.
 */
public final class SelectionAccess {

    /** A selection in characters: {@code start <= end}; equal values mean "no selection, cursor there". */
    public record Range(int start, int end) {

        /** Returns true if no text is selected. */
        public boolean isEmpty() {
            return start == end;
        }
    }

    private SelectionAccess() {
    }

    /** Returns the selection of a single-line field, or its cursor as an empty range. */
    public static Range of(TextFieldWidget field) {
        int other = ((TextFieldWidgetAccessor) field).nbtmanager$getSelectionEnd();
        return ordered(field.getCursor(), other, field.getText().length());
    }

    /** Returns the selection of a multi-line box, or its cursor as an empty range. */
    public static Range of(EditBoxWidget box) {
        EditBoxAccessor model = (EditBoxAccessor) ((EditBoxWidgetAccessor) box).nbtmanager$getEditBox();
        return ordered(model.nbtmanager$getCursor(), model.nbtmanager$getSelectionEnd(), box.getText().length());
    }

    /** Returns the selection of a formatted box as positions in its source, or its cursor as an empty range. */
    public static Range of(RichTextBox box) {
        return box.sourceSelection();
    }

    /** Puts the cursor of a single-line field at {@code cursor} and clears its selection. */
    public static void place(TextFieldWidget field, int cursor) {
        field.setCursor(clamp(cursor, field.getText().length()), false);
    }

    /** Puts the cursor of a multi-line box at {@code cursor} and clears its selection. */
    public static void place(EditBoxWidget box, int cursor) {
        EditBoxAccessor model = (EditBoxAccessor) ((EditBoxWidgetAccessor) box).nbtmanager$getEditBox();
        int position = clamp(cursor, box.getText().length());
        model.nbtmanager$setCursor(position);
        model.nbtmanager$setSelectionEnd(position);
    }

    /** Puts the cursor of a formatted box at a position in its source and clears its selection. */
    public static void place(RichTextBox box, int sourcePosition) {
        box.placeAtSource(sourcePosition);
    }

    private static Range ordered(int first, int second, int length) {
        int low = clamp(Math.min(first, second), length);
        int high = clamp(Math.max(first, second), length);
        return new Range(low, high);
    }

    private static int clamp(int value, int length) {
        return Math.max(0, Math.min(value, length));
    }
}

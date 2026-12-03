package net.dvmn2.nbtmanager.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A text box that shows MiniMessage source the way it will look: the tags are hidden and their effect is drawn.
 * It edits the visible text; the tags stay in the source around the characters they style (see
 * {@link MarkupView}). One line, or several lines that wrap and scroll. Client thread only.
 *
 * <p>The source is what the owner keeps: it is passed in, and every edit hands the new source to the listener.
 * Positions given to and returned by {@link SelectionAccess} are positions in the source, so that the buttons of
 * the Lore tab work on the same text whichever view is shown.
 */
public final class RichTextBox extends ClickableWidget {

    private static final int PADDING = 4;
    private static final int SCROLLBAR_WIDTH = 2;
    private static final int COLOR_BORDER_FOCUSED = 0xFFFFFFFF;
    private static final int COLOR_BORDER = 0xFFA0A0A0;
    private static final int COLOR_BACKGROUND = 0xFF000000;
    private static final int COLOR_TEXT = 0xFFE0E0E0;
    /** The color Minecraft gives lore text that has none. */
    private static final int COLOR_LORE = 0xFFAA00AA;
    private static final int COLOR_SELECTION = 0xA03366CC;
    private static final int COLOR_CURSOR = 0xFFD0D0D0;
    private static final int COLOR_SCROLLBAR = 0xFF808080;
    /** Blink period of the cursor, milliseconds. */
    private static final long BLINK_MS = 500L;
    private static final int WHEEL_LINES = 3;
    private static final int DELETE_CHAR = 0x7F;

    /** A visual line: visible characters {@code [start, end)}; {@code hardBreak} when a line break follows it. */
    private record Line(int start, int end, boolean hardBreak) {
    }

    private final TextRenderer font;
    private final boolean multiline;
    private final int maxLength;
    private final Consumer<String> listener;
    private MarkupView view;
    private int[] widths = new int[0];
    private List<Line> lines = List.of();
    private int cursor;
    private int anchor;
    /** Scroll offset, pixels: vertical in a multi-line box, horizontal in a single-line one. */
    private int scroll;

    /**
     * Creates the box.
     *
     * @param font      the font the text is measured and drawn with
     * @param multiline whether the box has several lines
     * @param maxLength the longest source accepted, in characters
     * @param source    the MiniMessage source to show
     * @param listener  receives the new source after every edit
     */
    public RichTextBox(TextRenderer font, int x, int y, int width, int height, boolean multiline, int maxLength,
                       String source, Consumer<String> listener) {
        super(x, y, width, height, Text.empty());
        this.font = font;
        this.multiline = multiline;
        this.maxLength = Math.max(maxLength, source.length());
        this.listener = listener;
        setView(MarkupView.parse(source, multiline));
    }

    // ---------- Input ----------

    @Override
    public boolean keyPressed(KeyInput input) {
        if (!isFocused()) {
            return false;
        }
        int modifiers = input.modifiers();
        boolean control = (modifiers & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0;
        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
        int key = input.key();
        if (control && handleShortcut(key)) {
            return true;
        }
        switch (key) {
            case GLFW.GLFW_KEY_LEFT -> moveTo(control ? wordBefore(cursor) : cursor - 1, shift);
            case GLFW.GLFW_KEY_RIGHT -> moveTo(control ? wordAfter(cursor) : cursor + 1, shift);
            case GLFW.GLFW_KEY_UP -> moveVertically(-1, shift);
            case GLFW.GLFW_KEY_DOWN -> moveVertically(1, shift);
            case GLFW.GLFW_KEY_HOME -> moveTo(lines.get(lineOf(cursor)).start(), shift);
            case GLFW.GLFW_KEY_END -> moveTo(lines.get(lineOf(cursor)).end(), shift);
            case GLFW.GLFW_KEY_BACKSPACE -> deleteBackward(control);
            case GLFW.GLFW_KEY_DELETE -> deleteForward(control);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                if (!multiline) {
                    return false;
                }
                insert("\n");
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        int codePoint = input.codepoint();
        if (!isFocused() || codePoint < ' ' || codePoint == DELETE_CHAR) {
            return false;
        }
        insert(new String(Character.toChars(codePoint)));
        return true;
    }

    @Override
    public void onClick(Click click, boolean doubled) {
        int index = indexAt(click.x(), click.y());
        if (doubled) {
            selectWordAt(index);
            return;
        }
        cursor = index;
        if (!isShiftDown()) {
            anchor = index;
        }
        ensureCursorVisible();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (!multiline || !isMouseOver(mouseX, mouseY) || maxScroll() == 0) {
            return false;
        }
        scroll = Math.max(0, Math.min(scroll - (int) Math.signum(verticalAmount) * WHEEL_LINES * font.fontHeight,
                maxScroll()));
        return true;
    }

    // ---------- Source positions ----------

    /** Returns the selection as positions in the source; both are the cursor when nothing is selected. */
    SelectionAccess.Range sourceSelection() {
        int[] range = view.sourceRange(selectionStart(), selectionEnd());
        return new SelectionAccess.Range(range[0], range[1]);
    }

    /** Puts the cursor at a source position and clears the selection. */
    void placeAtSource(int sourcePosition) {
        cursor = view.visibleAt(Math.max(0, Math.min(sourcePosition, view.source().length())));
        anchor = cursor;
        ensureCursorVisible();
    }

    // ---------- Rendering ----------

    @Override
    protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(getX(), getY(), getX() + width, getY() + height,
                isFocused() ? COLOR_BORDER_FOCUSED : COLOR_BORDER);
        context.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, COLOR_BACKGROUND);
        context.enableScissor(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1);
        int lineHeight = font.fontHeight;
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            int top = lineTop(i);
            if (top + lineHeight < getY() || top > getY() + height) {
                continue;
            }
            int left = lineLeft();
            drawSelection(context, line, left, top);
            context.drawTextWithShadow(font, lineText(line), left, top, multiline ? COLOR_LORE : COLOR_TEXT);
        }
        if (isFocused() && Util.getMeasuringTimeMs() / BLINK_MS % 2 == 0) {
            drawCursor(context);
        }
        context.disableScissor();
        drawScrollbar(context);
    }

    @Override
    protected void onDrag(Click click, double offsetX, double offsetY) {
        cursor = indexAt(click.x(), click.y());
        ensureCursorVisible();
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder builder) {
        // The text is not read out: it is markup, and the preview next to the box shows the result.
    }

    private void drawSelection(DrawContext context, Line line, int left, int top) {
        int from = Math.max(selectionStart(), line.start());
        int to = Math.min(selectionEnd(), line.end());
        boolean spansBreak = line.hardBreak() && selectionStart() <= line.end() && selectionEnd() > line.end();
        if (from >= to && !spansBreak) {
            return;
        }
        int x1 = left + widthBetween(line.start(), from);
        int x2 = left + widthBetween(line.start(), Math.max(to, from));
        if (spansBreak) {
            x2 += font.getWidth(" ");
        }
        context.fill(x1, top - 1, x2, top + font.fontHeight, COLOR_SELECTION);
    }

    private void drawCursor(DrawContext context) {
        int index = lineOf(cursor);
        Line line = lines.get(index);
        int x = lineLeft() + widthBetween(line.start(), cursor);
        int top = lineTop(index);
        context.fill(x, top - 1, x + 1, top + font.fontHeight, COLOR_CURSOR);
    }

    private void drawScrollbar(DrawContext context) {
        if (!multiline) {
            return;
        }
        int content = contentHeight();
        int inner = height - 2 * PADDING;
        if (content <= inner) {
            return;
        }
        int thumb = Math.max(font.fontHeight, inner * inner / content);
        int travel = inner - thumb;
        int top = getY() + PADDING + (maxScroll() == 0 ? 0 : travel * scroll / maxScroll());
        int right = getX() + width - 1;
        context.fill(right - SCROLLBAR_WIDTH, top, right, top + thumb, COLOR_SCROLLBAR);
    }

    /** One line of the visible text as styled characters. */
    private OrderedText lineText(Line line) {
        String plain = view.plain();
        return visitor -> {
            int i = line.start();
            while (i < line.end()) {
                int codePoint = plain.codePointAt(i);
                if (!visitor.accept(i - line.start(), view.style(i), codePoint)) {
                    return false;
                }
                i += Character.charCount(codePoint);
            }
            return true;
        };
    }

    // ---------- Layout ----------

    private void setView(MarkupView next) {
        view = next;
        String plain = next.plain();
        widths = new int[plain.length()];
        for (int i = 0; i < widths.length; i++) {
            boolean secondHalf = i > 0 && Character.isLowSurrogate(plain.charAt(i))
                    && Character.isHighSurrogate(plain.charAt(i - 1));
            if (!secondHalf) {
                int length = Character.charCount(plain.codePointAt(i));
                widths[i] = font.getWidth(lineText(new Line(i, i + length, false)));
            }
        }
        cursor = Math.min(cursor, plain.length());
        anchor = Math.min(anchor, plain.length());
        lines = wrap();
    }

    private List<Line> wrap() {
        String plain = view.plain();
        List<Line> result = new ArrayList<>();
        if (!multiline) {
            result.add(new Line(0, plain.length(), false));
            return result;
        }
        int innerWidth = width - 2 * PADDING - SCROLLBAR_WIDTH;
        int start = 0;
        while (true) {
            int newline = plain.indexOf('\n', start);
            int paragraphEnd = newline < 0 ? plain.length() : newline;
            int lineStart = start;
            while (true) {
                int lineEnd = fit(lineStart, paragraphEnd, innerWidth);
                if (lineEnd >= paragraphEnd) {
                    result.add(new Line(lineStart, paragraphEnd, newline >= 0));
                    break;
                }
                result.add(new Line(lineStart, lineEnd, false));
                lineStart = lineEnd;
            }
            if (newline < 0) {
                return result;
            }
            start = newline + 1;
        }
    }

    /** Returns where a line that starts at {@code start} ends: at a space if it can, and never empty. */
    private int fit(int start, int end, int maxWidth) {
        int used = 0;
        int lastSpace = -1;
        for (int i = start; i < end; i++) {
            used += widths[i];
            if (used > maxWidth && i > start) {
                return lastSpace >= start ? lastSpace + 1 : i;
            }
            if (view.plain().charAt(i) == ' ') {
                lastSpace = i;
            }
        }
        return end;
    }

    private int lineLeft() {
        return getX() + PADDING - (multiline ? 0 : scroll);
    }

    private int lineTop(int lineIndex) {
        if (!multiline) {
            return getY() + (height - font.fontHeight) / 2;
        }
        return getY() + PADDING + lineIndex * font.fontHeight - scroll;
    }

    private int contentHeight() {
        return lines.size() * font.fontHeight + 2 * PADDING;
    }

    private int maxScroll() {
        if (multiline) {
            return Math.max(0, contentHeight() - height);
        }
        return Math.max(0, widthBetween(0, view.plain().length()) + 2 * PADDING - width);
    }

    private int widthBetween(int from, int to) {
        int sum = 0;
        for (int i = from; i < to; i++) {
            sum += widths[i];
        }
        return sum;
    }

    /** The line that holds a position; a position between two wrapped lines belongs to the second. */
    private int lineOf(int position) {
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            boolean last = i == lines.size() - 1;
            if (position < line.end() || position == line.end() && (last || line.hardBreak())) {
                return i;
            }
        }
        return lines.size() - 1;
    }

    private void ensureCursorVisible() {
        if (multiline) {
            int top = lineOf(cursor) * font.fontHeight;
            int inner = height - 2 * PADDING;
            if (top < scroll) {
                scroll = top;
            } else if (top + font.fontHeight > scroll + inner) {
                scroll = top + font.fontHeight - inner;
            }
        } else {
            int x = widthBetween(0, cursor);
            int inner = width - 2 * PADDING;
            if (x < scroll) {
                scroll = x;
            } else if (x + 1 > scroll + inner) {
                scroll = x + 1 - inner;
            }
        }
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
    }

    /** The visible position nearest to a point on the screen. */
    private int indexAt(double mouseX, double mouseY) {
        int lineIndex = 0;
        if (multiline) {
            int row = (int) Math.floor((mouseY - getY() - PADDING + scroll) / font.fontHeight);
            lineIndex = Math.max(0, Math.min(row, lines.size() - 1));
        }
        Line line = lines.get(lineIndex);
        double x = mouseX - lineLeft();
        int index = line.start();
        double used = 0;
        while (index < line.end() && used + widths[index] / 2.0 < x) {
            used += widths[index];
            index++;
        }
        return index;
    }

    // ---------- Input helpers ----------

    private boolean handleShortcut(int key) {
        switch (key) {
            case GLFW.GLFW_KEY_A -> {
                anchor = 0;
                cursor = view.plain().length();
            }
            case GLFW.GLFW_KEY_C -> copySelection();
            case GLFW.GLFW_KEY_X -> {
                copySelection();
                replaceSelection("");
            }
            case GLFW.GLFW_KEY_V -> insert(clipboard());
            default -> {
                return false;
            }
        }
        return true;
    }

    private void copySelection() {
        if (selectionStart() < selectionEnd()) {
            MinecraftClient.getInstance().keyboard.setClipboard(
                    view.plain().substring(selectionStart(), selectionEnd()));
        }
    }

    private static String clipboard() {
        return MinecraftClient.getInstance().keyboard.getClipboard().replace("\r", "");
    }

    private static boolean isShiftDown() {
        long window = MinecraftClient.getInstance().getWindow().getHandle();
        return GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
    }

    // ---------- Cursor movement ----------

    private int selectionStart() {
        return Math.min(cursor, anchor);
    }

    private int selectionEnd() {
        return Math.max(cursor, anchor);
    }

    private void moveTo(int position, boolean extend) {
        cursor = Math.max(0, Math.min(position, view.plain().length()));
        if (!extend) {
            anchor = cursor;
        }
        ensureCursorVisible();
    }

    private void moveVertically(int direction, boolean extend) {
        if (!multiline) {
            moveTo(direction < 0 ? 0 : view.plain().length(), extend);
            return;
        }
        int index = lineOf(cursor) + direction;
        if (index < 0) {
            moveTo(0, extend);
            return;
        }
        if (index >= lines.size()) {
            moveTo(view.plain().length(), extend);
            return;
        }
        int x = widthBetween(lines.get(lineOf(cursor)).start(), cursor);
        Line target = lines.get(index);
        int position = target.start();
        int used = 0;
        while (position < target.end() && used + widths[position] / 2 < x) {
            used += widths[position];
            position++;
        }
        moveTo(position, extend);
    }

    private void selectWordAt(int position) {
        String plain = view.plain();
        int start = position;
        while (start > 0 && !Character.isWhitespace(plain.charAt(start - 1))) {
            start--;
        }
        int end = position;
        while (end < plain.length() && !Character.isWhitespace(plain.charAt(end))) {
            end++;
        }
        anchor = start;
        cursor = end;
    }

    private int wordBefore(int position) {
        String plain = view.plain();
        int i = Math.min(position, plain.length());
        while (i > 0 && Character.isWhitespace(plain.charAt(i - 1))) {
            i--;
        }
        while (i > 0 && !Character.isWhitespace(plain.charAt(i - 1))) {
            i--;
        }
        return i;
    }

    private int wordAfter(int position) {
        String plain = view.plain();
        int i = Math.max(position, 0);
        while (i < plain.length() && !Character.isWhitespace(plain.charAt(i))) {
            i++;
        }
        while (i < plain.length() && Character.isWhitespace(plain.charAt(i))) {
            i++;
        }
        return i;
    }

    // ---------- Editing ----------

    private void deleteBackward(boolean word) {
        if (selectionStart() < selectionEnd()) {
            replaceSelection("");
        } else if (cursor > 0) {
            apply(word ? wordBefore(cursor) : cursor - 1, cursor, "");
        }
    }

    private void deleteForward(boolean word) {
        if (selectionStart() < selectionEnd()) {
            replaceSelection("");
        } else if (cursor < view.plain().length()) {
            apply(cursor, word ? wordAfter(cursor) : cursor + 1, "");
        }
    }

    private void insert(String text) {
        replaceSelection(text);
    }

    private void replaceSelection(String text) {
        apply(selectionStart(), selectionEnd(), text);
    }

    /** Replaces visible characters {@code [start, end)} and reports the new source; refused above the limit. */
    private void apply(int start, int end, String text) {
        MarkupView.Edit edit = view.replace(start, end, text, multiline);
        if (edit.source().length() > maxLength && edit.source().length() > view.source().length()) {
            return;
        }
        setView(MarkupView.parse(edit.source(), multiline));
        cursor = Math.min(edit.cursor(), view.plain().length());
        anchor = cursor;
        ensureCursorVisible();
        listener.accept(edit.source());
    }
}

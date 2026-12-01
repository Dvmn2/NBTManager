package net.dvmn2.nbtmanager.client.gui;

import net.dvmn2.nbtmanager.client.NBTManagerConfig;
import net.dvmn2.nbtmanager.client.preset.PresetStore;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

/**
 * Asks for a name and stores the text as a preset; a preset with the same name is replaced. Returns to the editor
 * after saving, Esc or Cancel returns without saving. Client thread only.
 */
public final class PresetSaveScreen extends Screen {

    private static final int FIELD_WIDTH = 200;
    private static final int CONTROL_HEIGHT = 20;
    private static final int GAP = 4;
    private static final int LINE_GAP = 12;
    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_INFO = 0xFFAAAAAA;
    private static final int COLOR_ERROR = 0xFFFF5555;

    private final Screen parent;
    private final String text;
    private TextFieldWidget nameField;
    private Text error = Text.empty();

    /**
     * Creates the screen.
     *
     * @param parent the screen to return to
     * @param text   the text the preset will hold
     */
    public PresetSaveScreen(Screen parent, String text) {
        super(Text.translatable("nbtmanager.preset.save"));
        this.parent = parent;
        this.text = text;
    }

    @Override
    protected void init() {
        int left = (width - FIELD_WIDTH) / 2;
        int top = height / 2 - CONTROL_HEIGHT;
        nameField = new TextFieldWidget(textRenderer, left, top, FIELD_WIDTH, CONTROL_HEIGHT,
                Text.translatable("nbtmanager.preset.name"));
        nameField.setMaxLength(NBTManagerConfig.MAX_PRESET_NAME_LENGTH);
        nameField.setPlaceholder(Text.translatable("nbtmanager.preset.name"));
        addDrawableChild(nameField);
        setInitialFocus(nameField);

        int buttonWidth = (FIELD_WIDTH - GAP) / 2;
        int buttonTop = top + CONTROL_HEIGHT + 2 * LINE_GAP;
        addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.button.save"), pressed -> save())
                .dimensions(left, buttonTop, buttonWidth, CONTROL_HEIGHT).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.button.cancel"), pressed -> close())
                .dimensions(left + buttonWidth + GAP, buttonTop, FIELD_WIDTH - buttonWidth - GAP, CONTROL_HEIGHT)
                .build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        int top = height / 2 - CONTROL_HEIGHT;
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, top - LINE_GAP - GAP, COLOR_TEXT);
        context.drawCenteredTextWithShadow(textRenderer, Text.translatable("nbtmanager.preset.overwrite_hint"),
                width / 2, top + CONTROL_HEIGHT + GAP, COLOR_INFO);
        context.drawCenteredTextWithShadow(textRenderer, error, width / 2, top + CONTROL_HEIGHT + GAP + LINE_GAP,
                COLOR_ERROR);
    }

    @Override
    public void close() {
        if (client != null) {
            client.setScreen(parent);
        }
    }

    private void save() {
        switch (PresetStore.save(nameField.getText(), text)) {
            case SAVED -> close();
            case EMPTY_TEXT -> error = Text.translatable("nbtmanager.preset.error.empty");
            case INVALID_NAME -> error = Text.translatable("nbtmanager.preset.error.name",
                    NBTManagerConfig.MAX_PRESET_NAME_LENGTH);
            case TOO_LONG -> error = Text.translatable("nbtmanager.preset.error.too_long",
                    NBTManagerConfig.MAX_PRESET_TEXT_LENGTH);
            case LIMIT_REACHED -> error = Text.translatable("nbtmanager.preset.error.limit",
                    NBTManagerConfig.MAX_PRESETS);
        }
    }
}

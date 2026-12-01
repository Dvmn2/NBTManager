package net.dvmn2.nbtmanager.client.gui;

import net.dvmn2.nbtmanager.client.NBTManagerConfig.Preset;
import net.dvmn2.nbtmanager.client.preset.PresetStore;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;
import java.util.function.Consumer;

/**
 * The first step of the preset flow: choose whether to save the text or to load a saved preset. Saving continues
 * in {@link PresetSaveScreen}, loading in a {@link PickerScreen} with delete buttons. Both return straight to the
 * editor. Client thread only.
 */
public final class PresetMenuScreen extends Screen {

    private static final int BUTTON_WIDTH = 160;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_GAP = 4;
    private static final int TITLE_GAP = 16;
    private static final int PREVIEW_LENGTH = 40;
    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final String ELLIPSIS = "…";

    private final Screen parent;
    private final String textToSave;
    private final Consumer<Preset> onLoad;

    /**
     * Creates the menu.
     *
     * @param parent     the screen to return to
     * @param textToSave the text a new preset would hold; empty disables saving
     * @param onLoad     called with a chosen preset before returning to {@code parent}
     */
    public PresetMenuScreen(Screen parent, String textToSave, Consumer<Preset> onLoad) {
        super(Text.translatable("nbtmanager.preset.title"));
        this.parent = parent;
        this.textToSave = textToSave;
        this.onLoad = onLoad;
    }

    @Override
    protected void init() {
        int left = (width - BUTTON_WIDTH) / 2;
        int top = height / 2 - BUTTON_HEIGHT - BUTTON_GAP;
        ButtonWidget save = addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.preset.save"),
                        pressed -> openSave())
                .dimensions(left, top, BUTTON_WIDTH, BUTTON_HEIGHT).build());
        save.active = !textToSave.isEmpty();
        ButtonWidget load = addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.preset.load"),
                        pressed -> openLoad())
                .dimensions(left, top + BUTTON_HEIGHT + BUTTON_GAP, BUTTON_WIDTH, BUTTON_HEIGHT).build());
        load.active = !PresetStore.list().isEmpty();
        addDrawableChild(ButtonWidget.builder(Text.translatable("nbtmanager.button.cancel"), pressed -> close())
                .dimensions(left, top + 2 * (BUTTON_HEIGHT + BUTTON_GAP), BUTTON_WIDTH, BUTTON_HEIGHT).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2,
                height / 2 - BUTTON_HEIGHT - BUTTON_GAP - TITLE_GAP, COLOR_TEXT);
    }

    @Override
    public void close() {
        if (client != null) {
            client.setScreen(parent);
        }
    }

    private void openSave() {
        if (client != null) {
            client.setScreen(new PresetSaveScreen(parent, textToSave));
        }
    }

    private void openLoad() {
        if (client == null) {
            return;
        }
        List<PickerScreen.Entry<Preset>> entries = PresetStore.list().stream()
                .map(PresetMenuScreen::toEntry)
                .toList();
        client.setScreen(new PickerScreen<>(parent, Text.translatable("nbtmanager.picker.preset"), entries, onLoad,
                preset -> PresetStore.delete(preset.name())));
    }

    private static PickerScreen.Entry<Preset> toEntry(Preset preset) {
        String flat = preset.text().replace('\n', ' ');
        String preview = flat.length() > PREVIEW_LENGTH ? flat.substring(0, PREVIEW_LENGTH) + ELLIPSIS : flat;
        Text label = Text.empty().append(Text.literal(preset.name()))
                .append(Text.literal("  " + preview).formatted(Formatting.GRAY));
        return new PickerScreen.Entry<>(preset, label, preset.name() + " " + preset.text());
    }
}

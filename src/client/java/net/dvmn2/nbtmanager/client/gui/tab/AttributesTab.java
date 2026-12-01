package net.dvmn2.nbtmanager.client.gui.tab;

import net.dvmn2.nbtmanager.client.gui.EditorScreen;
import net.dvmn2.nbtmanager.client.gui.RegistryIds;
import net.dvmn2.nbtmanager.client.network.ItemData;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.NBTManagerProtocol;
import net.dvmn2.nbtmanager.client.network.Tab;
import net.dvmn2.nbtmanager.client.state.NBTManagerState;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;

/** Edits the explicit attribute modifiers of an item. */
public final class AttributesTab extends EditorTab {

    private static final List<String> SLOTS =
            List.of("any", "mainhand", "offhand", "hand", "feet", "legs", "chest", "head", "armor");
    private static final int OPERATIONS = 3;
    private static final int HINT_HEIGHT = 10;
    private static final int HINT_LABEL_SHIFT = 4;
    private static final int AMOUNT_FIELD_WIDTH = 64;
    private static final int OPERATION_BUTTON_WIDTH = 96;
    private static final int SLOT_BUTTON_WIDTH = 64;
    private static final int LINE_COUNT = 2;
    private static final int ADD_BUTTON_WIDTH = 140;
    private static final double MAX_AMOUNT = 1_000_000.0;
    private static final String PICKER_LABEL = "...";
    private static final String DEFAULT_ATTRIBUTE = "minecraft:attack_damage";
    private static final String ID_PREFIX = "nbtmanager:modifier_";

    /** Mutable draft of one attribute modifier row. */
    private static final class Draft {
        private String attribute;
        private String id;
        private String amount;
        private int operation;
        private int slot;

        private Draft(String attribute, String id, String amount, int operation, int slot) {
            this.attribute = attribute;
            this.id = id;
            this.amount = amount;
            this.operation = operation;
            this.slot = slot;
        }
    }

    private final List<Draft> drafts = new ArrayList<>();

    public AttributesTab(EditorScreen screen, ItemPayload source, NBTManagerState.Hello hello) {
        super(screen, source, hello);
        for (ItemData.AttributeEntry entry : source.data().attributes()) {
            drafts.add(new Draft(entry.attribute(), entry.id(), String.valueOf(entry.amount()),
                    Math.max(0, Math.min(OPERATIONS - 1, entry.operation())),
                    Math.max(0, SLOTS.indexOf(entry.slot()))));
        }
    }

    @Override
    public Tab tab() {
        return Tab.ATTRIBUTES;
    }

    @Override
    protected List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        rows.add(new Row(HINT_HEIGHT, rowTop ->
                label(left(), rowTop - HINT_LABEL_SHIFT, Text.translatable("nbtmanager.attributes.hint"))));
        for (Draft draft : drafts) {
            rows.add(modifierRow(draft));
        }
        rows.add(new Row(CONTROL_HEIGHT, rowTop -> {
            ButtonWidget add = button(left(), rowTop, ADD_BUTTON_WIDTH,
                    Text.translatable("nbtmanager.button.add_modifier"), () -> {
                        drafts.add(new Draft(DEFAULT_ATTRIBUTE, freshId(), "1.0", 0, 1));
                        rebuildAtEnd();
                        screen.onChanged(false);
                    });
            add.active = drafts.size() < NBTManagerProtocol.MAX_ENTRIES;
        }));
        return rows;
    }

    @Override
    public ItemData merge(ItemData base) {
        List<ItemData.AttributeEntry> entries = new ArrayList<>(drafts.size());
        for (Draft draft : drafts) {
            entries.add(new ItemData.AttributeEntry(normalizeId(draft.attribute), normalizeId(draft.id),
                    parseDouble(draft.amount, 0.0), draft.operation, SLOTS.get(draft.slot)));
        }
        return base.withAttributes(List.copyOf(entries));
    }

    @Override
    public @Nullable String validate() {
        Set<String> seen = new HashSet<>();
        for (Draft draft : drafts) {
            Identifier attribute = RegistryIds.parse(draft.attribute);
            Identifier id = RegistryIds.parse(draft.id);
            if (attribute == null || id == null || !RegistryIds.hasAttribute(attribute)) {
                return ERROR_ID;
            }
            double amount = parseDouble(draft.amount, Double.NaN);
            if (Double.isNaN(amount) || Math.abs(amount) > MAX_AMOUNT) {
                return ERROR_NUMBER;
            }
            if (!seen.add(attribute + "|" + id)) {
                return ERROR_DUPLICATE;
            }
        }
        return null;
    }

    private Row modifierRow(Draft draft) {
        return new Row(LINE_COUNT * CONTROL_HEIGHT + GAP, rowTop -> {
            int attributeWidth = contentWidth() - 2 * (SMALL_BUTTON + GAP);
            TextFieldWidget attribute = textField(left(), rowTop, attributeWidth, draft.attribute, ID_LENGTH,
                    value -> draft.attribute = value);
            markAttribute(attribute, draft.attribute);
            attribute.setChangedListener(value -> {
                draft.attribute = value;
                markAttribute(attribute, value);
                screen.onChanged(false);
            });
            int next = left() + attributeWidth + GAP;
            button(next, rowTop, SMALL_BUTTON, Text.literal(PICKER_LABEL), () -> pick(draft));
            button(next + SMALL_BUTTON + GAP, rowTop, SMALL_BUTTON, Text.literal("X"), () -> {
                drafts.remove(draft);
                rebuild();
                screen.onChanged(false);
            });

            int secondLine = rowTop + CONTROL_HEIGHT + GAP;
            textField(left(), secondLine, AMOUNT_FIELD_WIDTH, draft.amount, ID_LENGTH, value -> {
                draft.amount = value;
                screen.onChanged(false);
            });
            int operationLeft = left() + AMOUNT_FIELD_WIDTH + GAP;
            cycleButton(operationLeft, secondLine, OPERATION_BUTTON_WIDTH, () -> draft.operation,
                    value -> draft.operation = value, OPERATIONS,
                    value -> Text.translatable("nbtmanager.operation." + value));
            int slotLeft = operationLeft + OPERATION_BUTTON_WIDTH + GAP;
            cycleButton(slotLeft, secondLine, SLOT_BUTTON_WIDTH, () -> draft.slot, value -> draft.slot = value,
                    SLOTS.size(), value -> Text.literal(SLOTS.get(value)));
            int idLeft = slotLeft + SLOT_BUTTON_WIDTH + GAP;
            textField(idLeft, secondLine, left() + contentWidth() - idLeft, draft.id, ID_LENGTH, value -> {
                draft.id = value;
                screen.onChanged(false);
            });
        });
    }

    /** Opens the attribute picker for {@code draft}; attributes of the other modifiers are marked as used. */
    private void pick(Draft draft) {
        Set<Identifier> used = new HashSet<>();
        for (Draft other : drafts) {
            Identifier id = RegistryIds.parse(other.attribute);
            if (other != draft && id != null) {
                used.add(id);
            }
        }
        screen.openPicker(Text.translatable("nbtmanager.picker.attribute"), RegistryIds.attributeChoices(), used,
                id -> {
                    draft.attribute = id.toString();
                    screen.onChanged(false);
                });
    }

    private void cycleButton(int buttonLeft, int rowTop, int buttonWidth, IntSupplier current,
            IntConsumer setter, int count, IntFunction<Text> names) {
        ButtonWidget[] holder = new ButtonWidget[1];
        holder[0] = button(buttonLeft, rowTop, buttonWidth, names.apply(current.getAsInt()), () -> {
            setter.accept((current.getAsInt() + 1) % count);
            holder[0].setMessage(names.apply(current.getAsInt()));
            screen.onChanged(false);
        });
    }

    private static void markAttribute(TextFieldWidget field, String text) {
        Identifier id = RegistryIds.parse(text);
        markValid(field, id != null && RegistryIds.hasAttribute(id));
    }

    private String freshId() {
        Set<String> used = new HashSet<>();
        for (Draft draft : drafts) {
            used.add(normalizeId(draft.id));
        }
        int counter = 1;
        while (used.contains(ID_PREFIX + counter)) {
            counter++;
        }
        return ID_PREFIX + counter;
    }
}

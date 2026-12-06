package net.dvmn2.nbtmanager.client.gui.tab;

import net.dvmn2.nbtmanager.client.gui.EditorScreen;
import net.dvmn2.nbtmanager.client.network.ItemData;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.NBTManagerProtocol;
import net.dvmn2.nbtmanager.client.network.Tab;
import net.dvmn2.nbtmanager.client.state.NBTManagerState;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Edits the persistent data entries (plugin-defined keys) stored on an item. */
public final class DataTab extends EditorTab {

    /** Characters a value field takes; the byte limit of the protocol is checked on top of it when saving. */
    private static final int VALUE_FIELD_LENGTH = NBTManagerProtocol.MAX_VALUE_BYTES;
    private static final String ERROR_VALUE_TOO_LONG = "nbtmanager.error.value_too_long";

    private static final List<String> TYPES = List.of("string", "int", "long", "double", "float", "short", "byte");
    private static final int TYPE_BUTTON_WIDTH = 64;
    private static final int KEY_SHARE_DIVISOR = 5;
    private static final int KEY_SHARE_NUMERATOR = 2;
    private static final int ROW_BUTTONS = 1;
    private static final int ADD_BUTTON_WIDTH = 140;
    private static final int TYPE_STRING = 0;
    private static final int TYPE_INT = 1;
    private static final int TYPE_LONG = 2;
    private static final int TYPE_DOUBLE = 3;
    private static final int TYPE_FLOAT = 4;
    private static final int TYPE_SHORT = 5;
    private static final int TYPE_BYTE = 6;
    private static final String DEFAULT_KEY = "nbtmanager:new_key";

    /** Mutable draft of one data entry row. */
    private static final class Draft {
        private String key;
        private int type;
        private String value;

        private Draft(String key, int type, String value) {
            this.key = key;
            this.type = type;
            this.value = value;
        }
    }

    private final List<Draft> drafts = new ArrayList<>();

    public DataTab(EditorScreen screen, ItemPayload source, NBTManagerState.Hello hello) {
        super(screen, source, hello);
        for (ItemData.DataEntry entry : source.data().data()) {
            drafts.add(new Draft(entry.key(), Math.max(0, Math.min(TYPES.size() - 1, entry.type())), entry.value()));
        }
    }

    @Override
    public Tab tab() {
        return Tab.DATA;
    }

    @Override
    protected List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        for (Draft draft : drafts) {
            rows.add(entryRow(draft));
        }
        rows.add(new Row(CONTROL_HEIGHT, rowTop -> {
            ButtonWidget add = button(left(), rowTop, ADD_BUTTON_WIDTH,
                    Text.translatable("nbtmanager.button.add_entry"), () -> {
                        drafts.add(new Draft(DEFAULT_KEY, TYPE_STRING, ""));
                        rebuildAtEnd();
                        screen.onChanged(false);
                    });
            add.active = drafts.size() < NBTManagerProtocol.MAX_ENTRIES;
        }));
        return rows;
    }

    @Override
    public ItemData merge(ItemData base) {
        List<ItemData.DataEntry> entries = new ArrayList<>(drafts.size());
        for (Draft draft : drafts) {
            entries.add(new ItemData.DataEntry(normalizeId(draft.key), draft.type, draft.value));
        }
        return base.withData(List.copyOf(entries));
    }

    @Override
    public @Nullable String validate() {
        Set<String> seen = new HashSet<>();
        for (Draft draft : drafts) {
            Identifier key = Identifier.tryParse(draft.key.trim());
            if (key == null) {
                return ERROR_ID;
            }
            if (!seen.add(key.toString())) {
                return ERROR_DUPLICATE;
            }
            if (draft.value.getBytes(StandardCharsets.UTF_8).length > NBTManagerProtocol.MAX_VALUE_BYTES) {
                return ERROR_VALUE_TOO_LONG;
            }
            if (!isValidValue(draft.type, draft.value)) {
                return ERROR_NUMBER;
            }
        }
        return null;
    }

    private Row entryRow(Draft draft) {
        return new Row(CONTROL_HEIGHT, rowTop -> {
            int remaining = contentWidth() - TYPE_BUTTON_WIDTH - ROW_BUTTONS * SMALL_BUTTON - 3 * GAP;
            int keyWidth = remaining * KEY_SHARE_NUMERATOR / KEY_SHARE_DIVISOR;
            int valueWidth = remaining - keyWidth;
            textField(left(), rowTop, keyWidth, draft.key, ID_LENGTH, value -> {
                draft.key = value;
                screen.onChanged(false);
            });
            int typeLeft = left() + keyWidth + GAP;
            ButtonWidget[] holder = new ButtonWidget[1];
            holder[0] = button(typeLeft, rowTop, TYPE_BUTTON_WIDTH, Text.literal(TYPES.get(draft.type)), () -> {
                draft.type = (draft.type + 1) % TYPES.size();
                holder[0].setMessage(Text.literal(TYPES.get(draft.type)));
                screen.onChanged(false);
            });
            int valueLeft = typeLeft + TYPE_BUTTON_WIDTH + GAP;
            textField(valueLeft, rowTop, valueWidth, draft.value, VALUE_FIELD_LENGTH, value -> {
                draft.value = value;
                screen.onChanged(false);
            });
            button(valueLeft + valueWidth + GAP, rowTop, SMALL_BUTTON, Text.literal("X"), () -> {
                drafts.remove(draft);
                rebuild();
                screen.onChanged(false);
            });
        });
    }

    private static boolean isValidValue(int type, String value) {
        String text = value.trim();
        try {
            switch (type) {
                case TYPE_INT -> Integer.parseInt(text);
                case TYPE_LONG -> Long.parseLong(text);
                case TYPE_DOUBLE -> Double.parseDouble(text);
                case TYPE_FLOAT -> Float.parseFloat(text);
                case TYPE_SHORT -> Short.parseShort(text);
                case TYPE_BYTE -> Byte.parseByte(text);
                default -> {
                    // Strings accept any text.
                }
            }
            return true;
        } catch (NumberFormatException ex) {
            // Reported to the player through the validation error.
            return false;
        }
    }
}

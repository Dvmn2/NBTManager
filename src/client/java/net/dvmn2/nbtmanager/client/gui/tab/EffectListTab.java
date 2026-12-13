package net.dvmn2.nbtmanager.client.gui.tab;

import net.dvmn2.nbtmanager.client.gui.EditorScreen;
import net.dvmn2.nbtmanager.client.gui.RegistryIds;
import net.dvmn2.nbtmanager.client.network.EffectEntry;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.NBTManagerProtocol;
import net.dvmn2.nbtmanager.client.state.NBTManagerState;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * A tab with lists of potion effects: shared rows for the editors of potions, suspicious stew and food effects.
 * Client thread only.
 */
abstract class EffectListTab extends EditorTab {

    private static final int DURATION_FIELD_WIDTH = 64;
    private static final int AMPLIFIER_FIELD_WIDTH = 36;
    private static final int DURATION_FIELD_LENGTH = 10;
    private static final int AMPLIFIER_FIELD_LENGTH = 3;
    private static final int MAX_AMPLIFIER = 255;
    private static final int MIN_FINITE_DURATION = 1;
    private static final int FLAG_BUTTONS = 3;
    private static final int ADD_BUTTON_WIDTH = 140;
    private static final String PICKER_LABEL = "...";
    private static final Pattern DURATION = Pattern.compile("-?\\d{0,10}");
    private static final Pattern DIGITS = Pattern.compile("\\d{0,3}");

    protected EffectListTab(EditorScreen screen, ItemPayload source, NBTManagerState.Hello hello) {
        super(screen, source, hello);
    }

    /**
     * Returns the rows of an effect list: the effects and a button that adds one.
     *
     * @param list the drafts to edit
     * @param stew true when only the type and the duration are stored, so no amplifier or flags are shown
     */
    protected final List<Row> effectRows(List<EffectDraft> list, boolean stew) {
        List<Row> rows = new ArrayList<>();
        for (EffectDraft draft : list) {
            rows.add(effectRow(list, draft, stew));
            if (!stew) {
                rows.add(flagRow(draft));
            }
        }
        rows.add(new Row(CONTROL_HEIGHT, rowTop -> {
            ButtonWidget add = button(left(), rowTop, ADD_BUTTON_WIDTH,
                    Text.translatable("nbtmanager.button.add_effect"), () -> {
                        list.add(EffectDraft.blank());
                        rebuildAtEnd();
                        screen.onChanged(false);
                    });
            add.active = list.size() < NBTManagerProtocol.MAX_EFFECTS;
        }));
        return rows;
    }

    private Row effectRow(List<EffectDraft> list, EffectDraft draft, boolean stew) {
        return new Row(CONTROL_HEIGHT, rowTop -> {
            int amplifierWidth = stew ? 0 : AMPLIFIER_FIELD_WIDTH + GAP;
            int keyWidth = contentWidth() - 2 * (SMALL_BUTTON + GAP) - DURATION_FIELD_WIDTH - GAP - amplifierWidth;
            TextFieldWidget key = textField(left(), rowTop, keyWidth, draft.type, ID_LENGTH, value -> {
                draft.type = value;
                screen.onChanged(false);
            });
            markValid(key, isIdOrBlank(draft.type) && !draft.type.isBlank());
            int next = left() + keyWidth + GAP;
            button(next, rowTop, SMALL_BUTTON, Text.literal(PICKER_LABEL), () ->
                    screen.openPicker(Text.translatable("nbtmanager.picker.effect"), RegistryIds.effectChoices(),
                            Set.of(), id -> {
                                draft.type = id.toString();
                                screen.onChanged(false);
                            }));
            next += SMALL_BUTTON + GAP;
            TextFieldWidget duration = textField(next, rowTop, DURATION_FIELD_WIDTH, draft.duration,
                    DURATION_FIELD_LENGTH, value -> {
                        draft.duration = value;
                        screen.onChanged(false);
                    });
            duration.setTextPredicate(text -> DURATION.matcher(text).matches());
            next += DURATION_FIELD_WIDTH + GAP;
            if (!stew) {
                TextFieldWidget amplifier = textField(next, rowTop, AMPLIFIER_FIELD_WIDTH, draft.amplifier,
                        AMPLIFIER_FIELD_LENGTH, value -> {
                            draft.amplifier = value;
                            screen.onChanged(false);
                        });
                amplifier.setTextPredicate(text -> DIGITS.matcher(text).matches());
                next += AMPLIFIER_FIELD_WIDTH + GAP;
            }
            button(next, rowTop, SMALL_BUTTON, Text.literal("X"), () -> {
                list.remove(draft);
                rebuild();
                screen.onChanged(false);
            });
        });
    }

    /** The row of the three effect flags: ambient, particles and icon. */
    private Row flagRow(EffectDraft draft) {
        return new Row(CONTROL_HEIGHT, rowTop -> {
            int buttonWidth = (contentWidth() - (FLAG_BUTTONS - 1) * GAP) / FLAG_BUTTONS;
            flagButton(left(), rowTop, buttonWidth, "ambient", () -> draft.ambient, value -> draft.ambient = value);
            flagButton(left() + buttonWidth + GAP, rowTop, buttonWidth, "particles", () -> draft.particles,
                    value -> draft.particles = value);
            flagButton(left() + 2 * (buttonWidth + GAP), rowTop, buttonWidth, "icon", () -> draft.icon,
                    value -> draft.icon = value);
        });
    }

    private void flagButton(int buttonLeft, int rowTop, int buttonWidth, String name,
            BooleanSupplier current, Consumer<Boolean> setter) {
        ButtonWidget[] holder = new ButtonWidget[1];
        holder[0] = button(buttonLeft, rowTop, buttonWidth, flagText(name, current.getAsBoolean()), () -> {
            setter.accept(!current.getAsBoolean());
            holder[0].setMessage(flagText(name, current.getAsBoolean()));
            screen.onChanged(false);
        });
    }

    private static Text flagText(String name, boolean on) {
        return Text.translatable("nbtmanager.effect." + name).append(Text.literal(": "))
                .append(Text.translatable(on ? "nbtmanager.toggle.on" : "nbtmanager.toggle.off"));
    }

    // ---------- Merging and validation ----------

    /** Converts the drafts; text that is not a number keeps the value of the matching original effect. */
    protected static List<EffectEntry> effectEntries(List<EffectDraft> drafts, List<EffectEntry> originals,
            boolean stew) {
        List<EffectEntry> entries = new ArrayList<>(drafts.size());
        for (int i = 0; i < drafts.size(); i++) {
            EffectDraft draft = drafts.get(i);
            EffectEntry fallback = i < originals.size() ? originals.get(i) : null;
            int duration = parseInt(draft.duration, fallback == null ? MIN_FINITE_DURATION : fallback.duration());
            if (stew) {
                entries.add(EffectEntry.stew(idOrEmpty(draft.type), duration));
                continue;
            }
            int amplifier = parseInt(draft.amplifier, fallback == null ? 0 : fallback.amplifier());
            entries.add(new EffectEntry(idOrEmpty(draft.type), duration, amplifier, draft.ambient, draft.particles,
                    draft.icon));
        }
        return List.copyOf(entries);
    }

    /** Returns the translation key of the first problem in the drafts, or null when they are valid. */
    protected static @Nullable String validateEffects(List<EffectDraft> drafts, boolean stew) {
        for (EffectDraft draft : drafts) {
            if (draft.type.isBlank() || !isIdOrBlank(draft.type)) {
                return ERROR_ID;
            }
            Integer duration = parseIntOrNull(draft.duration);
            boolean infinite = !stew && duration != null && duration == EffectEntry.INFINITE;
            if (duration == null || (!infinite && duration < MIN_FINITE_DURATION)) {
                return ERROR_NUMBER;
            }
            Integer amplifier = stew ? Integer.valueOf(0) : parseIntOrNull(draft.amplifier);
            if (amplifier == null || amplifier < 0 || amplifier > MAX_AMPLIFIER) {
                return ERROR_NUMBER;
            }
        }
        return null;
    }
}

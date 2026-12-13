package net.dvmn2.nbtmanager.client.gui.tab;

import net.dvmn2.nbtmanager.client.gui.EditorScreen;
import net.dvmn2.nbtmanager.client.gui.RegistryIds;
import net.dvmn2.nbtmanager.client.network.ComponentMode;
import net.dvmn2.nbtmanager.client.network.EquipmentData;
import net.dvmn2.nbtmanager.client.network.ItemData;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.NBTManagerProtocol;
import net.dvmn2.nbtmanager.client.network.Tab;
import net.dvmn2.nbtmanager.client.state.NBTManagerState;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Edits the equippable component: where the item is worn, with which sound and model, and by whom. */
public final class EquipmentTab extends EditorTab {

    private static final List<String> SLOTS = List.of("head", "chest", "legs", "feet", "body", "saddle", "hand",
            "off_hand");
    private static final String LIST_SEPARATOR = ",";
    private static final String PICKER_LABEL = "...";

    private final EquipmentData original;
    private ComponentMode mode;
    private int slot;
    private String equipSound;
    private String assetId;
    private String cameraOverlay;
    private boolean restrictEntities;
    private String entities;
    private boolean dispensable;
    private boolean swappable;
    private boolean damageOnHurt;
    private boolean equipOnInteract;
    private boolean canBeSheared;
    private String shearSound;

    public EquipmentTab(EditorScreen screen, ItemPayload source, NBTManagerState.Hello hello) {
        super(screen, source, hello);
        original = source.data().equipment();
        mode = original.mode();
        slot = Math.max(0, SLOTS.indexOf(original.slot()));
        equipSound = original.equipSound();
        assetId = original.assetId();
        cameraOverlay = original.cameraOverlay();
        restrictEntities = original.allowedEntities() != null;
        entities = original.allowedEntities() == null ? "" : String.join(LIST_SEPARATOR, original.allowedEntities());
        dispensable = original.dispensable();
        swappable = original.swappable();
        damageOnHurt = original.damageOnHurt();
        equipOnInteract = original.equipOnInteract();
        canBeSheared = original.canBeSheared();
        shearSound = original.shearSound();
    }

    @Override
    public Tab tab() {
        return Tab.EQUIPMENT;
    }

    @Override
    protected List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        rows.add(modeRow(Text.translatable("nbtmanager.equipment.mode"), () -> mode, value -> mode = value));
        if (mode != ComponentMode.CUSTOM) {
            return rows;
        }
        rows.add(cycleRow(Text.translatable("nbtmanager.equipment.slot"), () -> slot, value -> slot = value,
                SLOTS.size(), value -> Text.translatable("nbtmanager.slot." + SLOTS.get(value))));
        rows.add(keyRow(Text.translatable("nbtmanager.equipment.equip_sound"), equipSound,
                value -> equipSound = value, RegistryIds::soundChoices,
                Text.translatable("nbtmanager.picker.sound")));
        rows.add(textRow(Text.translatable("nbtmanager.equipment.asset_id"), assetId, ID_LENGTH, null, 0,
                value -> assetId = value, false));
        rows.add(textRow(Text.translatable("nbtmanager.equipment.camera_overlay"), cameraOverlay, ID_LENGTH, null,
                0, value -> cameraOverlay = value, false));
        rows.add(toggleRow(Text.translatable("nbtmanager.equipment.restrict_entities"), () -> restrictEntities,
                value -> {
                    restrictEntities = value;
                    rebuild();
                }));
        if (restrictEntities) {
            rows.add(entitiesRow());
        }
        rows.add(toggleRow(Text.translatable("nbtmanager.equipment.dispensable"), () -> dispensable,
                value -> dispensable = value));
        rows.add(toggleRow(Text.translatable("nbtmanager.equipment.swappable"), () -> swappable,
                value -> swappable = value));
        rows.add(toggleRow(Text.translatable("nbtmanager.equipment.damage_on_hurt"), () -> damageOnHurt,
                value -> damageOnHurt = value));
        rows.add(toggleRow(Text.translatable("nbtmanager.equipment.equip_on_interact"), () -> equipOnInteract,
                value -> equipOnInteract = value));
        rows.add(toggleRow(Text.translatable("nbtmanager.equipment.can_be_sheared"), () -> canBeSheared,
                value -> canBeSheared = value));
        rows.add(keyRow(Text.translatable("nbtmanager.equipment.shear_sound"), shearSound,
                value -> shearSound = value, RegistryIds::soundChoices,
                Text.translatable("nbtmanager.picker.sound")));
        return rows;
    }

    /** The list of entity types that may wear the item, with a picker that appends one. */
    private Row entitiesRow() {
        return new Row(CONTROL_HEIGHT, rowTop -> {
            label(left(), rowTop, Text.translatable("nbtmanager.equipment.entities"));
            int fieldWidth = contentWidth() - LABEL_WIDTH - SMALL_BUTTON - GAP;
            TextFieldWidget field = textField(left() + LABEL_WIDTH, rowTop, fieldWidth, entities,
                    NBTManagerProtocol.MAX_ENTRIES * ID_LENGTH, value -> {
                        entities = value;
                        screen.onChanged(false);
                    });
            markValid(field, entityList() != null);
            button(left() + LABEL_WIDTH + fieldWidth + GAP, rowTop, SMALL_BUTTON, Text.literal(PICKER_LABEL), () ->
                    screen.openPicker(Text.translatable("nbtmanager.picker.entity"),
                            RegistryIds.entityTypeChoices(), Set.of(), id -> {
                                entities = entities.isBlank() ? id.toString()
                                        : entities.trim() + LIST_SEPARATOR + id;
                                screen.onChanged(false);
                            }));
        });
    }

    @Override
    public ItemData merge(ItemData base) {
        List<String> list = entityList();
        return base.withEquipment(new EquipmentData(
                mode,
                SLOTS.get(slot),
                idOrEmpty(equipSound),
                idOrEmpty(assetId),
                idOrEmpty(cameraOverlay),
                restrictEntities ? (list == null ? original.allowedEntities() : list) : null,
                dispensable,
                swappable,
                damageOnHurt,
                equipOnInteract,
                canBeSheared,
                idOrEmpty(shearSound)));
    }

    @Override
    public @Nullable String validate() {
        if (mode != ComponentMode.CUSTOM) {
            return null;
        }
        if (!isIdOrBlank(equipSound) || !isIdOrBlank(assetId) || !isIdOrBlank(cameraOverlay)
                || !isIdOrBlank(shearSound)) {
            return ERROR_ID;
        }
        if (restrictEntities) {
            List<String> list = entityList();
            if (list == null) {
                return ERROR_LIST;
            }
            if (list.size() > NBTManagerProtocol.MAX_ENTRIES) {
                return ERROR_LIST;
            }
        }
        return null;
    }

    /** Returns the entity keys of the list field, or null when an entry is not an identifier. */
    private @Nullable List<String> entityList() {
        List<String> keys = new ArrayList<>();
        if (entities.isBlank()) {
            return keys;
        }
        for (String part : entities.split(LIST_SEPARATOR, -1)) {
            String trimmed = part.trim();
            if (trimmed.isEmpty() || !isIdOrBlank(trimmed)) {
                return null;
            }
            keys.add(normalizeId(trimmed));
        }
        return List.copyOf(keys);
    }
}

package net.dvmn2.nbtmanager.client.gui.tab;

import net.dvmn2.nbtmanager.client.gui.EditorScreen;
import net.dvmn2.nbtmanager.client.network.ItemData;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.MaterialData;
import net.dvmn2.nbtmanager.client.network.Tab;
import net.dvmn2.nbtmanager.client.state.NBTManagerState;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Changes the material of a tool or an armor piece. The server lists the item types the item can become, so this
 * tab holds no table of its own: it shows one button per listed type and marks the chosen one.
 */
public final class MaterialTab extends EditorTab {

    private static final String SELECTED_PREFIX = "> ";

    private String selected;

    public MaterialTab(EditorScreen screen, ItemPayload source, NBTManagerState.Hello hello) {
        super(screen, source, hello);
        selected = source.data().material().material();
    }

    @Override
    public Tab tab() {
        return Tab.MATERIAL;
    }

    @Override
    protected List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        rows.add(headingRow(Text.translatable("nbtmanager.material.heading")));
        for (String option : source.data().material().options()) {
            rows.add(optionRow(option));
        }
        return rows;
    }

    @Override
    public ItemData merge(ItemData base) {
        return base.withMaterial(new MaterialData(selected, base.material().options()));
    }

    private Row optionRow(String option) {
        return new Row(CONTROL_HEIGHT, rowTop -> {
            boolean chosen = option.equals(selected);
            Text name = itemName(option);
            Text caption = chosen ? Text.literal(SELECTED_PREFIX).append(name) : name;
            ButtonWidget button = button(left(), rowTop, contentWidth(), caption, () -> {
                selected = option;
                rebuild();
                screen.onChanged(false);
            });
            button.active = !chosen;
        });
    }

    /** Returns the translated name of an item; an item this client does not know is shown under its id. */
    private static Text itemName(String key) {
        Identifier id = Identifier.tryParse(key);
        if (id == null || !Registries.ITEM.containsId(id)) {
            return Text.literal(key);
        }
        return Registries.ITEM.get(id).getName();
    }
}

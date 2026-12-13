package net.dvmn2.nbtmanager.client.gui.tab;

import net.dvmn2.nbtmanager.client.gui.EditorScreen;
import net.dvmn2.nbtmanager.client.network.ItemData;
import net.dvmn2.nbtmanager.client.network.ItemPayload;
import net.dvmn2.nbtmanager.client.network.Tab;
import net.dvmn2.nbtmanager.client.state.NBTManagerState;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Edits which parts of the item tooltip are hidden. */
public final class TooltipTab extends EditorTab {

    private static final String FLAG_KEY_PREFIX = "nbtmanager.flag.";

    private final Set<String> enabled;
    private boolean hideTooltip;
    private String style;

    public TooltipTab(EditorScreen screen, ItemPayload source, NBTManagerState.Hello hello) {
        super(screen, source, hello);
        hideTooltip = source.data().tooltip().hideTooltip();
        style = source.data().tooltip().style();
        enabled = new HashSet<>(source.data().tooltip().flags());
    }

    @Override
    public Tab tab() {
        return Tab.TOOLTIP;
    }

    @Override
    protected List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        rows.add(toggleRow(Text.translatable("nbtmanager.tooltip.hide_all"), () -> hideTooltip,
                value -> hideTooltip = value));
        rows.add(textRow(Text.translatable("nbtmanager.tooltip.style"), style, ID_LENGTH, null, 0,
                value -> style = value, false));
        for (String flag : source.allFlags()) {
            rows.add(toggleRow(flagName(flag), () -> enabled.contains(flag), value -> {
                if (value) {
                    enabled.add(flag);
                } else {
                    enabled.remove(flag);
                }
            }));
        }
        return rows;
    }

    @Override
    public ItemData merge(ItemData base) {
        List<String> flags = new ArrayList<>();
        for (String flag : source.allFlags()) {
            if (enabled.contains(flag)) {
                flags.add(flag);
            }
        }
        for (String flag : base.tooltip().flags()) {
            if (!source.allFlags().contains(flag) && enabled.contains(flag)) {
                flags.add(flag);
            }
        }
        return base.withTooltip(new ItemData.Tooltip(hideTooltip, List.copyOf(flags), idOrEmpty(style)));
    }

    @Override
    public @Nullable String validate() {
        return isIdOrBlank(style) ? null : ERROR_ID;
    }

    /** Translates a flag name; a flag the mod has no translation for is shown under its own name. */
    private static Text flagName(String flag) {
        return Text.translatableWithFallback(FLAG_KEY_PREFIX + flag.toLowerCase(Locale.ROOT), flag);
    }
}

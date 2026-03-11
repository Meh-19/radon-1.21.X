package net.meh.radon.item;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModItems {

    public static final Item TOWN_SCROLL = Registry.register(
            Registries.ITEM,
            Identifier.of("radon", "town_scroll"),
            new TownScrollItem(new Item.Settings().maxCount(1))
    );

    /**
     * Call from Radon.onInitialize() to trigger static field registration
     * and add the scroll to the Tools creative tab.
     */
    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries ->
                entries.add(TOWN_SCROLL));
    }

    private ModItems() {}
}

package net.yg.displaywire.registry;

import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.yg.displaywire.DisplayWireMod;
import net.yg.displaywire.items.CableCutterItem;
import net.yg.displaywire.items.DataCableItem;
import net.yg.displaywire.items.DisplayWrenchItem;

public final class DWItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DisplayWireMod.MOD_ID);

    public static final DeferredItem<DataCableItem> DATA_CABLE = ITEMS.register(
        "data_cable",
        () -> new DataCableItem(new Item.Properties())
    );

    public static final DeferredItem<CableCutterItem> CABLE_CUTTER = ITEMS.register(
        "cable_cutter",
        () -> new CableCutterItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredItem<DisplayWrenchItem> DISPLAY_WRENCH = ITEMS.register(
        "display_wrench",
        () -> new DisplayWrenchItem(new Item.Properties())
    );

    private DWItems() {
    }

    public static void register(final IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}

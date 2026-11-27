package net.yg.displaywire.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.yg.displaywire.DisplayWireMod;

public final class DWCreativeTabs {
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(
        Registries.CREATIVE_MODE_TAB,
        DisplayWireMod.MOD_ID
    );

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> BASE = TABS.register(
        "base",
        () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.displaywire"))
            .icon(() -> DWItems.DATA_CABLE.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(DWItems.DATA_CABLE.get());
                output.accept(DWItems.CABLE_CUTTER.get());
                output.accept(DWItems.DISPLAY_WRENCH.get());
            })
            .build()
    );

    private DWCreativeTabs() {
    }

    public static void register(final IEventBus modEventBus) {
        TABS.register(modEventBus);
    }
}

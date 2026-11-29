package net.yg.displaywire;

import net.neoforged.bus.api.IEventBus;
import net.yg.displaywire.network.CablePackets;
import net.yg.displaywire.registry.DWBlocks;
import net.yg.displaywire.registry.DWCreativeTabs;
import net.yg.displaywire.registry.DWItems;

/**
 * 注册集中入口。
 *
 * <p>本模组没有方块与方块实体：线缆直接连「数据源方块」和「Create 显示方块」。
 */
public final class DWBootstrap {
    private DWBootstrap() {
    }

    public static void register(final IEventBus modEventBus) {
        // 旧存档兼容的占位方块必须先于物品注册（BlockItem 的 supplier 会在注册时取方块实例）
        DWBlocks.register(modEventBus);
        DWItems.register(modEventBus);
        DWCreativeTabs.register(modEventBus);
        modEventBus.addListener(CablePackets::register);
    }
}

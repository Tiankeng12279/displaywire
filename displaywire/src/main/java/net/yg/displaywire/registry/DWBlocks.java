package net.yg.displaywire.registry;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.yg.displaywire.DisplayWireMod;

/**
 * 旧存档兼容用的占位方块。
 *
 * <p><b>不是功能方块</b>：早期开发版本注册过 {@code displaywire:display_connector}，
 * 老存档的区块里可能还留着这个方块 ID。缺少注册时区块读取会报 unknown block，
 * 因此这里把它注册回来——无功能、无配方、无掉落表、不进创造栏，玩家无法获得。
 *
 * <p>注意：只有 blockstate / model / texture 资源而没有注册，是不起作用的；
 * 存档解析走的是注册表，不走资源。同理，老存档里若还有这个 ID 的<b>物品</b>，
 * 也需要一个同名 {@link BlockItem} 兜住，否则会报 unknown item。
 */
public final class DWBlocks {
    public static final DeferredRegister.Blocks BLOCKS =
        DeferredRegister.createBlocks(DisplayWireMod.MOD_ID);

    public static final DeferredBlock<Block> DISPLAY_CONNECTOR = BLOCKS.register(
        "display_connector",
        () -> new Block(BlockBehaviour.Properties.of()
            .strength(0.5F)
            .noLootTable())
    );

    /**
     * 与方块同名的占位物品，只为兜住老存档里可能存在的该 ID 物品。
     *
     * <p>用 {@code registerSimpleBlockItem}（与参考工程 drivebywire 的写法一致），
     * 不在这里手动 {@code new BlockItem(DISPLAY_CONNECTOR.get(), ...)}：注册期提前取
     * DeferredBlock 实例是不必要的耦合，helper 内部会处理好。
     */
    public static final DeferredItem<BlockItem> DISPLAY_CONNECTOR_ITEM =
        DWItems.ITEMS.registerSimpleBlockItem("display_connector", DISPLAY_CONNECTOR);

    private DWBlocks() {
    }

    public static void register(final IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
    }
}

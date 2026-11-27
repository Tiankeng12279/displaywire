package net.yg.displaywire.compat.create;

import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

/**
 * 「影子显示链接器」：一个不进入世界的 {@link DisplayLinkBlockEntity}。
 *
 * <p>Create 的写入链路是：
 * <pre>
 * DisplayLinkBlockEntity#updateGatheredData()
 *   → new DisplayLinkContext(level, this)
 *   → activeSource.transferData(context, activeTarget, targetLine)
 *        ├─ DisplayBoardTarget#acceptFlapText(...)   // 翻牌显示器走这条
 *        └─ DisplayTarget#acceptText(...)            // 其它 DisplayTarget 走这条
 * </pre>
 * 而 {@code DisplayLinkContext} 的源/目标坐标全部委托给本类的
 * {@code getSourcePosition()} / {@code getTargetPosition()}。这两个方法都是 public 且非 final，
 * 所以覆写之后，任意 {@code DisplayTarget} 都会认为「有一个显示链接器在驱动它」——
 * 这就是本模组取代 Create「显示链接器」方块的原理。
 *
 * <p>方块状态用 Create 自己的 {@code display_link} 默认状态，
 * 以免内部任何读取 {@code DisplayLinkBlock.FACING} 的路径因为我们的方块状态而抛异常。
 */
public final class PhantomDisplayLink extends DisplayLinkBlockEntity {
    private BlockPos sourcePosition = BlockPos.ZERO;
    private BlockPos targetPosition = BlockPos.ZERO;
    private CompoundTag sourceConfig = new CompoundTag();

    public PhantomDisplayLink(final Level level, final BlockPos pos) {
        super(
            AllBlockEntityTypes.DISPLAY_LINK.get(),
            pos,
            AllBlocks.DISPLAY_LINK.get().defaultBlockState()
        );
        // 让 level() / isLoaded(...) 等内部调用可用；实体本身不进入世界
        this.setLevel(level);
    }

    public void bind(final BlockPos source, final BlockPos target) {
        this.sourcePosition = source;
        this.targetPosition = target;
    }

    /**
     * 刻意留空。
     *
     * <p>Create 的 {@code SmartBlockEntity} 构造器会回调 {@code addBehaviours(...)}，
     * 而 {@code DisplayLinkBlockEntity} 的默认实现会注册 ComputerCraft 行为、
     * 工厂面板支持与成就 —— 这些在构造期需要 {@code level}（此刻尚未赋值）会直接 NPE。
     * 影子实体不进世界、也不 tick，这些行为一个都不需要。
     */
    @Override
    public void addBehaviours(final List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public BlockPos getSourcePosition() {
        return sourcePosition;
    }

    @Override
    public BlockPos getTargetPosition() {
        return targetPosition;
    }

    @Override
    public CompoundTag getSourceConfig() {
        return sourceConfig;
    }

    @Override
    public void setSourceConfig(final CompoundTag config) {
        this.sourceConfig = config == null ? new CompoundTag() : config;
    }
}

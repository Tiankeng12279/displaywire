package net.yg.displaywire.api.field;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.yg.displaywire.api.field.provider.KineticFieldProvider;
import net.yg.displaywire.cable.ChannelPayload;

/**
 * 内置字段 provider 的注册表与采样入口。
 *
 * <p>当前已实现：{@code id} / {@code name} / {@code redstone} / {@code count} /
 * {@code energy} / {@code fluid}，以及方块实体自定义的 {@code custom0..3}。
 * 未实现（例如旧版 Forge Energy、Create 转速应力、sable 子层坐标）不会出现在通道上。
 */
public final class BlockFieldProviders {
    public static final FieldKey ID = new FieldKey("id", "displaywire.field.id");
    public static final FieldKey NAME = new FieldKey("name", "displaywire.field.name");
    public static final FieldKey REDSTONE = new FieldKey("redstone", "displaywire.field.redstone");
    public static final FieldKey COUNT = new FieldKey("count", "displaywire.field.count");
    public static final FieldKey ENERGY = new FieldKey("energy", "displaywire.field.energy");
    public static final FieldKey FLUID = new FieldKey("fluid", "displaywire.field.fluid");

    /** 通道展示顺序（显示连接器按此顺序生成行）。 */
    public static final List<String> CHANNEL_ORDER = List.of(
        "id", "name", "count", "energy", "fluid", "redstone", "speed", "custom0", "custom1", "custom2", "custom3"
    );

    private static final List<BlockFieldProvider> PROVIDERS = new ArrayList<>();

    static {
        register(new IdentityProvider());
        register(new NameProvider());
        register(new RedstoneProvider());
        register(new KineticFieldProvider());
        register(new ContainerCountProvider());
        register(new EnergyProvider());
        register(new FluidProvider());
    }

    private BlockFieldProviders() {
    }

    public static void register(final BlockFieldProvider provider) {
        PROVIDERS.add(provider);
    }

    /** 采样一次（无朝向概念：线缆直连时不知道该看哪一面）。 */
    public static Map<String, ChannelPayload> sample(final Level level, final BlockPos pos) {
        return sample(level, pos, null);
    }

    /** 采样一次，返回「通道名 → 值」。 */
    public static Map<String, ChannelPayload> sample(
        final Level level,
        final BlockPos pos,
        final Direction face
    ) {
        final Map<String, ChannelPayload> out = new LinkedHashMap<>();
        final BlockFieldProvider.Fields sink = new BlockFieldProvider.Fields() {
            @Override
            public void put(final FieldKey key, final ChannelPayload payload) {
                put(key.channel(), payload);
            }

            @Override
            public void put(final String channel, final ChannelPayload payload) {
                if (channel != null && payload != null) {
                    out.put(channel, payload);
                }
            }
        };
        for (final BlockFieldProvider provider : PROVIDERS) {
            try {
                if (provider.supports(level, pos, face)) {
                    provider.read(level, pos, face, sink);
                }
            } catch (final RuntimeException ignored) {
                // 单个 provider 失败不应影响其它字段
            }
        }

        // 方块实体自定义字段（custom0-3 等）
        if (level.getBlockEntity(pos) instanceof final CustomFieldProvider custom) {
            try {
                final Map<String, ChannelPayload> fields = custom.displayWireFields();
                if (fields != null) {
                    fields.forEach(sink::put);
                }
            } catch (final RuntimeException ignored) {
                // 自定义字段读取失败不影响内置字段
            }
        }
        return out;
    }

    // ------------------------------------------------------------ 内置实现

    private static final class IdentityProvider implements BlockFieldProvider {
        @Override
        public boolean supports(final Level level, final BlockPos pos, final Direction face) {
            return true;
        }

        @Override
        public void read(final Level level, final BlockPos pos, final Direction face, final Fields out) {
            final BlockState state = level.getBlockState(pos);
            out.put(ID, ChannelPayload.text(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString()));
        }
    }

    private static final class NameProvider implements BlockFieldProvider {
        @Override
        public boolean supports(final Level level, final BlockPos pos, final Direction face) {
            return true;
        }

        @Override
        public void read(final Level level, final BlockPos pos, final Direction face, final Fields out) {
            final BlockState state = level.getBlockState(pos);
            out.put(NAME, ChannelPayload.text(state.getBlock().getName().getString()));
        }
    }

    private static final class RedstoneProvider implements BlockFieldProvider {
        @Override
        public boolean supports(final Level level, final BlockPos pos, final Direction face) {
            return true;
        }

        @Override
        public void read(final Level level, final BlockPos pos, final Direction face, final Fields out) {
            out.put(REDSTONE, ChannelPayload.level(level.getBestNeighborSignal(pos)));
        }
    }

    private static final class ContainerCountProvider implements BlockFieldProvider {
        @Override
        public boolean supports(final Level level, final BlockPos pos, final Direction face) {
            return level.getBlockEntity(pos) instanceof Container;
        }

        @Override
        public void read(final Level level, final BlockPos pos, final Direction face, final Fields out) {
            if (!(level.getBlockEntity(pos) instanceof final Container container)) {
                return;
            }
            int total = 0;
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                final ItemStack stack = container.getItem(slot);
                if (!stack.isEmpty()) {
                    total += stack.getCount();
                }
            }
            out.put(COUNT, ChannelPayload.number(total));
        }
    }

    private static final class EnergyProvider implements BlockFieldProvider {
        @Override
        public boolean supports(final Level level, final BlockPos pos, final Direction face) {
            return level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, side(face)) != null;
        }

        @Override
        public void read(final Level level, final BlockPos pos, final Direction face, final Fields out) {
            final IEnergyStorage storage = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, side(face));
            if (storage == null) {
                return;
            }
            out.put(ENERGY, ChannelPayload.number(storage.getEnergyStored()));
        }
    }

    private static final class FluidProvider implements BlockFieldProvider {
        @Override
        public boolean supports(final Level level, final BlockPos pos, final Direction face) {
            return level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side(face)) != null;
        }

        @Override
        public void read(final Level level, final BlockPos pos, final Direction face, final Fields out) {
            final IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side(face));
            if (handler == null) {
                return;
            }
            long total = 0L;
            for (int tank = 0; tank < handler.getTanks(); tank++) {
                total += handler.getFluidInTank(tank).getAmount();
            }
            out.put(FLUID, ChannelPayload.number(total));
        }
    }

    /** face 为 null（线缆直连、没有朝向概念）时按「任意面」查询能力。 */
    private static Direction side(final Direction face) {
        return face == null ? null : face.getOpposite();
    }
}

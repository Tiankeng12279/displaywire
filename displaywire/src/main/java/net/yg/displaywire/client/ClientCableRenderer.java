package net.yg.displaywire.client;

import com.simibubi.create.api.behaviour.display.DisplayTarget;
import net.createmod.catnip.data.Pair;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.yg.displaywire.DisplayWireMod;
import net.yg.displaywire.cable.CableLink;

/**
 * 线缆可视化：用 Create 的 Outliner 在源与接收端之间画线。
 *
 * <p>选中显示方块时，框的是**整个多方块结构**（靠 {@code DisplayTarget#getMultiblockBounds}），
 * 和 Create 显示链接器选中目标时的表现一致——翻牌显示器拼成 2×2 时框住整块，辉光管排成一排也一样。
 */
@EventBusSubscriber(modid = DisplayWireMod.MOD_ID, value = Dist.CLIENT)
public final class ClientCableRenderer {
    private static final int WIRE_COLOR = 0x36E0D0;
    /** 按内容类别上色：Create 本体 / 航空学 / 本模组兜底字段 / 其它。 */
    private static final int COLOR_CREATE = 0xC8A24A;
    private static final int COLOR_AERO = 0x4AC8C8;
    private static final int COLOR_FALLBACK = 0xB0B0B0;
    private static final int COLOR_OTHER = 0x8BE39A;
    /** 绿：选中的那一块方块（与 Create 显示链接器一致）。 */
    private static final int SELECTED_BLOCK_COLOR = 0x8BE39A;
    /** 黄：整个多方块结构的范围。 */
    private static final int STRUCTURE_COLOR = 0xFFC24A;
    private static final float LINE_WIDTH = 0.04F;

    /** 本帧画出的线段（源端 → 目标端），供准星射线检测复用，保证位置一致。 */
    public record Segment(CableLink link, Vec3 from, Vec3 to) {
    }

    private static final java.util.List<Segment> SEGMENTS = new java.util.ArrayList<>();

    public static java.util.List<Segment> segments() {
        return SEGMENTS;
    }

    private ClientCableRenderer() {
    }

    /** 数据线缆与显示配置器都算“工具”，拿着它们才显示连线。 */
    private static boolean isCableOrWrench(final net.minecraft.world.item.Item item) {
        return item instanceof net.yg.displaywire.items.DataCableItem
            || item instanceof net.yg.displaywire.items.DisplayWrenchItem;
    }

    /** 手持数据线缆或显示配置器时才显示连线与描边（没拿工具不该一直有绿线）。 */
    private static boolean holdingCable() {
        final var player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        return isCableOrWrench(player.getMainHandItem().getItem())
            || isCableOrWrench(player.getOffhandItem().getItem());
    }

    @SubscribeEvent
    public static void onClientTick(final ClientTickEvent.Post event) {
        final Level level = Minecraft.getInstance().level;
        if (level == null || !holdingCable()) {
            return;
        }
        final boolean sable = net.neoforged.fml.ModList.get().isLoaded("sable");
        SEGMENTS.clear();
        int index = 0;
        for (final CableLink link : CableClientCache.links()) {
            // 子层方块要投影到玩家看到的世界坐标，否则线会画在 plot 虚空里
            final Vec3 start = sable
                ? SableRenderCompat.worldPoint(Vec3.atCenterOf(link.source()))
                : Vec3.atCenterOf(link.source());
            final AABB targetBox = displayBounds(level, link.sink());
            final Vec3 targetCenter = new Vec3(
                (targetBox.minX + targetBox.maxX) / 2.0D,
                (targetBox.minY + targetBox.maxY) / 2.0D,
                (targetBox.minZ + targetBox.maxZ) / 2.0D
            );
            final Vec3 end = sable ? SableRenderCompat.worldPoint(targetCenter) : targetCenter;

            final int color = colorFor(link.channel());
            final var entries = link.entries();
            final int entryCount = Math.max(1, entries.size());

            // 每个数据项画一条**独立的线**：起点在源端稍微散开，终点按该数据项占用的显示行错开，
            // 这样「几条线」直接对应「几份数据」，也能看出每条去的是哪一行
            for (int i = 0; i < entryCount; i++) {
                final double spread = 0.14D * (i - (entryCount - 1) / 2.0D);
                final int line = entries.isEmpty() ? i : entries.get(i).line();
                final double lineOffset = 0.16D * (line - 1.0D);
                final Vec3 from = start.add(0.0D, spread, 0.0D);
                final Vec3 to = end.add(0.0D, lineOffset, 0.0D);
                Outliner.getInstance()
                    .showLine(Pair.of("displaywire_cable", index * 8 + i), from, to)
                    .colored(color)
                    .lineWidth(LINE_WIDTH);
                SEGMENTS.add(new Segment(link, from, to));
            }

            // 源端图标已移除：改为「准星瞄准时显示来源与数量」（见 CableHudOverlay）

            index++;
        }

        // 选中方块：绿框 = 选中的那一块；黄框 = 整个多方块结构（翻牌/辉光管拼接时）
        final BlockPos selected = ClientCableHandler.selectedSource();
        if (selected != null) {
            Outliner.getInstance()
                .showAABB(Pair.of("displaywire_selected", selected),
                    project(level, selected, selfBounds(level, selected), sable))
                .colored(SELECTED_BLOCK_COLOR)
                .lineWidth(LINE_WIDTH + 0.01F);

            final AABB structure = structureBounds(level, selected);
            if (structure != null) {
                Outliner.getInstance()
                    .showAABB(Pair.of("displaywire_structure", selected),
                        project(level, selected, structure, sable))
                    .colored(STRUCTURE_COLOR)
                    .lineWidth(LINE_WIDTH);
            }
        }
    }

    /** 子层里的框也要投影到世界坐标。 */
    private static AABB project(final Level level, final BlockPos pos, final AABB local, final boolean sable) {
        return sable ? SableRenderCompat.worldBox(pos, local) : local;
    }

    /** 单块方块的形状边界（绿框用）。 */
    private static AABB selfBounds(final Level level, final BlockPos pos) {
        final var shape = level.getBlockState(pos).getShape(level, pos);
        return shape.isEmpty()
            ? AABB.unitCubeFromLowerCorner(Vec3.atLowerCornerOf(pos))
            : shape.bounds().move(pos);
    }

    /** 整个多方块结构的边界（黄框用）；不是显示方块时返回 null。 */
    /** 按显示内容 id 的命名空间上色，让不同来源的数据链一眼可辨。 */
    private static int colorFor(final String channel) {
        if (channel == null) {
            return COLOR_OTHER;
        }
        if (channel.startsWith("create:")) {
            return COLOR_CREATE;
        }
        if (channel.startsWith("simulated:") || channel.startsWith("aeronautics:")) {
            return COLOR_AERO;
        }
        if (channel.startsWith("displaywire:")) {
            return COLOR_FALLBACK;
        }
        return COLOR_OTHER;
    }


    private static AABB structureBounds(final Level level, final BlockPos pos) {
        try {
            final DisplayTarget target = DisplayTarget.get(level, pos);
            if (target != null) {
                return target.getMultiblockBounds(level, pos);
            }
        } catch (final Throwable ignored) {
            // 不是显示方块
        }
        return null;
    }

    /** 画线终点用：显示方块取整块中心，否则取方块自身。 */
    private static AABB displayBounds(final Level level, final BlockPos pos) {
        final AABB structure = structureBounds(level, pos);
        return structure != null ? structure : selfBounds(level, pos);
    }

    private static boolean isDisplayTarget(final Level level, final BlockPos pos) {
        try {
            return DisplayTarget.get(level, pos) != null;
        } catch (final Throwable throwable) {
            return false;
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(final LevelEvent.Unload event) {
        CableClientCache.clear();
    }
}

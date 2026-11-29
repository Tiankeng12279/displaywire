package net.yg.displaywire.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.yg.displaywire.DisplayWireMod;
import net.yg.displaywire.cable.CableEntry;
import net.yg.displaywire.cable.CableLink;

/**
 * 准星指向方块时的数据链提示。
 *
 * <p>看向**显示方块**：列出驱动它的来源方块图标 + 「N 条链 · M 项数据」。
 * 看向**源方块**：显示它的目标图标 + 条数。
 * 平时不显示任何东西（世界渲染里已不再画方块图标）。
 */
@EventBusSubscriber(modid = DisplayWireMod.MOD_ID, value = Dist.CLIENT)
public final class CableHudOverlay {
    private static final int BG = 0xB0000000;
    private static final int TEXT = 0xFFE8E8E8;
    private static final int TEXT_DIM = 0xFF9C9C9C;
    private static final int ICON = 16;
    private static final int PAD = 4;

    private CableHudOverlay() {
    }

    @SubscribeEvent
    public static void onRenderGui(final RenderGuiEvent.Post event) {
        final Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.options.hideGui) {
            return;
        }
        // 只有戴工程师护目镜时才显示详细信息；不戴只看得到连线（世界里的线条）
        try {
            if (!com.simibubi.create.content.equipment.goggles.GogglesItem
                .isWearingGoggles(minecraft.player)) {
                return;
            }
        } catch (final Throwable ignored) {
            return;
        }
        // 1) 先判准星是否贴着某根线（视线到线段的最近距离）
        final CableLink hovering = hoveredSegment(minecraft);

        final List<CableLink> atSink = new ArrayList<>();
        final List<CableLink> atSource = new ArrayList<>();
        if (hovering != null) {
            atSink.add(hovering);
        } else {
            if (!(minecraft.hitResult instanceof final BlockHitResult hit)) {
                return;
            }
            final BlockPos pos = hit.getBlockPos();
            for (final CableLink link : CableClientCache.links()) {
                if (link.sink().equals(pos)) {
                    atSink.add(link);
                } else if (link.source().equals(pos)) {
                    atSource.add(link);
                }
            }
        }
        if (atSink.isEmpty() && atSource.isEmpty()) {
            return;
        }

        // 看向显示方块：展示来源；看向源方块：展示去向
        final boolean lookingAtSink = !atSink.isEmpty();
        final List<CableLink> relevant = lookingAtSink ? atSink : atSource;
        int entryCount = 0;
        final List<ItemStack> icons = new ArrayList<>();
        for (final CableLink link : relevant) {
            entryCount += Math.max(1, link.entries().size());
            final ItemStack icon = iconOf(minecraft, lookingAtSink ? link.source() : link.sink());
            if (!icon.isEmpty() && icons.size() < 4) {
                icons.add(icon);
            }
        }

        final GuiGraphics g = event.getGuiGraphics();
        final int cx = minecraft.getWindow().getGuiScaledWidth() / 2;
        final int cy = minecraft.getWindow().getGuiScaledHeight() / 2;

        final Component line1 = lookingAtSink
            ? Component.translatable("displaywire.hud.sources", relevant.size(), entryCount)
            : Component.translatable("displaywire.hud.targets", relevant.size(), entryCount);
        final int textW = minecraft.font.width(line1);
        final int iconRowW = icons.isEmpty() ? 0 : icons.size() * (ICON + 2) - 2;
        final int contentW = Math.max(textW, iconRowW);
        final int boxW = contentW + PAD * 2;
        final int boxH = PAD * 2 + (icons.isEmpty() ? 9 : ICON + 3 + 9);

        // Create 的护目镜面板占准星右下，这里放到准星左下，避免被它盖住
        final int x = cx - 10 - boxW;
        final int y = cy + 8;
        g.fill(x, y, x + boxW, y + boxH, BG);
        g.fill(x, y, x + boxW, y + 1, 0x40FFFFFF);

        int iconX = x + PAD;
        final int iconY = y + PAD;
        for (final ItemStack icon : icons) {
            g.renderItem(icon, iconX, iconY);
            iconX += ICON + 2;
        }
        g.drawString(minecraft.font, line1, x + PAD, y + PAD + (icons.isEmpty() ? 0 : ICON + 3), TEXT, false);

        if (relevant.size() > icons.size() && !icons.isEmpty()) {
            g.drawString(minecraft.font, "+", x + PAD + iconRowW + 1, iconY + 5, TEXT_DIM, false);
        }
    }


    /** 视线射向哪根线：返回最近的命中线段所属连接，没命中返回 null。 */
    private static CableLink hoveredSegment(final Minecraft minecraft) {
        final var player = minecraft.player;
        if (player == null) {
            return null;
        }
        final Vec3 eye = player.getEyePosition(1.0F);
        final Vec3 dir = player.getViewVector(1.0F).normalize();
        CableLink best = null;
        double bestDist = 0.35D;   // 视线到线的容差（格）
        for (final ClientCableRenderer.Segment segment : ClientCableRenderer.segments()) {
            final double distance = distanceToRay(eye, dir, segment.from(), segment.to());
            if (distance < bestDist) {
                bestDist = distance;
                best = segment.link();
            }
        }
        return best;
    }

    /** 射线（eye + t*dir, t∈[0,24]）到线段的最近距离，用采样近似。 */
    private static double distanceToRay(final Vec3 eye, final Vec3 dir, final Vec3 a, final Vec3 b) {
        double best = Double.MAX_VALUE;
        final int samples = 24;
        for (int i = 0; i <= samples; i++) {
            final Vec3 point = a.lerp(b, i / (double) samples);
            final Vec3 rel = point.subtract(eye);
            final double t = rel.dot(dir);
            if (t < 0.0D || t > 24.0D) {
                continue;
            }
            final double distance = rel.subtract(dir.scale(t)).length();
            if (distance < best) {
                best = distance;
            }
        }
        return best;
    }

    private static ItemStack iconOf(final Minecraft minecraft, final BlockPos pos) {
        try {
            if (minecraft.level == null) {
                return ItemStack.EMPTY;
            }
            final var state = minecraft.level.getBlockState(pos);
            if (state.isAir()) {
                return ItemStack.EMPTY;
            }
            return state.getBlock().asItem().getDefaultInstance();
        } catch (final Throwable throwable) {
            return ItemStack.EMPTY;
        }
    }

    /** 供别处复用的“这条链一共几项数据”。 */
    public static int entryCount(final CableLink link) {
        int total = 0;
        for (final CableEntry entry : link.entries()) {
            total++;
        }
        return Math.max(1, total);
    }
}

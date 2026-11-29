package net.yg.displaywire.network;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.yg.displaywire.DisplayWireMod;
import net.yg.displaywire.api.field.BlockFieldProviders;
import net.yg.displaywire.cable.CableLink;
import net.yg.displaywire.cable.CableNetworkData;
import net.yg.displaywire.cable.CableNetworkManager;
import net.yg.displaywire.cable.ChannelPayload;
import net.yg.displaywire.compat.create.DirectDisplayWriter;
import net.yg.displaywire.compat.create.PhantomDisplayLink;
import net.yg.displaywire.events.CableWorldTicker;

/**
 * 网络包与服务端逻辑。
 *
 * <p>没有中间方块：线缆一端是任意数据源方块，另一端是 Create 的显示方块。
 * 服务端维护每个玩家「已选中的数据源」，第二次右键即建立连接。
 */
@EventBusSubscriber(modid = DisplayWireMod.MOD_ID)
public final class CablePackets {
    private static final double MAX_DISTANCE_SQ = 64.0D * 64.0D;

    /** 每个玩家「已选中的数据源」（带过期时间，避免收起线缆后残留导致下次右键莫名连到旧源）。 */
    private record Pending(BlockPos pos, long expireTick) {
    }

    private static final Map<UUID, Pending> PENDING = new HashMap<>();
    private static final long PENDING_TIMEOUT = 20L * 60L;

    private CablePackets() {
    }

    public static void register(final RegisterPayloadHandlersEvent event) {
        event.registrar("1")
            .playToServer(CableAutoLinkPacket.TYPE, CableAutoLinkPacket.STREAM_CODEC, CablePackets::handleAutoLink)
            .playToServer(CableUnlinkPacket.TYPE, CableUnlinkPacket.STREAM_CODEC, CablePackets::handleUnlink)
            .playToServer(CableCycleChannelPacket.TYPE, CableCycleChannelPacket.STREAM_CODEC,
                CablePackets::handleCycle)
            .playToServer(CableRequestSyncPacket.TYPE, CableRequestSyncPacket.STREAM_CODEC,
                CablePackets::handleRequestSync)
            .playToServer(CableApplyConfigPacket.TYPE, CableApplyConfigPacket.STREAM_CODEC, CablePackets::handleApplyConfig)
            .playToServer(CableCreateLinkPacket.TYPE, CableCreateLinkPacket.STREAM_CODEC, CablePackets::handleCreateLink)
            .playToServer(CableConfigRequestPacket.TYPE, CableConfigRequestPacket.STREAM_CODEC,
                CablePackets::handleConfigRequest)
            .playToServer(CableSetChannelPacket.TYPE, CableSetChannelPacket.STREAM_CODEC,
                CablePackets::handleSetChannel)
            .playToClient(CableConfigStatePacket.TYPE, CableConfigStatePacket.STREAM_CODEC,
                CablePackets::handleConfigState)
            .playToClient(CableSyncPacket.TYPE, CableSyncPacket.STREAM_CODEC, CablePackets::handleSync)
            .playToClient(CableSourceSelectedPacket.TYPE, CableSourceSelectedPacket.STREAM_CODEC,
                CablePackets::handleSourceSelected);
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(final PlayerEvent.PlayerLoggedOutEvent event) {
        PENDING.remove(event.getEntity().getUUID());
    }

    private static void handleSync(final CableSyncPacket packet, final IPayloadContext context) {
        // 服务端不该触碰客户端类（否则 dist 清理器会报 invalid dist）
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            return;
        }
        context.enqueueWork(() -> net.yg.displaywire.client.CableClientCache.set(packet.links()));
    }

    private static void handleRequestSync(final CableRequestSyncPacket packet, final IPayloadContext context) {
        if (!(context.player() instanceof final ServerPlayer player)) {
            return;
        }
        context.enqueueWork(() -> {
            if (player.level() instanceof final ServerLevel level) {
                CableSyncPacket.broadcastAround(level, player.blockPosition());
            }
        });
    }

    private static void handleSourceSelected(final CableSourceSelectedPacket packet, final IPayloadContext context) {
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            return;
        }
        final BlockPos source = packet.hasSource() ? packet.source() : null;
        context.enqueueWork(() -> net.yg.displaywire.client.ClientCableHandler.setSelectedSource(source));
    }

    // ------------------------------------------------------------ 一步式建连

    private static void handleAutoLink(final CableAutoLinkPacket packet, final IPayloadContext context) {
        if (!(context.player() instanceof final ServerPlayer player)) {
            return;
        }
        context.enqueueWork(() -> {
            if (!(player.level() instanceof final ServerLevel level)) {
                return;
            }
            final UUID id = player.getUUID();
            final BlockPos pointer = packet.pos();

            if (packet.cancel()) {
                PENDING.remove(id);
                PacketDistributor.sendToPlayer(player, CableSourceSelectedPacket.cleared());
                player.displayClientMessage(
                    Component.translatable("displaywire.client.source_cleared").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            if (!withinReach(player, level, pointer)) {
                player.displayClientMessage(
                    Component.translatable("displaywire.client.too_far").withStyle(ChatFormatting.RED), true);
                return;
            }

            final BlockPos pending = pendingSource(id, level.getGameTime());
            if (pending == null) {
                if (DirectDisplayWriter.isDisplayTarget(level, pointer)) {
                    player.displayClientMessage(
                        Component.translatable("displaywire.client.pick_source_first").withStyle(ChatFormatting.RED),
                        true);
                    return;
                }
                PENDING.put(id, new Pending(pointer.immutable(), level.getGameTime() + PENDING_TIMEOUT));
                PacketDistributor.sendToPlayer(player, CableSourceSelectedPacket.of(pointer));
                player.displayClientMessage(
                    Component.translatable("displaywire.client.source_selected",
                        level.getBlockState(pointer).getBlock().getName())
                        .withStyle(ChatFormatting.AQUA), true);
                return;
            }

            final BlockPos sink = resolveSink(level, pointer);
            if (sink == null) {
                player.displayClientMessage(
                    Component.translatable("displaywire.client.not_connector").withStyle(ChatFormatting.RED), true);
                return;
            }

            final CableNetworkManager network = CableNetworkData.get(level);

            // 同一个显示方块可以有多条连接（每条来自不同的源方块），
            // 所以不能再删旧连接——那会把别人已经配好的整条数据链一起删掉。
            // 只需要给新连接挑一个还没被占用的显示行，避免互相覆盖。
            final java.util.Set<Integer> usedLines = new java.util.HashSet<>();
            for (final CableLink other : network.linksAtSink(sink)) {
                for (final net.yg.displaywire.cable.CableEntry entry : other.entries()) {
                    usedLines.add(entry.line());
                }
            }
            int freeLine = 0;
            while (usedLines.contains(freeLine)) {
                freeLine++;
            }

            // 原版没有「通道」概念：显示内容由源方块自动决定，客户端不需要选择
            final String channel = pickDefaultSource(level, pending);
            final CableLink link = new CableLink(pending, sink, packet.face(),
                List.of(new net.yg.displaywire.cable.CableEntry(channel, freeLine, "", -1)));
            final CableNetworkManager.Result result = network.addLink(level, link);
            if (result == CableNetworkManager.Result.OK) {
                PENDING.remove(id);
                PacketDistributor.sendToPlayer(player, CableSourceSelectedPacket.cleared());
                level.playSound(null, sink, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8F, 1.2F);
                CableSyncPacket.broadcastAround(level, pending);
                player.displayClientMessage(
                    Component.translatable("displaywire.cable.linked",
                            level.getBlockState(sink).getBlock().getName())
                        .withStyle(ChatFormatting.GREEN), true);
            } else {
                player.displayClientMessage(
                    Component.translatable("displaywire.cable.failed." + result.name().toLowerCase(Locale.ROOT))
                        .withStyle(ChatFormatting.RED), true);
            }
        });
    }

    /** 取出仍有效的待连接源；过期即丢弃。 */
    private static BlockPos pendingSource(final UUID id, final long gameTime) {
        final Pending pending = PENDING.get(id);
        if (pending == null) {
            return null;
        }
        if (gameTime > pending.expireTick()) {
            PENDING.remove(id);
            return null;
        }
        return pending.pos();
    }


    /** 取某个显示源在当前源方块上的第一行预览值。 */
    private static String previewValue(
        final ServerLevel level,
        final BlockPos anchor,
        final String sourceId,
        final PhantomDisplayLink phantom
    ) {
        try {
            phantom.bind(anchor, BlockPos.ZERO);
            phantom.activeSource = net.yg.displaywire.compat.create.CableDisplaySource.INSTANCE;
            final net.minecraft.nbt.CompoundTag config = new net.minecraft.nbt.CompoundTag();
            config.putString("SourceId", sourceId);
            phantom.setSourceConfig(config);
            final com.simibubi.create.content.redstone.displayLink.DisplayLinkContext context =
                new com.simibubi.create.content.redstone.displayLink.DisplayLinkContext(level, phantom);
            final java.util.List<net.minecraft.network.chat.MutableComponent> text =
                net.yg.displaywire.compat.create.CableDisplaySource.INSTANCE.provideText(
                    context,
                    new com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats(1, 40, null)
                );
            if (text == null || text.isEmpty()) {
                return CableConfigStatePacket.NO_VALUE;
            }
            final String value = text.get(0).getString();
            return value.isEmpty() ? CableConfigStatePacket.NO_VALUE : value;
        } catch (final Throwable throwable) {
            return CableConfigStatePacket.NO_VALUE;
        }
    }


    /**
     * 距离校验。玩家站在 sable 子层（飞行器）上时，玩家坐标与方块坐标可能不在同一参考系，
     * 直接比距离会把距离算成几百格从而静默拒绝——所以同一个子层里一律视为在范围内。
     */
    /**
     * 距离校验。
     *
     * <p><b>关键</b>：sable 子层（飞行器）里的方块坐标与玩家坐标不在同一参考系，
     * 普通 {@code BlockPos.closerThan} 会判成几百格外。sable 为 Create 自己的
     * {@code ClickToLinkBlockItem} 写了 mixin 把距离换成
     * {@code Sable.HELPER.distanceSquaredWithSubLevels(...)}——我们的物品不继承那个类，
     * 拿不到那层兼容，所以必须自己调同一个 API，否则在已有的 sublevel 上右键会毫无反应。
     */
    private static boolean withinReach(final ServerPlayer player, final ServerLevel level, final BlockPos pointer) {
        if (player.blockPosition().distSqr(pointer) <= MAX_DISTANCE_SQ) {
            return true;
        }
        try {
            final Class<?> sable = Class.forName("dev.ryanhcode.sable.Sable");
            final Object helper = sable.getField("HELPER").get(null);
            java.lang.reflect.Method distance = null;
            for (final java.lang.reflect.Method candidate : helper.getClass().getMethods()) {
                if (candidate.getName().equals("distanceSquaredWithSubLevels") && candidate.getParameterCount() == 7) {
                    distance = candidate;
                    break;
                }
            }
            if (distance == null) {
                return false;
            }
            final net.minecraft.world.phys.Vec3 eye = player.position();
            final Object result = distance.invoke(
                helper,
                level,
                eye.x,
                eye.y,
                eye.z,
                pointer.getX() + 0.5D,
                pointer.getY() + 0.5D,
                pointer.getZ() + 0.5D
            );
            return result instanceof final Double value && value <= MAX_DISTANCE_SQ;
        } catch (final Throwable ignored) {
            return false;
        }
    }

    /** 源方块可投影的内容：优先 Create 注册的显示源，其次本模组的兜底字段。 */
    public static List<String> availableSourceIds(final ServerLevel level, final BlockPos pos) {
        final List<String> ids = new ArrayList<>();
        try {
            for (final com.simibubi.create.api.behaviour.display.DisplaySource source
                : com.simibubi.create.api.behaviour.display.DisplaySource.getAll(level, pos)) {
                final net.minecraft.resources.ResourceLocation id =
                    com.simibubi.create.api.registry.CreateBuiltInRegistries.DISPLAY_SOURCE.getKey(source);
                if (id != null) {
                    ids.add(id.toString());
                }
            }
        } catch (final Throwable ignored) {
            // Create 不可用时只用兜底字段
        }
        final Map<String, ChannelPayload> sampled = BlockFieldProviders.sample(level, pos);
        for (final String field : List.of("count", "name", "redstone", "speed", "energy", "fluid", "id")) {
            if (sampled.containsKey(field)) {
                ids.add(net.yg.displaywire.compat.create.CableDisplaySource.FALLBACK_PREFIX + field);
            }
        }
        if (ids.isEmpty()) {
            ids.add(net.yg.displaywire.compat.create.CableDisplaySource.FALLBACK_PREFIX + "name");
        }
        return ids;
    }

    /** 建连时自动选第一个可投影内容。 */
    private static String pickDefaultSource(final ServerLevel level, final BlockPos pos) {
        final List<String> ids = availableSourceIds(level, pos);
        return ids.get(0);
    }

    /** 接收端：本身是显示方块，或相邻唯一的显示方块。 */
    private static BlockPos resolveSink(final ServerLevel level, final BlockPos pos) {
        if (DirectDisplayWriter.isDisplayTarget(level, pos)) {
            return DirectDisplayWriter.resolveAnchor(level, pos);
        }
        BlockPos found = null;
        for (final Direction direction : Direction.values()) {
            final BlockPos candidate = pos.relative(direction);
            if (DirectDisplayWriter.isDisplayTarget(level, candidate)) {
                if (found != null) {
                    return null;
                }
                found = candidate;
            }
        }
        return found == null ? null : DirectDisplayWriter.resolveAnchor(level, found);
    }

    // ------------------------------------------------------------ 断连 / 切通道

    private static void handleUnlink(final CableUnlinkPacket packet, final IPayloadContext context) {
        if (!(context.player() instanceof final ServerPlayer player)) {
            return;
        }
        context.enqueueWork(() -> {
            if (!(player.level() instanceof final ServerLevel level)) {
                return;
            }
            final CableNetworkManager network = CableNetworkData.get(level);
            int removed = 0;
            // source == sink：剪线钳「点哪删哪」，删该方块作为源或汇的全部连接
            // source != sink：面板「删除这条链」，只删这一对之间的连接，不碰别的源
            final boolean precise = !packet.source().equals(packet.sink());
            final java.util.List<CableLink> doomed = new java.util.ArrayList<>();
            if (precise) {
                for (final CableLink link : network.linksOfSource(packet.source())) {
                    if (link.sink().equals(packet.sink())) {
                        doomed.add(link);
                    }
                }
            } else {
                doomed.addAll(network.linksAtSink(packet.sink()));
                for (final CableLink link : network.linksOfSource(packet.sink())) {
                    if (!doomed.contains(link)) {
                        doomed.add(link);
                    }
                }
            }
            for (final CableLink link : doomed) {
                CableWorldTicker.forget(link);
                if (!network.removeLink(link)) {
                    continue;
                }
                removed++;
                // 断开后把这条连接占用的行清空，否则显示端会一直留着最后的内容
                final BlockPos target = net.yg.displaywire.compat.create.DirectDisplayWriter
                    .displayTargetOf(level, link.sink());
                if (target != null) {
                    final PhantomDisplayLink phantom = new PhantomDisplayLink(level, link.source().immutable());
                    for (final net.yg.displaywire.cable.CableEntry entry : link.entries()) {
                        net.yg.displaywire.compat.create.DirectDisplayWriter.clearLine(
                            level, target, entry.line(), phantom);
                    }
                }
            }
            if (removed > 0) {
                level.playSound(null, packet.sink(), SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.8F, 1.0F);
                CableSyncPacket.broadcastAround(level, packet.sink());
            }
            player.displayClientMessage(
                Component.translatable("displaywire.cable.unlinked", removed).withStyle(ChatFormatting.YELLOW), true);
        });
    }

    private static void handleCycle(final CableCycleChannelPacket packet, final IPayloadContext context) {
        if (!(context.player() instanceof final ServerPlayer player)) {
            return;
        }
        context.enqueueWork(() -> {
            if (!(player.level() instanceof final ServerLevel level)) {
                return;
            }
            final CableNetworkManager network = CableNetworkData.get(level);
            final BlockPos sink = findSinkWithLinks(network, packet.sink());
            DisplayWireMod.LOGGER.info(
                "[displaywire] cycle requested at {} -> sink {}", packet.sink(), sink);
            if (sink == null) {
                player.displayClientMessage(
                    Component.translatable("displaywire.client.no_link").withStyle(ChatFormatting.RED), true);
                return;
            }
            final var links = network.linksAtSink(sink);
            final var order = BlockFieldProviders.CHANNEL_ORDER;
            String last = "";
            for (final CableLink link : links) {
                final int index = order.indexOf(link.channel());
                final String next = order.get(Math.floorMod(index + 1, order.size()));
                CableWorldTicker.forget(link);
                if (network.replaceChannel(link, next)) {
                    last = next;
                }
            }
            CableSyncPacket.broadcastAround(level, sink);
            if (!last.isEmpty()) {
                player.displayClientMessage(
                    Component.translatable("displaywire.client.channel", last).withStyle(ChatFormatting.YELLOW), true);
            }
        });
    }

    // ------------------------------------------------------------ 配置界面

    private static void handleConfigRequest(final CableConfigRequestPacket packet, final IPayloadContext context) {
        if (!(context.player() instanceof final ServerPlayer player)) {
            return;
        }
        context.enqueueWork(() -> {
            if (!(player.level() instanceof final ServerLevel level)) {
                return;
            }
            // 右键显示方块时，面板的「源」回退到驱动它的数据源
            BlockPos anchor = packet.sink();
            final CableNetworkManager network = CableNetworkData.get(level);
            if (DirectDisplayWriter.isDisplayTarget(level, anchor)) {
                for (final CableLink link : network.linksAtSink(anchor)) {
                    anchor = link.source();
                    break;
                }
            }
            sendConfigState(player, level, anchor);
        });
    }

    /** 汇总面板需要的状态：源名、各字段当前值、附近可选显示方块、当前目标。 */
    private static void sendConfigState(final ServerPlayer player, final ServerLevel level, final BlockPos anchor) {
        final CableNetworkManager network = CableNetworkData.get(level);
        final String sourceName = level.getBlockState(anchor).getBlock().getName().getString();

        Map<String, ChannelPayload> payloads = network.payloadsOfSource(anchor);
        if (payloads.isEmpty()) {
            payloads = BlockFieldProviders.sample(level, anchor);
        }

        // 列出这个方块真正能投影的内容：Create 注册的显示源 + 本模组兜底字段
        final List<String> names = availableSourceIds(level, anchor);
        final List<String> values = new ArrayList<>();
        final PhantomDisplayLink preview = new PhantomDisplayLink(level, anchor.immutable());
        for (final String sourceId : names) {
            values.add(previewValue(level, anchor, sourceId, preview));
        }

        BlockPos currentTarget = BlockPos.ZERO;
        String channel = "";
        List<net.yg.displaywire.cable.CableEntry> entries = List.of();
        for (final CableLink link : network.linksOfSource(anchor)) {
            currentTarget = link.sink();
            entries = sanitizeEntries(anchor, link.entries(), names);
            channel = entries.isEmpty() ? link.channel() : entries.get(0).channel();
            break;
        }

        final boolean linked = !currentTarget.equals(BlockPos.ZERO);
        final String targetName = linked
            ? level.getBlockState(currentTarget).getBlock().getName().getString()
            : "";
        final int maxRows = linked
            ? DirectDisplayWriter.maxRows(level, currentTarget, new PhantomDisplayLink(level, anchor.immutable()))
            : 1;

        PacketDistributor.sendToPlayer(player, new CableConfigStatePacket(
            anchor, sourceName, channel, names, values,
            new ConfigExtra(currentTarget, targetName, maxRows,
                net.yg.displaywire.cable.CableEntry.wrap(entries))));
    }


    /**
     * 修正条目里「不属于这个源方块」的显示内容。
     *
     * <p>历史版本里提交配置是按显示方块批量套用的，会把某个源的条目写到别的源上
     * （表现为在高度传感器的面板里看到姿态传感器的数据项）。这里把无效的 channel
     * 换成本方块可用的第一个内容，避免面板继续显示无效条目。
     */
    private static List<net.yg.displaywire.cable.CableEntry> sanitizeEntries(
        final BlockPos anchor,
        final List<net.yg.displaywire.cable.CableEntry> entries,
        final List<String> available
    ) {
        if (entries.isEmpty()) {
            return entries;
        }
        final String fallback = available.isEmpty() ? "displaywire:name" : available.get(0);
        boolean dirty = false;
        final List<net.yg.displaywire.cable.CableEntry> fixed = new ArrayList<>(entries.size());
        for (final net.yg.displaywire.cable.CableEntry entry : entries) {
            if (entry.channel().isEmpty() || !available.contains(entry.channel())) {
                // channel 不属于这个方块说明整条是历史串台数据：前缀也一并清掉，只保留行号
                fixed.add(entry.withChannel(fallback).withOption(0).withPrefix(""));
                dirty = true;
            } else if (entry.option() < 0
                && net.yg.displaywire.compat.create.SourceOptions.specFor(entry.channel()) != null) {
                // 有选项但从未设置过：归一到 0，让面板显示的项与实际写入的一致
                fixed.add(entry.withOption(0));
                dirty = true;
            } else {
                fixed.add(entry);
            }
        }
        return dirty ? fixed : entries;
    }

    /** 面板里按 ✓：把 anchor（源）连到所选目标。 */
    private static void handleCreateLink(final CableCreateLinkPacket packet, final IPayloadContext context) {
        if (!(context.player() instanceof final ServerPlayer player)) {
            return;
        }
        context.enqueueWork(() -> {
            if (!(player.level() instanceof final ServerLevel level)) {
                return;
            }
            if (!isKnownChannel(packet.channel())) {
                return;
            }
            if (player.blockPosition().distSqr(packet.source()) > MAX_DISTANCE_SQ
                || player.blockPosition().distSqr(packet.sink()) > MAX_DISTANCE_SQ) {
                return;
            }
            final CableNetworkManager network = CableNetworkData.get(level);
            for (final CableLink previous : network.linksAtSink(packet.sink())) {
                CableWorldTicker.forget(previous);
                network.removeLink(previous);
            }
            final CableNetworkManager.Result result = network.addLink(
                level, new CableLink(packet.source(), packet.channel(), packet.sink(), Direction.UP));
            if (result == CableNetworkManager.Result.OK) {
                level.playSound(null, packet.sink(), SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8F, 1.2F);
                CableSyncPacket.broadcastAround(level, packet.source());
                player.displayClientMessage(
                    Component.translatable("displaywire.cable.linked",
                            level.getBlockState(packet.sink()).getBlock().getName())
                        .withStyle(ChatFormatting.GREEN), true);
            } else {
                player.displayClientMessage(
                    Component.translatable("displaywire.cable.failed." + result.name().toLowerCase(Locale.ROOT))
                        .withStyle(ChatFormatting.RED), true);
            }
            sendConfigState(player, level, packet.source());
        });
    }

    private static void handleSetChannel(final CableSetChannelPacket packet, final IPayloadContext context) {
        if (!(context.player() instanceof final ServerPlayer player)) {
            return;
        }
        context.enqueueWork(() -> {
            if (!(player.level() instanceof final ServerLevel level)) {
                return;
            }
            if (!isKnownChannel(packet.channel())) {
                return;
            }
            final CableNetworkManager network = CableNetworkData.get(level);
            BlockPos anchor = packet.sink();
            for (final CableLink link : network.linksAtSink(packet.sink())) {
                anchor = link.source();
                CableWorldTicker.forget(link);
                network.replaceChannel(link, packet.channel());
            }
            CableSyncPacket.broadcastAround(level, packet.sink());
            sendConfigState(player, level, anchor);
        });
    }


    private static void handleApplyConfig(final CableApplyConfigPacket packet, final IPayloadContext context) {
        if (!(context.player() instanceof final ServerPlayer player)) {
            return;
        }
        context.enqueueWork(() -> {
            if (!(player.level() instanceof final ServerLevel level)) {
                return;
            }
            final CableNetworkManager network = CableNetworkData.get(level);
            final List<net.yg.displaywire.cable.CableEntry> rawEntries =
                net.yg.displaywire.cable.CableEntry.unwrap(packet.entries());
            if (rawEntries.isEmpty()) {
                return;
            }
            // 同一行只保留最后一个条目：两个条目写同一行会互相覆盖，表现为显示闪烁
            final java.util.Map<Integer, net.yg.displaywire.cable.CableEntry> byLine = new java.util.LinkedHashMap<>();
            for (final net.yg.displaywire.cable.CableEntry entry : rawEntries) {
                byLine.remove(entry.line());
                byLine.put(entry.line(), entry);
            }
            final List<net.yg.displaywire.cable.CableEntry> entries = new java.util.ArrayList<>(byLine.values());
            // 只改「这个源 → 这个显示方块」那一条：按 sink 批量套用会把同一显示方块上
            // 其他源的连接也一起改掉（表现为串台）
            CableLink target = null;
            for (final CableLink link : network.linksOfSource(packet.source())) {
                if (link.sink().equals(packet.sink())) {
                    target = link;
                    break;
                }
            }
            if (target == null) {
                return;
            }
            CableWorldTicker.forget(target);
            network.removeLink(target);
            network.addLink(level, target.withEntries(entries));
            CableSyncPacket.broadcastAround(level, packet.sink());
            player.displayClientMessage(
                Component.translatable("displaywire.config.applied").withStyle(ChatFormatting.GREEN), true);
        });
    }

    private static void handleConfigState(final CableConfigStatePacket packet, final IPayloadContext context) {
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            return;
        }
        // 打开/刷新面板全部交给客户端专用桥接类，服务端不会触碰 Screen
        context.enqueueWork(() -> net.yg.displaywire.client.ClientScreenBridge.openOrUpdateConfig(packet));
    }

    /** 在该位置及其六邻位里找「有连接落点」的方块。 */    private static BlockPos findSinkWithLinks(final CableNetworkManager network, final BlockPos pos) {
        if (!network.linksAtSink(pos).isEmpty()) {
            return pos;
        }
        BlockPos found = null;
        for (final Direction direction : Direction.values()) {
            final BlockPos candidate = pos.relative(direction);
            if (!network.linksAtSink(candidate).isEmpty()) {
                if (found != null) {
                    return null;
                }
                found = candidate;
            }
        }
        if (found != null) {
            return found;
        }
        // 也允许直接点在数据源一端的连接上
        if (!network.linksOfSource(pos).isEmpty()) {
            return pos;
        }
        for (final Direction direction : Direction.values()) {
            final BlockPos candidate = pos.relative(direction);
            if (!network.linksOfSource(candidate).isEmpty()) {
                return candidate;
            }
        }
        return null;
    }

    /**
     * 合法的「显示内容」id：
     * <ul>
     *   <li>{@code displaywire:<field>} —— 本模组的兜底字段</li>
     *   <li>能解析到 Create {@code DisplaySource} 的 id（如 {@code create:fill_level}）</li>
     * </ul>
     */
    public static boolean isKnownChannel(final String channel) {
        if (channel == null || channel.isEmpty()) {
            return false;
        }
        final String fallback = net.yg.displaywire.compat.create.CableDisplaySource.FALLBACK_PREFIX;
        if (channel.startsWith(fallback)) {
            return BlockFieldProviders.CHANNEL_ORDER.contains(channel.substring(fallback.length()));
        }
        try {
            return com.simibubi.create.api.behaviour.display.DisplaySource.get(
                net.minecraft.resources.ResourceLocation.tryParse(channel)) != null;
        } catch (final Throwable throwable) {
            return false;
        }
    }
}

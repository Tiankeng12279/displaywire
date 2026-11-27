"""把 CablePackets 里的配置相关处理整段替换为「源 / 字段 / 目标 / 确认」模型。"""
import io
import os

PATH = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..",
                    "src", "main", "java", "net", "yg", "displaywire",
                    "network", "CablePackets.java")

NEW_BLOCK = '''    private static void handleConfigRequest(final CableConfigRequestPacket packet, final IPayloadContext context) {
        if (!(context.player() instanceof final ServerPlayer player)) {
            return;
        }
        context.enqueueWork(() -> {
            if (player.level() instanceof final ServerLevel level) {
                sendConfigState(player, level, packet.sink());
            }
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

        final List<String> names = BlockFieldProviders.CHANNEL_ORDER;
        final List<String> values = new ArrayList<>();
        for (final String name : names) {
            final ChannelPayload payload = payloads.get(name);
            values.add(payload == null ? CableConfigStatePacket.NO_VALUE : payload.asLine());
        }

        BlockPos currentTarget = BlockPos.ZERO;
        String channel = "";
        for (final CableLink link : network.linksOfSource(anchor)) {
            currentTarget = link.sink();
            channel = link.channel();
            break;
        }

        final List<BlockPos> targets = new ArrayList<>();
        final List<String> targetNames = new ArrayList<>();
        collectTargets(level, anchor, 8, 6, targets, targetNames);

        PacketDistributor.sendToPlayer(player, new CableConfigStatePacket(
            anchor, sourceName, channel, names, values, targets, targetNames, currentTarget));
    }

    /** 附近可选的 Create 显示方块（数量与按钮位一致，最多 limit 个）。 */
    private static void collectTargets(
        final ServerLevel level,
        final BlockPos center,
        final int radius,
        final int limit,
        final List<BlockPos> positions,
        final List<String> names
    ) {
        final BlockPos min = center.offset(-radius, -radius, -radius);
        final BlockPos max = center.offset(radius, radius, radius);
        for (final BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (positions.size() >= limit) {
                return;
            }
            if (!DirectDisplayWriter.isDisplayTarget(level, pos)) {
                continue;
            }
            final BlockPos immutable = pos.immutable();
            positions.add(immutable);
            names.add(level.getBlockState(immutable).getBlock().getName().getString());
        }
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
                    Component.translatable("displaywire.cable.linked", packet.channel())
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

'''


def main():
    with io.open(PATH, encoding="utf-8") as handle:
        source = handle.read()

    start = source.index("    private static void handleConfigRequest(")
    end = source.index("    private static void handleConfigState(")
    source = source[:start] + NEW_BLOCK + source[end:]

    with io.open(PATH, "w", encoding="utf-8", newline="\n") as handle:
        handle.write(source)
    print("replaced config block")


if __name__ == "__main__":
    main()

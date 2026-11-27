package net.yg.displaywire.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.yg.displaywire.DisplayWireMod;
import net.yg.displaywire.cable.CableLink;
import net.yg.displaywire.cable.CableNetworkData;
import net.yg.displaywire.cable.CableNetworkManager;
import net.yg.displaywire.cable.ChannelPayload;
import net.yg.displaywire.compat.create.DirectDisplayWriter;

/**
 * 调试/验收命令（需要 OP）：
 * <pre>
 * /displaywire link   &lt;source&gt; &lt;sink&gt; &lt;channel&gt;   手动建立一条连接（无需任何方块）
 * /displaywire status &lt;pos&gt;                       查看该点的连接与推送状态
 * </pre>
 */
@EventBusSubscriber(modid = DisplayWireMod.MOD_ID)
public final class DWCommand {
    private DWCommand() {
    }

    @SubscribeEvent
    public static void register(final RegisterCommandsEvent event) {
        event.getDispatcher().register(
            Commands.literal("displaywire")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("link")
                    .then(Commands.argument("source", BlockPosArgument.blockPos())
                        .then(Commands.argument("sink", BlockPosArgument.blockPos())
                            .then(Commands.argument("channel", StringArgumentType.word())
                                .executes(DWCommand::link)))))
                .then(Commands.literal("status")
                    .then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(DWCommand::status)))
        );
    }

    private static int link(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerLevel level = context.getSource().getLevel();
        final BlockPos source = BlockPosArgument.getLoadedBlockPos(context, "source");
        final BlockPos sink = BlockPosArgument.getLoadedBlockPos(context, "sink");
        final String channel = StringArgumentType.getString(context, "channel");
        final CableNetworkManager.Result result =
            CableNetworkData.get(level).addLink(level, new CableLink(source, channel, sink, Direction.UP));
        context.getSource().sendSuccess(
            () -> Component.literal("[displaywire] link " + source + " -> " + sink + " (" + channel + "): " + result),
            false
        );
        return result == CableNetworkManager.Result.OK ? 1 : 0;
    }

    private static int status(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerLevel level = context.getSource().getLevel();
        final BlockPos pos = BlockPosArgument.getLoadedBlockPos(context, "pos");
        final CableNetworkManager network = CableNetworkData.get(level);

        final Map<String, ChannelPayload> payloads = network.payloadsOfSource(pos);
        context.getSource().sendSuccess(
            () -> Component.literal("[displaywire] payloads@" + pos + " = " + payloads.size()),
            false
        );
        for (final Map.Entry<String, ChannelPayload> entry : payloads.entrySet()) {
            context.getSource().sendSuccess(
                () -> Component.literal("  " + entry.getKey() + " = " + entry.getValue().asLine()),
                false
            );
        }
        for (final CableLink link : network.linksOfSource(pos)) {
            context.getSource().sendSuccess(
                () -> Component.literal("  link -> " + link.sink() + " [" + link.channel() + "] target="
                    + DirectDisplayWriter.isDisplayTarget(level, link.sink())),
                false
            );
        }
        for (final CableLink link : network.linksAtSink(pos)) {
            context.getSource().sendSuccess(
                () -> Component.literal("  driven by " + link.source() + " [" + link.channel() + "]"),
                false
            );
        }

        final BlockEntity be = level.getBlockEntity(pos);
        context.getSource().sendSuccess(
            () -> Component.literal("[displaywire] blockEntity@" + pos + " = "
                + (be == null ? "none" : be.getClass().getName())),
            false
        );
        if (be instanceof final SignBlockEntity sign) {
            final String line0 = sign.getFrontText().getMessage(0, false).getString();
            context.getSource().sendSuccess(
                () -> Component.literal("  sign line0 = '" + line0 + "'"),
                false
            );
        }
        return 1;
    }
}

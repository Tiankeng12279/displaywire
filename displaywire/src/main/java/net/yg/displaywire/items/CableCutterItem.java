package net.yg.displaywire.items;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.yg.displaywire.network.CableUnlinkPacket;

/**
 * 剪线钳：右键方块断开它上面的全部连接（不需要潜行）。
 *
 * <p>发包在客户端完成，服务端只负责落地。
 */
public class CableCutterItem extends Item {
    public CableCutterItem(final Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(final UseOnContext context) {
        final Level level = context.getLevel();
        final BlockPos pos = context.getClickedPos();
        if (level.isClientSide()) {
            PacketDistributor.sendToServer(new CableUnlinkPacket(
                pos,
                "",
                pos,
                context.getClickedFace() == null
                    ? net.minecraft.core.Direction.UP
                    : context.getClickedFace()
            ));
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.SUCCESS;
    }
}

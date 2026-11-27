package net.yg.displaywire.items;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.yg.displaywire.network.CableConfigRequestPacket;

/**
 * 显示配置器：右键打开配置面板。
 *
 * <p>这里**不引用任何客户端类**——客户端只发一个请求包，面板由
 * {@code CablePackets#handleConfigState} 在客户端侧打开，
 * 这样服务端注册物品时不会去加载 {@code Screen}。
 */
public class DisplayWrenchItem extends Item {
    public DisplayWrenchItem(final Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(final UseOnContext context) {
        final Level level = context.getLevel();
        final BlockPos pos = context.getClickedPos();
        if (level.isClientSide()) {
            PacketDistributor.sendToServer(new CableConfigRequestPacket(pos));
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.SUCCESS;
    }
}

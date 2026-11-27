package net.yg.displaywire.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.yg.displaywire.DisplayWireMod;
import net.yg.displaywire.items.DataCableItem;
import net.yg.displaywire.network.CableAutoLinkPacket;

/**
 * 客户端建连交互。
 *
 * <p>选源/自动放连接器/建连全部在服务端完成，客户端只上报「右键了哪个方块」，
 * 并从 {@code CableSourceSelectedPacket} 得知当前选中的源（用于画线高亮）。
 */
@EventBusSubscriber(modid = DisplayWireMod.MOD_ID, value = Dist.CLIENT)
public final class ClientCableHandler {
    private static BlockPos selectedSource;
    private static int sinceSync;

    private ClientCableHandler() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(final PlayerInteractEvent.RightClickBlock event) {
        if (!event.getLevel().isClientSide()) {
            return;
        }
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isSpectator()) {
            return;
        }
        // 主手与副手会各触发一次，只处理主手
        if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) {
            return;
        }
        final ItemStack held = player.getMainHandItem();

        if (!(held.getItem() instanceof DataCableItem)) {
            return;
        }
        event.setUseBlock(TriState.FALSE);
        event.setUseItem(TriState.FALSE);
        event.setCanceled(true);

        final Direction face = event.getFace() == null ? Direction.UP : event.getFace();
        PacketDistributor.sendToServer(new CableAutoLinkPacket(
            event.getPos(), face, "", player.isShiftKeyDown()));
    }

    @SubscribeEvent
    public static void onClientTick(final ClientTickEvent.Post event) {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        if (!(player.getMainHandItem().getItem() instanceof DataCableItem)) {
            selectedSource = null;
        }
        // 每 2 秒请求一次拓扑，避免缓存过期导致连线“卡住不消失”
        if (++sinceSync >= 40) {
            sinceSync = 0;
            PacketDistributor.sendToServer(net.yg.displaywire.network.CableRequestSyncPacket.INSTANCE);
        }
    }

    /** 由服务端同步覆盖（服务端才是选择的权威）。 */
    public static void setSelectedSource(final BlockPos pos) {
        selectedSource = pos == null ? null : pos.immutable();
    }

    public static BlockPos selectedSource() {
        return selectedSource;
    }

}

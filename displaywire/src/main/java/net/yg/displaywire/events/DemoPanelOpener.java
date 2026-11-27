package net.yg.displaywire.events;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.yg.displaywire.DisplayWireMod;
import net.yg.displaywire.client.screen.CableConfigScreen;

/**
 * 仅用于开发期截屏验证：`-Ddisplaywire.demoPanel=true` 时，进入世界后**打开一次**配置面板。
 *
 * <p>只开一次，关掉后不会再弹出来。默认关闭，对正常游玩无影响。
 */
@EventBusSubscriber(modid = DisplayWireMod.MOD_ID, value = Dist.CLIENT)
public final class DemoPanelOpener {
    private static final boolean ENABLED = Boolean.getBoolean("displaywire.demoPanel");
    private static boolean opened;

    private DemoPanelOpener() {
    }

    @SubscribeEvent
    public static void onClientTick(final ClientTickEvent.Post event) {
        if (!ENABLED || opened) {
            return;
        }
        final Minecraft minecraft = Minecraft.getInstance();
        final LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.screen != null) {
            return;
        }
        final BlockPos anchor = player.blockPosition().below();
        minecraft.setScreen(new CableConfigScreen(anchor));
        opened = true;
        DisplayWireMod.LOGGER.info("[displaywire] demo panel opened once at {}", anchor);
    }
}

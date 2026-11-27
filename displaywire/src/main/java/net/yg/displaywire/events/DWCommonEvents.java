package net.yg.displaywire.events;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.yg.displaywire.DisplayWireMod;
import net.yg.displaywire.compat.sable.SableCompat;

/** 服务端生命周期事件：打印兼容状态，便于验收时确认 sable 桥是否生效。 */
@EventBusSubscriber(modid = DisplayWireMod.MOD_ID)
public final class DWCommonEvents {
    private DWCommonEvents() {
    }

    @SubscribeEvent
    public static void onServerStarted(final ServerStartedEvent event) {
        if (SableCompat.isSableLoaded()) {
            final ServerLevel overworld = event.getServer().overworld();
            final boolean bridged = SableCompat.subLevelId(overworld, overworld.getSharedSpawnPos()) == null;
            DisplayWireMod.LOGGER.info(
                "[displaywire] sable detected; sub-level bridge {}",
                bridged ? "reachable" : "unavailable"
            );
        } else {
            DisplayWireMod.LOGGER.info("[displaywire] sable not installed; world-coordinate mode only");
        }
    }
}

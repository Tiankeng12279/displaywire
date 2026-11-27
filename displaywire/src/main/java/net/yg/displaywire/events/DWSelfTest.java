package net.yg.displaywire.events;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.yg.displaywire.DisplayWireMod;
import net.yg.displaywire.api.field.BlockFieldProviders;
import net.yg.displaywire.cable.CableLink;
import net.yg.displaywire.cable.CableNetworkData;
import net.yg.displaywire.cable.CableNetworkManager;
import net.yg.displaywire.cable.ChannelPayload;
import net.yg.displaywire.compat.create.DirectDisplayWriter;
import net.yg.displaywire.compat.create.PhantomDisplayLink;

/**
 * 自动化自检（仅当 JVM 参数 {@code -Ddisplaywire.selftest=true} 时运行）。
 *
 * <p>场景里没有任何本模组方块：箱子（石头 x7）━━ 线缆(count) ━━> 橡木告示牌。
 * 验证「线缆直连数据源与显示方块、不经过 Create 显示链接器」这条链路。
 */
@EventBusSubscriber(modid = DisplayWireMod.MOD_ID)
public final class DWSelfTest {
    private static final boolean ENABLED = Boolean.getBoolean("displaywire.selftest");

    private DWSelfTest() {
    }

    @SubscribeEvent
    public static void onServerStarted(final ServerStartedEvent event) {
        if (!ENABLED) {
            return;
        }
        try {
            run(event.getServer().overworld());
        } catch (final Throwable throwable) {
            DisplayWireMod.LOGGER.error("[displaywire][selftest] failed", throwable);
        }
    }

    private static void run(final ServerLevel level) {
        // 强制加载 sable 的装配助手，验证 mixin 是否被应用
        try {
            Class<?> helper = Class.forName("dev.ryanhcode.sable.api.SubLevelAssemblyHelper");
            DisplayWireMod.LOGGER.info("[displaywire][selftest] sable assembly helper loaded: {}", helper.getName());
        } catch (final Throwable throwable) {
            DisplayWireMod.LOGGER.info("[displaywire][selftest] sable assembly helper unavailable: {}",
                throwable.toString());
        }

        final BlockPos base = new BlockPos(200, 100, 200);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = 0; dy <= 3; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    level.setBlockAndUpdate(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
                }
            }
        }

        final BlockPos chestPos = base;
        final BlockPos targetPos = base.offset(0, 0, 2);

        level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        if (level.getBlockEntity(chestPos) instanceof final ChestBlockEntity chest) {
            chest.setItem(0, new ItemStack(Items.STONE, 7));
        }
        level.setBlockAndUpdate(targetPos, Blocks.OAK_SIGN.defaultBlockState());

        final CableNetworkManager network = CableNetworkData.get(level);
        final CableNetworkManager.Result result =
            network.addLink(level, new CableLink(chestPos, "displaywire:count", targetPos, Direction.UP));

        // 采样一次源方块
        final Map<String, ChannelPayload> sampled = BlockFieldProviders.sample(level, chestPos);
        for (final Map.Entry<String, ChannelPayload> entry : sampled.entrySet()) {
            network.setPayload(chestPos, entry.getKey(), entry.getValue());
        }

        // 直推一次（等价于 CableWorldTicker 的推送步骤）
        boolean pushed = false;
        final PhantomDisplayLink phantom = new PhantomDisplayLink(level, chestPos);
        if (DirectDisplayWriter.isDisplayTarget(level, targetPos)) {
            pushed = DirectDisplayWriter.pushSource(level, targetPos, chestPos, "displaywire:count", "", -1, 0, phantom);
        }
        final String firstLine = readSign(level, targetPos);

        // 第二轮：改值后重新采样 + 推送，验证「会刷新」而不是卡在第一次
        if (level.getBlockEntity(chestPos) instanceof final ChestBlockEntity chest) {
            chest.setItem(0, new ItemStack(Items.STONE, 3));
        }
        final Map<String, ChannelPayload> resampled = BlockFieldProviders.sample(level, chestPos);
        for (final Map.Entry<String, ChannelPayload> entry : resampled.entrySet()) {
            network.setPayload(chestPos, entry.getKey(), entry.getValue());
        }
        final String previewBefore =
            DirectDisplayWriter.previewText(level, chestPos, "displaywire:count", "", -1, phantom);
        final boolean pushedAgain = DirectDisplayWriter.isDisplayTarget(level, targetPos)
            && DirectDisplayWriter.pushSource(level, targetPos, chestPos, "displaywire:count", "", -1, 0, phantom);
        final String secondLine = readSign(level, targetPos);

        DisplayWireMod.LOGGER.info(
            "[displaywire][selftest] link={} payloads={} pushed={} first='{}' preview='{}' pushedAgain={} second='{}'",
            result,
            sampled.size(),
            pushed,
            firstLine,
            previewBefore,
            pushedAgain,
            secondLine
        );
    }

    private static String readSign(final ServerLevel level, final BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof final SignBlockEntity sign) {
            return sign.getFrontText().getMessage(0, false).getString();
        }
        return "<none>";
    }
}

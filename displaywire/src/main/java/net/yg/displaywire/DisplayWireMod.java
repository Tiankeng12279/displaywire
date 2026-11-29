package net.yg.displaywire;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

/**
 * DisplayWire 主类。
 *
 * <p>本模组只做两件事：
 * <ol>
 *   <li>一条与第三方线缆模组完全独立的线缆通道（{@code cable} 包）；</li>
 *   <li>一个<b>无方块</b>的显示源（{@code CableDisplaySource} 单例，由影子
 *       {@code DisplayLinkBlockEntity} 携带），把线缆送来的数据交给 Create 的
 *       显示链接器链路与任意 {@code DisplayTarget} 方块；本模组不向 Create 的
 *       {@code DisplaySource} 注册表写入条目。</li>
 *   <li>唯一的例外是<b>旧存档兼容占位方块</b> {@code displaywire:display_connector}
 *       （见 {@code registry/DWBlocks}）：早期开发版注册过这个 ID，老存档解析不到会报
 *       unknown block。它无功能、无配方、不进创造栏，玩家无法获得。</li>
 * </ol>
 *
 * <p>显示方块本身（翻牌显示器等）由 Create 及其附属提供，本模组不实现。
 */
@Mod(DisplayWireMod.MOD_ID)
public final class DisplayWireMod {
    public static final String MOD_ID = "displaywire";
    public static final Logger LOGGER = LogUtils.getLogger();

    public DisplayWireMod(final IEventBus modEventBus, final ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.COMMON, DWConfig.SPEC);
        DWBootstrap.register(modEventBus);
    }

    public static net.minecraft.resources.ResourceLocation id(final String path) {
        return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}

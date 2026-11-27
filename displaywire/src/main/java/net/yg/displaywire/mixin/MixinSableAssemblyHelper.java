package net.yg.displaywire.mixin;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.yg.displaywire.DisplayWireMod;
import net.yg.displaywire.cable.DeferredRemap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * sable 兼容：结构装配/移动方块之后，把线缆端点重映射到新坐标。
 *
 * <p><b>刻意做得很轻</b>：这里只把「旧坐标 → 新坐标」收集进 {@link DeferredRemap} 队列，
 * 不读取也不写入任何存档数据。原因是 {@code moveBlocks} 可能正处在 sable 的
 * 装配/保存流程里，此时触碰 {@code level.getDataStorage()} 有污染存档的风险。
 * 真正的重映射由 {@code CableWorldTicker} 在下一个 level tick 执行。
 *
 * <p>注入点：{@code @At("RETURN")}、非 cancellable、不改参数与返回值，
 * sable 自身的逻辑完全不受影响；整段包在 try/catch 里，异常不会回抛给 sable。
 *
 * <p>mixin 配置为 {@code required: false}：没装 sable 时这个注入点不存在，Mixin 会跳过。
 */
@Mixin(value = SubLevelAssemblyHelper.class, remap = false)
public abstract class MixinSableAssemblyHelper {

    @Inject(method = "moveBlocks", at = @At("RETURN"), remap = false)
    private static void displaywire$queueCableRemap(
        final ServerLevel originLevel,
        final SubLevelAssemblyHelper.AssemblyTransform transform,
        final Iterable<BlockPos> movedBlocks,
        final CallbackInfo callbackInfo
    ) {
        try {
            // 注意：这里**不能**直接读 DWConfig —— 它的类型是 NeoForge 的 ModConfigSpec.BooleanValue，
            // mixin 在类转换期（attach）解析不到 bootstrap 层的类型，会抛 MixinPreProcessorException
            // 把整个服务器 tick 崩掉。配置判断放在 DeferredRemap.queue 内部做。
            final Map<BlockPos, BlockPos> mapping = new LinkedHashMap<>();
            for (final BlockPos oldPos : movedBlocks) {
                final BlockPos immutable = oldPos.immutable();
                final BlockPos newPos = transform.apply(immutable);
                if (!newPos.equals(immutable)) {
                    mapping.put(immutable, newPos.immutable());
                }
            }
            if (mapping.isEmpty()) {
                return;
            }

            // 只入队：不触碰 SavedData，不会干扰 sable 的保存流程
            DeferredRemap.queue(originLevel, mapping);
            final ServerLevel resultingLevel = transform.getLevel();
            if (resultingLevel != originLevel) {
                DeferredRemap.queue(resultingLevel, mapping);
            }
        } catch (final Throwable throwable) {
            DisplayWireMod.LOGGER.warn("[displaywire] sable assembly remap queue failed: {}", throwable.toString());
        }
    }
}

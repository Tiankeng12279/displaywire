package net.yg.displaywire.client;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * SubLevel（飞行器）坐标投影：把子层里的<b>局部坐标</b>换算成玩家看到的<b>世界坐标</b>。
 *
 * <p><b>为什么需要</b>：sable 的子层不是独立 Level，而是同一个 ServerLevel 里的保留区块（plot）。
 * 方块坐标是 plot 坐标，但飞行器在视觉上位于别处——不做投影的话线缆会画在虚空里。
 *
 * <p><b>API 依据（sable 源码核对）</b>：
 * <ul>
 *   <li>客户端用 {@code Sable.HELPER.getContainingClient(...)}，它只有
 *       {@code Vec3i / Vector3dc / Position / ChunkPos / SectionPos / Entity / BlockEntity / (double,double)}
 *       这些重载，<b>没有 {@code Vec3}</b>，所以这里传 {@link BlockPos}（实现 {@code Vec3i}）；</li>
 *   <li>姿态用 {@code ClientSubLevel#renderPose()}（渲染插值姿态），
 *       而不是服务端 tick 用的 {@code logicalPose()}；</li>
 *   <li>{@code Pose3dc#transformPosition(Vec3)} 把局部点投到世界。</li>
 * </ul>
 *
 * <p><b>类隔离</b>：本类 import 了 {@code dev.ryanhcode.sable.*}，未安装 sable 时
 * 解析本类会抛 {@code NoClassDefFoundError}，调用点必须先过 {@code ModList.get().isLoaded("sable")}。
 */
public final class SableRenderCompat {
    private SableRenderCompat() {
    }

    /** 局部点 → 世界点；不在子层里就原样返回。 */
    public static Vec3 worldPoint(final Vec3 local) {
        final ClientSubLevel sub = containingClient(BlockPos.containing(local));
        if (sub == null) {
            return local;
        }
        try {
            return sub.renderPose().transformPosition(local);
        } catch (final Throwable ignored) {
            return local;
        }
    }

    /** 局部 AABB → 世界 AABB（变换八个角后取包围盒；旋转时外接盒略大，视觉可接受）。 */
    public static AABB worldBox(final BlockPos anchor, final AABB local) {
        final ClientSubLevel sub = containingClient(anchor);
        if (sub == null) {
            return local;
        }
        try {
            final Pose3dc pose = sub.renderPose();
            double minX = Double.MAX_VALUE;
            double minY = Double.MAX_VALUE;
            double minZ = Double.MAX_VALUE;
            double maxX = -Double.MAX_VALUE;
            double maxY = -Double.MAX_VALUE;
            double maxZ = -Double.MAX_VALUE;
            for (int i = 0; i < 8; i++) {
                final double x = ((i & 1) == 0) ? local.minX : local.maxX;
                final double y = ((i & 2) == 0) ? local.minY : local.maxY;
                final double z = ((i & 4) == 0) ? local.minZ : local.maxZ;
                final Vec3 world = pose.transformPosition(new Vec3(x, y, z));
                minX = Math.min(minX, world.x);
                minY = Math.min(minY, world.y);
                minZ = Math.min(minZ, world.z);
                maxX = Math.max(maxX, world.x);
                maxY = Math.max(maxY, world.y);
                maxZ = Math.max(maxZ, world.z);
            }
            return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
        } catch (final Throwable ignored) {
            return local;
        }
    }

    private static ClientSubLevel containingClient(final BlockPos pos) {
        try {
            return Sable.HELPER.getContainingClient((Vec3i) pos);
        } catch (final Throwable ignored) {
            return null;
        }
    }
}

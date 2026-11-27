package net.yg.displaywire.api.field;

import java.util.Map;
import net.yg.displaywire.cable.ChannelPayload;

/**
 * 方块实体可实现的扩展点：返回自定义字段。
 *
 * <p>约定通道名使用 {@code custom0} ~ {@code custom3}（连接器按固定顺序展示）。
 */
public interface CustomFieldProvider {
    Map<String, ChannelPayload> displayWireFields();
}

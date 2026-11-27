package net.yg.displaywire.items;

import net.minecraft.world.item.Item;

/**
 * 数据线缆。
 *
 * <p>交互在客户端 {@code ClientCableHandler} 里处理：第一次右键选中源连接器，
 * 滚轮切换通道，第二次右键点接收连接器建立连接。
 */
public class DataCableItem extends Item {
    public DataCableItem(final Properties properties) {
        super(properties);
    }
}

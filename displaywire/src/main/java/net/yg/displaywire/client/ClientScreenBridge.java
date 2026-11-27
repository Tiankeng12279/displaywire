package net.yg.displaywire.client;

import net.minecraft.client.Minecraft;
import net.yg.displaywire.client.screen.CableConfigScreen;
import net.yg.displaywire.network.CableConfigStatePacket;

/**
 * 客户端专用桥接：**唯一**会触碰 {@code Screen} 的地方。
 *
 * <p>服务端类只能调用本类的方法（加载本类不会加载 {@code Screen}），
 * 从而避免「服务端构造物品/解析方法引用时被迫加载客户端 GUI 类」导致的
 * {@code Attempted to load class Screen for invalid dist DEDICATED_SERVER}。
 */
public final class ClientScreenBridge {
    private ClientScreenBridge() {
    }

    public static void openOrUpdateConfig(final CableConfigStatePacket packet) {
        final Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof final CableConfigScreen screen
            && screen.anchor().equals(packet.anchor())) {
            screen.apply(packet);
            return;
        }
        final CableConfigScreen opened = new CableConfigScreen(packet.anchor());
        minecraft.setScreen(opened);
        opened.apply(packet);
    }
}

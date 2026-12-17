package net.halloweenfog.bukkit;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.nio.charset.StandardCharsets;

/** fog ID は proxy の設定で持ち、ここでは切り替えだけを伝える。 */
public final class ProxyMessageSender implements FogSender {
    private static final byte[] ON = "on".getBytes(StandardCharsets.UTF_8);
    private static final byte[] OFF = "off".getBytes(StandardCharsets.UTF_8);
    private final JavaPlugin plugin;

    public ProxyMessageSender(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void on(Player player) {
        player.sendPluginMessage(plugin, HalloweenFogPlugin.CHANNEL, ON);
    }

    @Override
    public void off(Player player) {
        player.sendPluginMessage(plugin, HalloweenFogPlugin.CHANNEL, OFF);
    }
}

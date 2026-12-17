package net.halloweenfog.bukkit;

import org.bukkit.entity.Player;
import org.geysermc.geyser.api.GeyserApi;

/** Geyser API のクラスが存在することを確かめてから使う。 */
public final class LocalGeyserSender implements FogSender {
    private final String[] fogIds;

    public LocalGeyserSender(String[] fogIds) {
        this.fogIds = fogIds.clone();
    }

    static boolean isAvailable() {
        return GeyserApi.api() != null;
    }

    @Override
    public void on(Player player) {
        send(player, true);
    }

    @Override
    public void off(Player player) {
        send(player, false);
    }

    private void send(Player player, boolean enabled) {
        var api = GeyserApi.api();
        if (api == null) return;
        var connection = api.connectionByUuid(player.getUniqueId());
        // Java 版のプレイヤーは接続を持たない。
        if (connection == null) return;
        if (enabled) {
            connection.camera().sendFog(fogIds);
        } else {
            connection.camera().removeFog(fogIds);
        }
    }
}

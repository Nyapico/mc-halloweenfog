package net.halloweenfog.bukkit;

import org.bukkit.entity.Player;

/** 開発鯖の直接送信と、本番の proxy 経由を切り替える。 */
public interface FogSender {
    void on(Player player);
    void off(Player player);
}

package net.halloweenfog.bukkit;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarFlag;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;

/** 全プレイヤーで共有する、Java 版の霧を発生させるボスバー。 */
public final class FogBossBar {
    private final BossBar bar;

    public FogBossBar(String title, BarColor color, BarStyle style, double progress) {
        bar = Bukkit.createBossBar(ChatColor.translateAlternateColorCodes('&', title),
                color, style, BarFlag.CREATE_FOG);
        bar.setProgress(Math.max(0.0, Math.min(1.0, progress)));
    }

    public void show(Player player) {
        bar.addPlayer(player);
    }

    public void hide(Player player) {
        bar.removePlayer(player);
    }

    public void hideAll() {
        bar.removeAll();
    }
}

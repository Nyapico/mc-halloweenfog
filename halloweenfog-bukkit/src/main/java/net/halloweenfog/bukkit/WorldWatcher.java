package net.halloweenfog.bukkit;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** ワールドを定期確認し、対象内外の切り替わりや状態の再確認時に送る。 */
public final class WorldWatcher extends BukkitRunnable implements Listener {
    private final HalloweenFogPlugin plugin;
    private final Set<String> worlds;
    private final Map<UUID, Boolean> states = new HashMap<>();

    public WorldWatcher(HalloweenFogPlugin plugin, List<String> worlds) {
        this.plugin = plugin;
        this.worlds = worlds.stream().map(name -> name.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
    }

    @Override
    public void run() {
        for (var player : Bukkit.getOnlinePlayers()) {
            boolean inside = worlds.contains(player.getWorld().getName().toLowerCase(Locale.ROOT));
            Boolean previous = states.get(player.getUniqueId());
            if (previous == null || inside != previous) {
                plugin.sendFog(player, inside);
            }
            states.put(player.getUniqueId(), inside);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        // 切断中のプレイヤーを送信用の足に使わず、状態だけ捨てる。
        states.remove(event.getPlayer().getUniqueId());
        plugin.hideBossBar(event.getPlayer());
    }

    // 統合版はリスポーンやワールド移動で霧が外れることがある。状態を忘れて、次の巡回で送り直させる
    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        states.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onChangedWorld(PlayerChangedWorldEvent event) {
        states.remove(event.getPlayer().getUniqueId());
    }

    public long insideCount() {
        return states.values().stream().filter(Boolean::booleanValue).count();
    }
}

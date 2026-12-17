package net.halloweenfog.bukkit;

import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Locale;
import java.util.List;
import java.util.Objects;

/** ワールドに応じてボスバーの霧と、統合版向けの Geyser の霧を切り替える。 */
public final class HalloweenFogPlugin extends JavaPlugin {
    public static final String CHANNEL = "domhw:fog";
    private FogSender sender;
    private WorldWatcher watcher;
    private FogBossBar bossBar;
    private String selectedMode;
    private List<String> worlds;
    private boolean debug;
    private int viewDistance;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getMessenger().registerOutgoingPluginChannel(this, CHANNEL);
        try {
            configure();
        } catch (IllegalArgumentException ex) {
            getLogger().severe(ex.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        var command = new HwFogCommand(this);
        var registered = Objects.requireNonNull(getCommand("hwfog"));
        registered.setExecutor(command);
        registered.setTabCompleter(command);
    }

    /** 旧 ID の霧を先に外すので、再読込で設定を変えても残らない。 */
    void configure() {
        List<String> nextWorlds = getConfig().getStringList("worlds").stream()
                .map(String::trim).filter(name -> !name.isEmpty()).distinct().toList();
        long interval = getConfig().getLong("check-interval-ticks", 10);
        if (interval < 1) throw new IllegalArgumentException("check-interval-ticks は 1 以上にしてください");
        boolean nextBossBarEnabled = getConfig().getBoolean("bossbar.enabled", true);
        String title = getConfig().getString("bossbar.title", "🎃 ハロウィンイベント開催中");
        BarColor color = BarColor.valueOf(getConfig().getString("bossbar.color", "PURPLE")
                .trim().toUpperCase(Locale.ROOT));
        BarStyle style = BarStyle.valueOf(getConfig().getString("bossbar.style", "SOLID")
                .trim().toUpperCase(Locale.ROOT));
        double progress = getConfig().getDouble("bossbar.progress", 1.0);
        int nextViewDistance = getConfig().getInt("view-distance", 3);
        if (nextViewDistance != 0 && (nextViewDistance < 2 || nextViewDistance > 32)) {
            throw new IllegalArgumentException("view-distance は 0（変えない）か 2〜32 にしてください");
        }
        if (Double.isNaN(progress)) throw new IllegalArgumentException("bossbar.progress に NaN は指定できません");
        String[] fogIds = getConfig().getStringList("fog-ids").stream()
                .map(String::trim).filter(id -> !id.isEmpty()).distinct().toArray(String[]::new);
        if (fogIds.length == 0) throw new IllegalArgumentException("fog-ids を 1 つ以上指定してください");
        String requested = getConfig().getString("mode", "auto").trim().toLowerCase(Locale.ROOT);
        if (!requested.equals("auto") && !requested.equals("local") && !requested.equals("proxy")) {
            throw new IllegalArgumentException("mode は auto / local / proxy のいずれかです");
        }
        boolean local = !requested.equals("proxy") && localAvailable();
        if (requested.equals("local") && !local) {
            throw new IllegalArgumentException("mode: local ですが Geyser API が使えません");
        }
        FogSender nextSender = local ? new LocalGeyserSender(fogIds) : new ProxyMessageSender(this);
        stopWatcher();
        clearFog();
        sender = nextSender;
        bossBar = nextBossBarEnabled ? new FogBossBar(title, color, style, progress) : null;
        selectedMode = local ? "local" : "proxy";
        worlds = nextWorlds;
        debug = getConfig().getBoolean("debug", false);
        viewDistance = nextViewDistance;
        watcher = new WorldWatcher(this, worlds);
        getServer().getPluginManager().registerEvents(watcher, this);
        watcher.runTaskTimer(this, 1L, interval);
        getLogger().info(status());
    }

    private static boolean localAvailable() {
        try {
            Class.forName("org.geysermc.geyser.api.GeyserApi");
            return LocalGeyserSender.isAvailable();
        } catch (ClassNotFoundException | LinkageError | IllegalStateException ex) {
            return false;
        }
    }

    void sendFog(Player player, boolean enabled) {
        if (bossBar != null) {
            if (enabled) bossBar.show(player);
            else bossBar.hide(player);
        }
        // ボスバーの霧の距離はクライアントの描画距離に比例する。送る描画距離を縮めて霧を手前に寄せる
        if (viewDistance > 0) player.setSendViewDistance(enabled ? viewDistance : -1);
        if (enabled) sender.on(player);
        else sender.off(player);
        if (debug) getLogger().info("霧 " + (enabled ? "on: " : "off: ") + player.getName());
    }

    String status() {
        return "送信方式: " + selectedMode + " / worlds: " + worlds
                + " / ボスバー: " + (bossBar == null ? "無効" : "有効")
                + " / 描画距離: " + (viewDistance > 0 ? viewDistance + " チャンク" : "変えない")
                + " / 霧の中: " + (watcher == null ? 0 : watcher.insideCount()) + " 人";
    }

    void hideBossBar(Player player) {
        if (bossBar != null) bossBar.hide(player);
    }

    private void stopWatcher() {
        if (watcher == null) return;
        watcher.cancel();
        HandlerList.unregisterAll(watcher);
        watcher = null;
    }

    private void clearFog() {
        if (bossBar != null) bossBar.hideAll();
        if (sender == null) return;
        // 手動で送った霧も含め、オンラインの全員から外す。
        for (var player : getServer().getOnlinePlayers()) sendFog(player, false);
    }

    @Override
    public void onDisable() {
        stopWatcher();
        clearFog();
        getServer().getMessenger().unregisterOutgoingPluginChannel(this, CHANNEL);
    }
}

package net.halloweenfog.proxy;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.PluginMessageEvent;
import com.velocitypowered.api.event.player.ServerConnectedEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.plugin.Dependency;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.ServerConnection;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Properties;

/** 本番の Geyser-Velocity に、バックエンドの霧の切り替えを届ける。 */
@Plugin(id = "halloweenfog", name = "HalloweenFog", version = "0.3.0",
        description = "バックエンドのバイオーム判定に応じて統合版へ霧を送る",
        authors = {"Nyapico_"}, dependencies = {@Dependency(id = "geyser", optional = true)})
public final class HalloweenFogProxy {
    public static final MinecraftChannelIdentifier CHANNEL = MinecraftChannelIdentifier.from("domhw:fog");
    private final ProxyServer server;
    private final Logger logger;
    private final Path dataDirectory;
    private FogController controller;
    private boolean debug;

    @Inject
    public HalloweenFogProxy(ProxyServer server, Logger logger, @DataDirectory Path dataDirectory) {
        this.server = server;
        this.logger = logger;
        this.dataDirectory = dataDirectory;
    }

    @Subscribe
    public void onInitialize(ProxyInitializeEvent event) {
        try {
            String[] fogIds = loadConfig();
            Class.forName("org.geysermc.geyser.api.GeyserApi");
            controller = new GeyserFogController(fogIds);
        } catch (ClassNotFoundException | LinkageError ex) {
            logger.warn("Geyser API が無いため、霧の送信を無効にします");
        } catch (IOException | IllegalArgumentException ex) {
            logger.error("config.properties を読み込めないため、霧の送信を無効にします", ex);
        }
        // クライアントへの転送を止めるため、送信できない環境でも登録する。
        server.getChannelRegistrar().register(CHANNEL);
        logger.info("HalloweenFog: 霧の送信 {}", controller == null ? "無効" : "有効");
    }

    private String[] loadConfig() throws IOException {
        Files.createDirectories(dataDirectory);
        Path path = dataDirectory.resolve("config.properties");
        if (Files.notExists(path)) {
            Files.writeString(path, "# 統合版へ送る霧。複数の場合はカンマで区切る。\n"
                    + "fog-ids=minecraft:fog_pale_garden\n"
                    + "debug=false\n", StandardCharsets.UTF_8);
        }
        Properties config = new Properties();
        try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            config.load(reader);
        }
        debug = Boolean.parseBoolean(config.getProperty("debug", "false").trim());
        String[] fogIds = Arrays.stream(config.getProperty("fog-ids", "minecraft:fog_pale_garden").split(","))
                .map(String::trim).filter(id -> !id.isEmpty()).distinct().toArray(String[]::new);
        if (fogIds.length == 0) throw new IllegalArgumentException("fog-ids を 1 つ以上指定してください");
        return fogIds;
    }

    @Subscribe
    public void onPluginMessage(PluginMessageEvent event) {
        if (!CHANNEL.equals(event.getIdentifier())) return;
        event.setResult(PluginMessageEvent.ForwardResult.handled());
        // バックエンドから届いた、対象プレイヤー自身の電文だけ受け付ける。
        if (!(event.getSource() instanceof ServerConnection source)
                || !(event.getTarget() instanceof Player player)
                || !source.getPlayer().getUniqueId().equals(player.getUniqueId())) return;
        if (controller == null) return;
        String action = new String(event.getData(), StandardCharsets.UTF_8);
        if (!action.equals("on") && !action.equals("off")) return;
        controller.send(player.getUniqueId(), action.equals("on"));
        if (debug) logger.info("霧 {}: {}", action, player.getUsername());
    }

    @Subscribe
    public void onServerConnected(ServerConnectedEvent event) {
        if (controller == null) return;
        // 移動元の霧を残さない。移動先の巡回が必要に応じて再度 on を送る。
        controller.send(event.getPlayer().getUniqueId(), false);
        if (debug) logger.info("霧 off（サーバー接続）: {}", event.getPlayer().getUsername());
    }
}

package net.halloweenfog.proxy;

import org.geysermc.geyser.api.GeyserApi;

import java.util.UUID;

/** API の存在を確かめた後だけ使う、統合版への送信部分。 */
final class GeyserFogController implements FogController {
    private final String[] fogIds;

    GeyserFogController(String[] fogIds) {
        this.fogIds = fogIds.clone();
    }

    @Override
    public void send(UUID playerId, boolean enabled) {
        var api = GeyserApi.api();
        if (api == null) return;
        var connection = api.connectionByUuid(playerId);
        if (connection == null) return;
        if (enabled) {
            connection.camera().sendFog(fogIds);
        } else {
            connection.camera().removeFog(fogIds);
        }
    }
}

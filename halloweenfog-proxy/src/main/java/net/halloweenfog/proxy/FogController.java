package net.halloweenfog.proxy;

import java.util.UUID;

/** Geyser が無い環境でもメインクラスを読み込めるよう、API 参照を分ける。 */
interface FogController {
    void send(UUID playerId, boolean enabled);
}

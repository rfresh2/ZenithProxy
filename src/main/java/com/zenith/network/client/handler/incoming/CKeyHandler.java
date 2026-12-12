package com.zenith.network.client.handler.incoming;

import com.zenith.feature.api.sessionserver.SessionServerApi;
import com.zenith.network.client.ClientSession;
import com.zenith.network.codec.PacketHandler;
import com.zenith.util.config.Config;
import org.geysermc.mcprotocollib.network.crypt.PublicPeerInfo;
import org.geysermc.mcprotocollib.network.crypt.SessionKeyExchange;
import org.geysermc.mcprotocollib.network.crypt.SessionKeys;
import org.geysermc.mcprotocollib.protocol.packet.login.clientbound.ClientboundKeyPacket;
import org.geysermc.mcprotocollib.protocol.packet.login.serverbound.ServerboundKeyPacket;

import static com.zenith.Globals.CONFIG;
import static com.zenith.Globals.EXECUTOR;
import static com.zenith.util.DisconnectMessages.AUTH_REQUIRED;

public class CKeyHandler implements PacketHandler<ClientboundKeyPacket, ClientSession> {
    @Override
    public ClientboundKeyPacket apply(final ClientboundKeyPacket packet, final ClientSession session) {
        final var profile = session.getProfile();
        final var accessToken = session.getAccessToken();

        if (CONFIG.authentication.accountType == Config.Authentication.AccountType.OFFLINE) {
            if (packet.isShouldAuthenticate()) {
                session.disconnect(AUTH_REQUIRED);
                return null;
            }
        } else {
            if (profile == null || accessToken == null) {
                session.disconnect("No Profile or Access Token provided.");
                return null;
            }
        }

        SessionKeys keys;
        try {
            keys = createKeys(profile.getName(), session.getPacketProtocol().getCodec().getProtocolVersion(), packet);
        } catch (RuntimeException e) {
            session.disconnect("Failed to negotiate session keys.", e);
            return null;
        }
        if (packet.isShouldAuthenticate()) {
            EXECUTOR.execute(() -> {
                try {
                    SessionServerApi.INSTANCE.joinServer(profile.getId(), accessToken, keys.computeKeysAuthenticationDigest());
                } catch (Exception e) {
                    session.disconnect("Login failed: Authentication service unavailable.", e);
                    return;
                }
                session.getChannel().eventLoop().execute(() -> sendKeys(session, keys));
            });
        } else {
            sendKeys(session, keys);
        }
        return null;
    }

    public static SessionKeys createKeys(String username, int version, ClientboundKeyPacket packet) {
        var exchange = SessionKeyExchange.createClientSide(username, version, packet.getSalt(), packet.isShouldAuthenticate());
        return exchange.createSessionKeys(new PublicPeerInfo(packet.getServerKey(), packet.getServerId()));
    }

    private void sendKeys(ClientSession session, SessionKeys keys) {
        session.getLoginOptions().setKeys(keys);
        session.send(new ServerboundKeyPacket(keys.peerInfoB().publicKey(), keys.computeIntegrityDigest()));
    }
}

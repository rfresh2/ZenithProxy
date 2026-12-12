package com.zenith.network;

import com.zenith.feature.api.sessionserver.SessionServerApi;
import com.zenith.network.server.ServerSession;
import org.geysermc.mcprotocollib.auth.GameProfile;
import org.geysermc.mcprotocollib.protocol.packet.login.clientbound.ClientboundApplyOptionsPacket;
import org.geysermc.mcprotocollib.protocol.packet.login.clientbound.ClientboundLoginFinishedPacket;
import org.geysermc.mcprotocollib.protocol.packet.login.clientbound.ClientboundSetupCompressionPacket;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

import static com.zenith.Globals.CONFIG;

public class UserAuthTask implements Runnable {
    private final ServerSession session;
    private final @Nullable String sessionHash;

    public UserAuthTask(ServerSession session, @Nullable String sessionHash) {
        this.sessionHash = sessionHash;
        this.session = session;
    }

    @Override
    public void run() {
        session.setLoginState(ServerSession.LoginState.VERIFYING);
        GameProfile profile;
        if (sessionHash != null) {
            var response = SessionServerApi.INSTANCE.hasJoined(session.getUsername(), sessionHash);
            if (response.isEmpty()) {
                this.session.disconnect("Failed to verify username.");
                return;
            }
            profile = response.get();
        } else {
            if (CONFIG.server.verifyUsers) {
                this.session.disconnect("No encryption key!");
                return;
            }
            // blindly trusting the player's requested UUID if present
            final var uuid = session.getLoginProfileUUID() == session.getDefaultUUID()
                ? UUID.nameUUIDFromBytes(("OfflinePlayer:" + session.getUsername()).getBytes())
                : session.getLoginProfileUUID();
            profile = new GameProfile(uuid, session.getUsername());
        }

        session.getEventLoop().execute(() -> {
            session.getProfileCache().setProfile(profile);
            if (sessionHash != null) {
                session.setLoginState(ServerSession.LoginState.WAITING_FOR_OPTIONS);
                var packet = new ClientboundApplyOptionsPacket(session.getLoginOptions().flags());
                session.getLoginOptions().expectAcknowledgement(packet);
                session.send(packet);
            } else {
                finishLogin(session);
            }
        });
    }

    public static void finishLogin(ServerSession session) {
        var threshold = CONFIG.server.compressionThreshold;
        if (threshold >= 0) {
            session.getLoginOptions().setCompressionThreshold(threshold);
            session.send(new ClientboundSetupCompressionPacket(threshold));
        }
        session.send(new ClientboundLoginFinishedPacket(session.getProfileCache().getProfile(), UUID.randomUUID(), session.getLoginOptions().flags()));
    }
}

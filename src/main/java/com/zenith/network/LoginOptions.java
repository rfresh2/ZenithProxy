package com.zenith.network;

import lombok.Data;
import org.geysermc.mcprotocollib.network.Session;
import org.geysermc.mcprotocollib.network.crypt.SessionKeys;
import org.geysermc.mcprotocollib.network.packet.Packet;
import org.geysermc.mcprotocollib.protocol.packet.login.ConnectionOptionsPacket;
import org.geysermc.mcprotocollib.protocol.packet.login.clientbound.ClientboundApplyOptionsPacket;
import org.geysermc.mcprotocollib.protocol.packet.login.clientbound.ClientboundLoginFinishedPacket;
import org.geysermc.mcprotocollib.protocol.packet.login.serverbound.ServerboundLoginAcknowledgedPacket;
import org.geysermc.mcprotocollib.protocol.packet.login.serverbound.ServerboundOptionsAppliedPacket;
import org.jspecify.annotations.Nullable;

@Data
public final class LoginOptions {
    private @Nullable SessionKeys keys;
    private @Nullable Integer compressionThreshold;

    private @Nullable ConnectionOptionsPacket awaitingAck;

    public void expectAcknowledgement(ConnectionOptionsPacket packet) {
        awaitingAck = packet;
    }

    public boolean applyAcknowledged(Session session, Packet response, int level) {
        var packet = awaitingAck;
        var matches = packet instanceof ClientboundApplyOptionsPacket && response instanceof ServerboundOptionsAppliedPacket
            || packet instanceof ClientboundLoginFinishedPacket && response instanceof ServerboundLoginAcknowledgedPacket;
        if (!matches) {
            session.disconnect("Unexpected login acknowledgement");
            return false;
        }
        awaitingAck = null;
        apply(session, packet, level, true);
        return true;
    }

    public byte flags() {
        return ConnectionOptionsPacket.create(keys != null, compressionThreshold != null);
    }

    public void acknowledge(Session session, ConnectionOptionsPacket packet, Packet response, int level, Runnable onApplied) {
        if ((packet.getOptions() & flags()) != packet.getOptions()) {
            session.disconnect("Uninitialized login options");
            return;
        }
        session.send(response, future -> {
            if (future.isSuccess()) {
                apply(session, packet, level, false);
                onApplied.run();
            }
        });
    }

    private void apply(Session session, ConnectionOptionsPacket packet, int level, boolean server) {
        if (packet.isEncryption()) {
            session.enableEncryption(keys);
            keys = null;
        }
        if (packet.isCompression()) {
            session.setCompressionThreshold(compressionThreshold, level, server);
            compressionThreshold = null;
        }
    }
}

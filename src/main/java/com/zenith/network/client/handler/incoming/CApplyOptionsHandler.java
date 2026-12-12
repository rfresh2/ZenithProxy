package com.zenith.network.client.handler.incoming;

import com.zenith.network.client.ClientSession;
import com.zenith.network.codec.PacketHandler;
import org.geysermc.mcprotocollib.protocol.packet.login.clientbound.ClientboundApplyOptionsPacket;
import org.geysermc.mcprotocollib.protocol.packet.login.serverbound.ServerboundOptionsAppliedPacket;

import static com.zenith.Globals.CONFIG;

public class CApplyOptionsHandler implements PacketHandler<ClientboundApplyOptionsPacket, ClientSession> {
    @Override
    public ClientboundApplyOptionsPacket apply(final ClientboundApplyOptionsPacket packet, final ClientSession session) {
        session.getLoginOptions().acknowledge(session, packet, ServerboundOptionsAppliedPacket.INSTANCE, CONFIG.client.compressionLevel, () -> {});
        return null;
    }
}

package com.zenith.network.client.handler.incoming;

import com.zenith.network.client.ClientSession;
import com.zenith.network.codec.PacketHandler;
import org.geysermc.mcprotocollib.protocol.packet.login.clientbound.ClientboundSetupCompressionPacket;

public class CLoginCompressionHandler implements PacketHandler<ClientboundSetupCompressionPacket, ClientSession> {
    @Override
    public ClientboundSetupCompressionPacket apply(final ClientboundSetupCompressionPacket packet, final ClientSession session) {
        session.getLoginOptions().setCompressionThreshold(packet.getThreshold());
        return null;
    }
}

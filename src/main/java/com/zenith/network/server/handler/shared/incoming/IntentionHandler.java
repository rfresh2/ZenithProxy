package com.zenith.network.server.handler.shared.incoming;

import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.zenith.network.codec.PacketHandler;
import com.zenith.network.server.ServerSession;
import com.zenith.via.ZenithViaInitializer;
import org.geysermc.mcprotocollib.protocol.MinecraftProtocol;
import org.geysermc.mcprotocollib.protocol.data.ProtocolState;
import org.geysermc.mcprotocollib.protocol.data.handshake.HandshakeIntent;
import org.geysermc.mcprotocollib.protocol.packet.handshake.serverbound.ClientIntentionPacket;

import static com.zenith.Globals.CONFIG;
import static com.zenith.Globals.SERVER_LOG;

public class IntentionHandler implements PacketHandler<ClientIntentionPacket, ServerSession> {
    @Override
    public ClientIntentionPacket apply(final ClientIntentionPacket packet, final ServerSession session) {
        MinecraftProtocol protocol = session.getPacketProtocol();
        updateSessionMCVersion(session, packet);
        var hostname = packet.getHostname();
        if (session.getProtocolVersion().newerThanOrEqualTo(ProtocolVersion.v26_4)) {
            // via 26.4 appends non-vanilla query properties like the pre-SRV address (_o).
            var queryStart = hostname.indexOf('?');
            if (queryStart >= 0) hostname = hostname.substring(0, queryStart);
        }
        session.setConnectingServerAddress(hostname);
        session.setConnectingServerPort(packet.getPort());
        if (mismatchedConnectingAddress(packet, session)) return null;
        switch (packet.getIntent()) {
            case STATUS -> {
                protocol.setOutboundState(ProtocolState.STATUS);
                session.switchInboundState(ProtocolState.STATUS);
                if (!CONFIG.server.ping.enabled) {
                    session.disconnect("bye");
                }
            }
            case LOGIN -> {
                if (handleLogin(packet, session, protocol)) return null;
            }
            case TRANSFER -> {
                SERVER_LOG.info("Transfer request from {}", session.getRemoteAddress());
                session.setTransferring(true);
                if (!CONFIG.server.acceptTransfers) {
                    session.disconnect("Transfers are disabled.");
                    return null;
                }
                if (handleLogin(packet, session, protocol)) return null;
            }
            default -> session.disconnect("Invalid client intention: " + packet.getIntent());
        }
        return null;
    }

    private static boolean mismatchedConnectingAddress(final ClientIntentionPacket packet, final ServerSession session) {
        if (!CONFIG.server.enforceMatchingConnectingAddress) return false;
        // special handling in here is related to how the mc client handles srv records and intents
        var hostname = session.getConnectingServerAddress();
        if (hostname.endsWith(".")) {
            hostname = hostname.substring(0, hostname.length() - 1);
        }
        boolean hostnameMatch = CONFIG.server.getProxyAddressForTransfer().equals(hostname);
        boolean portMatch = CONFIG.server.getProxyPortForTransfer() == packet.getPort();
        if (packet.getIntent() == HandshakeIntent.STATUS) {
            portMatch = portMatch || 25565 == packet.getPort();
        }
        if (!hostnameMatch || !portMatch) {
            session.disconnect(String.format("Disconnecting %s [%s] with intent: %s due to mismatched connecting server address. Expected: %s Actual: %s",
                session.getRemoteAddress(),
                session.getMCVersion(),
                packet.getIntent(),
                CONFIG.server.getProxyAddressForTransfer() + ":" + CONFIG.server.getProxyPortForTransfer(),
                hostname + ":" + packet.getPort()));
            return true;
        }
        return false;
    }

    private boolean handleLogin(final ClientIntentionPacket packet, final ServerSession session, final MinecraftProtocol protocol) {
        protocol.setOutboundState(ProtocolState.LOGIN);
        if (CONFIG.server.loginRateLimiter.enabled && ServerSession.LOGIN_RATE_LIMITER.isRateLimited(session)) {
            SERVER_LOG.info("Disconnecting {} due to rate limiting.", session.getRemoteAddress());
            session.disconnect("Login Rate Limited.");
            return true;
        }
        if (packet.getProtocolVersion() > protocol.getCodec().getProtocolVersion()) {
            SERVER_LOG.info("Disconnecting {} due to outdated server version.", session.getRemoteAddress());
            session.disconnect("Outdated server! I'm still on " + protocol.getCodec()
                .getMinecraftVersion() + ".");
            return true;
        } else if (packet.getProtocolVersion() < protocol.getCodec().getProtocolVersion()) {
            SERVER_LOG.info("Disconnecting {} due to outdated client version.", session.getRemoteAddress());
            session.disconnect("Outdated client! Please use " + protocol.getCodec()
                .getMinecraftVersion() + ".");
            return true;
        }
        session.switchInboundState(ProtocolState.LOGIN);
        return false;
    }

    private void updateSessionMCVersion(ServerSession session, ClientIntentionPacket packet) {
        if (CONFIG.server.viaversion.enabled && session.getChannel().hasAttr(ZenithViaInitializer.VIA_USER)) {
            var userConnection = session.getChannel().attr(ZenithViaInitializer.VIA_USER).get();
            var protocolVersion = userConnection.getProtocolInfo().protocolVersion();
            if (protocolVersion != null) {
                session.setProtocolVersionId(protocolVersion.getVersion());
                return;
            }
        }
        session.setProtocolVersionId(packet.getProtocolVersion());
    }
}

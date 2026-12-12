package com.zenith.network.server.handler.shared.incoming;

import com.zenith.network.UserAuthTask;
import com.zenith.network.codec.PacketHandler;
import com.zenith.network.server.ServerSession;
import com.zenith.via.ZenithSessionAuthenticationProvider;
import org.geysermc.mcprotocollib.network.crypt.PublicPeerInfo;
import org.geysermc.mcprotocollib.network.crypt.SessionKeyExchange;
import org.geysermc.mcprotocollib.network.crypt.SessionKeys;
import org.geysermc.mcprotocollib.protocol.packet.login.serverbound.ServerboundKeyPacket;

import java.security.MessageDigest;

import static com.zenith.Globals.CONFIG;
import static com.zenith.Globals.EXECUTOR;

public class KeyHandler implements PacketHandler<ServerboundKeyPacket, ServerSession> {

    @Override
    public ServerboundKeyPacket apply(final ServerboundKeyPacket packet, final ServerSession session) {
        if (CONFIG.server.strictLoginPacketSequence && session.getLoginState() != ServerSession.LoginState.KEY) {
            session.disconnect("Unexpected key packet");
            return null;
        }
        var exchange = session.getKeyExchange();
        if (exchange == null) {
            session.disconnect("No key exchange in progress");
            return null;
        }
        session.setKeyExchange(null);
        String sessionHash;
        try {
            var keys = verifyKeys(session.getUsername(), exchange, packet);
            sessionHash = ZenithSessionAuthenticationProvider.sessionHash(session.getChannel(), keys.computeKeysAuthenticationDigest());
            session.getLoginOptions().setKeys(keys);
        } catch (RuntimeException e) {
            session.disconnect("Invalid client key", e);
            return null;
        }
        session.setLoginState(ServerSession.LoginState.AUTHENTICATING);
        EXECUTOR.execute(new UserAuthTask(session, sessionHash));
        return null;
    }

    public static SessionKeys verifyKeys(String username, SessionKeyExchange exchange, ServerboundKeyPacket packet) {
        var keys = exchange.createSessionKeys(new PublicPeerInfo(packet.getClientKey(), username));
        if (!MessageDigest.isEqual(keys.computeIntegrityDigest(), packet.getSignature())) {
            throw new IllegalArgumentException("Invalid key signature");
        }
        return keys;
    }
}

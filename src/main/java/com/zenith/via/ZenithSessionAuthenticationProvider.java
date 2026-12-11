package com.zenith.via;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.protocols.v26_3to26_4.crypto.ConnectionCiphers;
import com.viaversion.viaversion.protocols.v26_3to26_4.provider.SessionAuthenticationProvider;
import com.zenith.feature.api.sessionserver.SessionServerApi;
import com.zenith.network.server.ServerSession;
import io.netty.util.AttributeKey;

import javax.crypto.SecretKey;

public class ZenithSessionAuthenticationProvider implements SessionAuthenticationProvider {
    private record Redirect(String serverHash, String sessionHash) {}
    private static final AttributeKey<Redirect> REDIRECT = AttributeKey.valueOf(ZenithSessionAuthenticationProvider.class, "redirect");

    @Override
    public boolean isSupported() {
        return true;
    }

    @Override
    public void redirectSessionCheck(UserConnection connection, String serverHash, String sessionHash) {
        if (connection.isClientSide() || connection.getChannel().attr(REDIRECT).setIfAbsent(new Redirect(serverHash, sessionHash)) != null) {
            throw new IllegalStateException("Unexpected session authentication redirect");
        }
    }

    public static String enableEncryption(ServerSession session, SecretKey key) {
        var serverHash = SessionServerApi.INSTANCE.getSharedSecret(session.getServerId(), session.getKeyPair().getPublic(), key);
        var redirect = session.getChannel().attr(REDIRECT).getAndSet(null);
        if (redirect == null) {
            session.enableEncryption(key);
            return serverHash;
        }
        if (!serverHash.equals(redirect.serverHash())) {
            throw new IllegalStateException("Session authentication hash mismatch");
        }
        // ViaVersion replaces these handlers as soon as its synthetic legacy key packet returns.
        session.enableEncryption(key, ConnectionCiphers.DECRYPT_HANDLER, ConnectionCiphers.ENCRYPT_HANDLER);
        return redirect.sessionHash();
    }
}

package com.zenith.via;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.protocols.v26_3to26_4.provider.SessionAuthenticationProvider;
import io.netty.channel.Channel;
import io.netty.util.AttributeKey;

public class ZenithSessionAuthenticationProvider implements SessionAuthenticationProvider {
    private record Redirect(String serverHash, String sessionHash) {}
    private static final AttributeKey<Redirect> REDIRECT = AttributeKey.valueOf(ZenithSessionAuthenticationProvider.class, "redirect");

    @Override
    public boolean isSupported() {
        return true;
    }

    @Override
    public void redirectSessionCheck(UserConnection connection, String serverHash, String sessionHash) {
        if (connection.isClientSide()) {
            throw new IllegalStateException("Unexpected client-side session authentication redirect");
        }
        redirectSessionCheck(connection.getChannel(), serverHash, sessionHash);
    }

    static void redirectSessionCheck(Channel channel, String serverHash, String sessionHash) {
        if (channel.attr(REDIRECT).setIfAbsent(new Redirect(serverHash, sessionHash)) != null) {
            throw new IllegalStateException("Unexpected session authentication redirect");
        }
    }

    public static String sessionHash(Channel channel, String serverHash) {
        var redirect = channel.attr(REDIRECT).getAndSet(null);
        if (redirect == null) {
            return serverHash;
        }
        if (!serverHash.equals(redirect.serverHash())) {
            throw new IllegalStateException("Session authentication hash mismatch");
        }
        return redirect.sessionHash();
    }
}

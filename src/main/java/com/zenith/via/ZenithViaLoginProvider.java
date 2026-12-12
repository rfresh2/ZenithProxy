package com.zenith.via;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.protocols.v26_3to26_4.crypto.SessionKeys26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.provider.ConnectionOptionsProvider;
import com.viaversion.viaversion.protocols.v26_3to26_4.provider.KeyExchangeProvider;
import com.viaversion.viaversion.protocols.v26_3to26_4.provider.LegacyKeyExchangeProvider;
import com.zenith.feature.api.sessionserver.SessionServerApi;
import com.zenith.network.client.ClientSession;
import com.zenith.util.config.Config;
import io.netty.util.AttributeKey;

import javax.crypto.Cipher;
import java.security.GeneralSecurityException;

import static com.zenith.Globals.CONFIG;
import static com.zenith.Globals.EXECUTOR;
import static com.zenith.util.DisconnectMessages.AUTH_REQUIRED;
import static java.util.Objects.requireNonNull;

public class ZenithViaLoginProvider implements KeyExchangeProvider, LegacyKeyExchangeProvider, ConnectionOptionsProvider {
    private static final AttributeKey<SessionKeys26_4> PENDING_KEYS = AttributeKey.valueOf(ZenithViaLoginProvider.class, "keys");

    @Override
    public void handleKeyExchange(UserConnection connection, KeyExchange exchange) {
        var channel = connection.getChannel();
        var session = channel.pipeline().get(ClientSession.class);
        var keys = exchange.sessionKeys();
        if (channel.attr(PENDING_KEYS).setIfAbsent(keys) != null) {
            throw new IllegalStateException("Duplicate key exchange");
        }
        authenticate(session, exchange.shouldAuthenticate(), keys.authenticationDigest(), exchange::sendResponse);
    }

    @Override
    public void handleKeyExchange(UserConnection connection, LegacyKeyExchange exchange) {
        var session = connection.getChannel().pipeline().get(ClientSession.class);
        authenticate(session, exchange.shouldAuthenticate(), exchange.serverHash(), () -> {
            exchange.sendResponse();
            session.enableEncryption(exchange.secretKey());
        });
    }

    private void authenticate(ClientSession session, boolean shouldAuthenticate, String hash, Runnable respond) {
        if (!shouldAuthenticate) {
            respond.run();
            return;
        }
        if (CONFIG.authentication.accountType == Config.Authentication.AccountType.OFFLINE) {
            session.disconnect(AUTH_REQUIRED);
            return;
        }
        var profile = session.getProfile();
        var token = session.getAccessToken();
        if (profile == null || token == null) {
            session.disconnect("No Profile or Access Token provided.");
            return;
        }
        var channel = session.getChannel();
        EXECUTOR.execute(() -> {
            try {
                SessionServerApi.INSTANCE.joinServer(profile.getId(), token, hash);
            } catch (Exception e) {
                session.disconnect("Login failed: Authentication service unavailable.", e);
                return;
            }
            channel.eventLoop().execute(() -> {
                if (!channel.isActive()) return;
                try {
                    respond.run();
                } catch (Exception e) {
                    session.disconnect("Failed to send key exchange response.", e);
                }
            });
        });
    }

    // ViaBackwards sends the acknowledgement between these callbacks using the old outbound settings.
    @Override
    public void applyInbound(UserConnection connection, byte options, int compressionThreshold) {
        var channel = connection.getChannel();
        var session = channel.pipeline().get(ClientSession.class);
        if ((options & ENCRYPTION) != 0) {
            var keys = requireNonNull(channel.attr(PENDING_KEYS).get(), "Encryption requested before key exchange");
            try {
                session.enableInboundEncryption(keys.clientboundCipher(Cipher.DECRYPT_MODE));
            } catch (GeneralSecurityException e) {
                throw new IllegalStateException("Failed to initialize decryption", e);
            }
        }
        if ((options & COMPRESSION) != 0) {
            session.enableInboundCompression(compressionThreshold, CONFIG.client.compressionLevel, false);
        }
    }

    @Override
    public void applyOutbound(UserConnection connection, byte options, int compressionThreshold) {
        var channel = connection.getChannel();
        var session = channel.pipeline().get(ClientSession.class);
        if ((options & ENCRYPTION) != 0) {
            var keys = requireNonNull(channel.attr(PENDING_KEYS).getAndSet(null), "Encryption requested before key exchange");
            try {
                session.enableOutboundEncryption(keys.serverboundCipher(Cipher.ENCRYPT_MODE));
            } catch (GeneralSecurityException e) {
                throw new IllegalStateException("Failed to initialize encryption", e);
            }
        }
        if ((options & COMPRESSION) != 0) {
            session.enableOutboundCompression(compressionThreshold, CONFIG.client.compressionLevel);
        }
    }
}

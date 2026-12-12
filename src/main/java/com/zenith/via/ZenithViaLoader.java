package com.zenith.via;

import com.viaversion.viabackwards.protocol.v1_20_5to1_20_3.provider.TransferProvider;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.platform.ViaPlatformLoader;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.protocol.version.VersionProvider;
import com.viaversion.viaversion.protocols.v26_3to26_4.provider.ConnectionOptionsProvider;
import com.viaversion.viaversion.protocols.v26_3to26_4.provider.KeyExchangeProvider;
import com.viaversion.viaversion.protocols.v26_3to26_4.provider.LegacyKeyExchangeProvider;
import com.viaversion.viaversion.protocols.v26_3to26_4.provider.SessionAuthenticationProvider;
import com.zenith.Proxy;
import org.geysermc.mcprotocollib.protocol.codec.MinecraftCodec;

import static com.zenith.Globals.*;

public class ZenithViaLoader implements ViaPlatformLoader {

    @Override
    public void load() {
        Via.getManager().getProviders().use(SessionAuthenticationProvider.class, new ZenithSessionAuthenticationProvider());
        var loginProvider = new ZenithViaLoginProvider();
        Via.getManager().getProviders().use(KeyExchangeProvider.class, loginProvider);
        Via.getManager().getProviders().use(LegacyKeyExchangeProvider.class, loginProvider);
        Via.getManager().getProviders().use(ConnectionOptionsProvider.class, loginProvider);
        Via.getManager().getProviders().use(VersionProvider.class, (connection) ->
            connection.isClientSide()
                ? ProtocolVersion.getProtocol(CONFIG.client.viaversion.protocolVersion)
                : ProtocolVersion.getProtocol(MinecraftCodec.CODEC.getProtocolVersion()));
        Via.getManager().getProviders().use(TransferProvider.class, (connection, host, port) -> {
            if (connection.isClientSide()) {
                CLIENT_LOG.info("ViaVersion requested client transfer to {}:{}", host, port);
                Proxy.getInstance().disconnect();
                Proxy.getInstance().connect(host, port);
            } else {
                SERVER_LOG.info("ViaVersion requested server connection transfer to {}:{}", host, port);
                SERVER_LOG.info("...but we can't transfer players");
                // ???
            }
        });
    }

    @Override
    public void unload() {

    }
}

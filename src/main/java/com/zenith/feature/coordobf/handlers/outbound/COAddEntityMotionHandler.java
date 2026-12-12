package com.zenith.feature.coordobf.handlers.outbound;

import com.zenith.cache.data.entity.EntityStandard;
import com.zenith.module.impl.CoordObfuscation;
import com.zenith.network.codec.PacketHandler;
import com.zenith.network.server.ServerSession;
import org.geysermc.mcprotocollib.protocol.data.game.entity.type.EntityType;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.ClientboundAddEntityMotionPacket;

import static com.zenith.Globals.CACHE;
import static com.zenith.Globals.MODULE;

public class COAddEntityMotionHandler implements PacketHandler<ClientboundAddEntityMotionPacket, ServerSession> {
    @Override
    public ClientboundAddEntityMotionPacket apply(final ClientboundAddEntityMotionPacket packet, final ServerSession session) {
        var entity = CACHE.getEntityCache().get(packet.getId());
        var coordObf = MODULE.get(CoordObfuscation.class);
        if (entity == null && !coordObf.getSpectatorEntityIds().contains(packet.getId())) return null;
        if (entity instanceof EntityStandard e) {
            if (e.getEntityType() == EntityType.EYE_OF_ENDER) {
                return null;
            }
        }
        return packet;
    }
}

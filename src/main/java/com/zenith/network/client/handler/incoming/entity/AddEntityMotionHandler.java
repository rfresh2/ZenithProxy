package com.zenith.network.client.handler.incoming.entity;

import com.zenith.Proxy;
import com.zenith.network.client.ClientSession;
import com.zenith.network.codec.ClientEventLoopPacketHandler;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.ClientboundAddEntityMotionPacket;

import static com.zenith.Globals.BOT;
import static com.zenith.Globals.CACHE;

public class AddEntityMotionHandler implements ClientEventLoopPacketHandler<ClientboundAddEntityMotionPacket, ClientSession> {
    @Override
    public boolean applyAsync(ClientboundAddEntityMotionPacket packet, ClientSession session) {
        var impulse = packet.getImpulse();
        if (packet.getId() == CACHE.getPlayerCache().getEntityId()) {
            if (!Proxy.getInstance().hasActivePlayer()) {
                BOT.getVelocity().add(impulse.getX(), impulse.getY(), impulse.getZ());
            }
        } else {
            var entity = CACHE.getEntityCache().get(packet.getId());
            if (entity != null) {
                entity.setVelX(entity.getVelX() + impulse.getX())
                    .setVelY(entity.getVelY() + impulse.getY())
                    .setVelZ(entity.getVelZ() + impulse.getZ());
            }
        }
        return true;
    }
}

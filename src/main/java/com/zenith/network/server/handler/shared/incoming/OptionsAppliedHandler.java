package com.zenith.network.server.handler.shared.incoming;

import com.zenith.network.UserAuthTask;
import com.zenith.network.codec.PacketHandler;
import com.zenith.network.server.ServerSession;
import org.geysermc.mcprotocollib.protocol.packet.login.serverbound.ServerboundOptionsAppliedPacket;

import static com.zenith.Globals.CONFIG;

public class OptionsAppliedHandler implements PacketHandler<ServerboundOptionsAppliedPacket, ServerSession> {
    @Override
    public ServerboundOptionsAppliedPacket apply(ServerboundOptionsAppliedPacket packet, ServerSession session) {
        if (session.getLoginState() != ServerSession.LoginState.WAITING_FOR_OPTIONS) {
            session.disconnect("Unexpected options acknowledgement");
            return null;
        }
        session.setLoginState(ServerSession.LoginState.VERIFYING);
        if (!session.getLoginOptions().applyAcknowledged(session, packet, CONFIG.server.compressionLevel)) {
            return null;
        }
        UserAuthTask.finishLogin(session);
        return null;
    }
}

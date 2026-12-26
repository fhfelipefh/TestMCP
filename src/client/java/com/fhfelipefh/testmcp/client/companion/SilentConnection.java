package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.client.mixin.ConnectionAccessor;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;

public class SilentConnection extends Connection {

    public SilentConnection() {
        super(PacketFlow.SERVERBOUND);
        ((ConnectionAccessor) this).testmcp$setChannel(new EmbeddedChannel());
    }

    @Override
    public <T extends PacketListener> void setupInboundProtocol(ProtocolInfo<T> protocol, T listener) {
    }

    @Override
    public void send(Packet<?> packet, ChannelFutureListener listener, boolean flush) {
    }

    @Override
    public void flushChannel() {
    }
}

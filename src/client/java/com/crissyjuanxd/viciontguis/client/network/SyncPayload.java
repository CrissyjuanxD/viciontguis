package com.crissyjuanxd.viciontguis.client.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Canal de ida y vuelta con el plugin. Lo que no cabe en un paquete viaja en varias partes. */
public record SyncPayload(String type, int part, int parts, String body) implements CustomPayload {

    public static final CustomPayload.Id<SyncPayload> ID = new CustomPayload.Id<>(Identifier.of("viciontguis", "sync"));

    public static final PacketCodec<RegistryByteBuf, SyncPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.string(64), SyncPayload::type,
            PacketCodecs.VAR_INT, SyncPayload::part,
            PacketCodecs.VAR_INT, SyncPayload::parts,
            PacketCodecs.string(1048576), SyncPayload::body,
            SyncPayload::new
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}

package fr.citizen.magie;

import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Serveur → client : les magies du monde du joueur et celles qu'il peut traverser. */
public record ZonesPayload(CompoundTag donnees) implements CustomPacketPayload {
    public static final Type<ZonesPayload> TYPE = new Type<>(CitizenMagie.id("zones"));
    public static final StreamCodec<ByteBuf, ZonesPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.COMPOUND_TAG, ZonesPayload::donnees, ZonesPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

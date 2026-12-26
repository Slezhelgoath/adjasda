package com.vcorp.concierto;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/** activo=false detiene el show en el cliente. */
public record ShowPayload(boolean activo, BlockPos centro, List<String> cantantes) implements CustomPayload {
    public static final CustomPayload.Id<ShowPayload> ID =
            new CustomPayload.Id<>(Identifier.of(VCorpConcierto.MOD_ID, "show"));

    public static final PacketCodec<RegistryByteBuf, ShowPayload> CODEC = PacketCodec.of(
            (p, buf) -> {
                buf.writeBoolean(p.activo());
                buf.writeBlockPos(p.centro());
                buf.writeVarInt(p.cantantes().size());
                for (String s : p.cantantes()) buf.writeString(s);
            },
            buf -> {
                boolean activo = buf.readBoolean();
                BlockPos centro = buf.readBlockPos();
                int n = buf.readVarInt();
                List<String> nombres = new ArrayList<>();
                for (int i = 0; i < n; i++) nombres.add(buf.readString());
                return new ShowPayload(activo, centro, nombres);
            });

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}

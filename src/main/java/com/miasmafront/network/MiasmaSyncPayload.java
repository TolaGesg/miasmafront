package com.miasmafront.network;

import com.miasmafront.MiasmaFront;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 -> 客户端 毒雾与蚀骨毒暴状态同步包
 */
public record MiasmaSyncPayload(
        float exposure,
        int effectiveLevel,
        int globalLevel,
        int purifierStrength,
        double miasmaHeight,
        int currentDay,
        boolean stormActive,
        boolean detectorActive,
        boolean stormWarningDay,
        int maskOverloadMult
) implements CustomPacketPayload {

    public static final Type<MiasmaSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MiasmaFront.MODID, "miasma_sync"));

    public static final StreamCodec<ByteBuf, MiasmaSyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public MiasmaSyncPayload decode(ByteBuf buf) {
            return new MiasmaSyncPayload(
                    ByteBufCodecs.FLOAT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.DOUBLE.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf)
            );
        }

        @Override
        public void encode(ByteBuf buf, MiasmaSyncPayload p) {
            ByteBufCodecs.FLOAT.encode(buf, p.exposure());
            ByteBufCodecs.VAR_INT.encode(buf, p.effectiveLevel());
            ByteBufCodecs.VAR_INT.encode(buf, p.globalLevel());
            ByteBufCodecs.VAR_INT.encode(buf, p.purifierStrength());
            ByteBufCodecs.DOUBLE.encode(buf, p.miasmaHeight());
            ByteBufCodecs.VAR_INT.encode(buf, p.currentDay());
            ByteBufCodecs.BOOL.encode(buf, p.stormActive());
            ByteBufCodecs.BOOL.encode(buf, p.detectorActive());
            ByteBufCodecs.BOOL.encode(buf, p.stormWarningDay());
            ByteBufCodecs.VAR_INT.encode(buf, p.maskOverloadMult());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

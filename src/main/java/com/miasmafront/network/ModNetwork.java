package com.miasmafront.network;

import com.miasmafront.client.ClientMiasmaState;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * 注册网络数据包处理器
 */
public class ModNetwork {

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(
                MiasmaSyncPayload.TYPE,
                MiasmaSyncPayload.STREAM_CODEC,
                ModNetwork::handleSyncOnClient
        );
    }

    private static void handleSyncOnClient(MiasmaSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientMiasmaState.update(
                payload.exposure(),
                payload.effectiveLevel(),
                payload.globalLevel(),
                payload.purifierStrength(),
                payload.miasmaHeight(),
                payload.currentDay(),
                payload.stormActive(),
                payload.detectorActive(),
                payload.stormWarningDay(),
                payload.maskOverloadMult()
        ));
    }
}

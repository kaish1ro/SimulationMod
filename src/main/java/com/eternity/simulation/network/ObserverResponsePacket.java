package com.eternity.simulation.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Сервер → Клиент: ответ NPC (или ошибка).
 *
 * @param response      текст ответа; пустая строка при ошибке Ollama
 * @param isError       true — ошибка (Ollama не ответила или игрок ещё ждёт)
 * @param closeAfter    true — экран должен закрыться сам через ~3 секунды после отображения
 * @param nextQuestions только для fallback-режима: варианты вопросов следующего шага
 *                      сценария (кнопки на клиенте); пуст в LLM-режиме
 */
public record ObserverResponsePacket(String response, boolean isError, boolean closeAfter,
                                     java.util.List<String> nextQuestions) {

    /** Обратная совместимость: без авто-закрытия. */
    public ObserverResponsePacket(String response, boolean isError) {
        this(response, isError, false, java.util.List.of());
    }

    /** Обратная совместимость: без fallback-вопросов (LLM-режим). */
    public ObserverResponsePacket(String response, boolean isError, boolean closeAfter) {
        this(response, isError, closeAfter, java.util.List.of());
    }

    public static void encode(ObserverResponsePacket msg, FriendlyByteBuf buf) {
        buf.writeUtf(msg.response, 4096);
        buf.writeBoolean(msg.isError);
        buf.writeBoolean(msg.closeAfter);
        buf.writeCollection(msg.nextQuestions, (b, s) -> b.writeUtf(s, 500));
    }

    public static ObserverResponsePacket decode(FriendlyByteBuf buf) {
        return new ObserverResponsePacket(buf.readUtf(4096), buf.readBoolean(), buf.readBoolean(),
                buf.readList(b -> b.readUtf(500)));
    }

    public static void handle(ObserverResponsePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
                net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
                if (mc.screen instanceof com.eternity.simulation.screen.ObserverDialogScreen screen) {
                    screen.receiveResponse(msg.response, msg.isError, msg.closeAfter, msg.nextQuestions);
                }
            })
        );
        ctx.get().setPacketHandled(true);
    }
}

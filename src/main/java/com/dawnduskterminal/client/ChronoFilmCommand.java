package com.dawnduskterminal.client;

import com.mojang.brigadier.Command;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/** 允许玩家指定下一次进出晨昏线时播放高塔恶魂短片。 */
final class ChronoFilmCommand {
    private static boolean queued;

    private ChronoFilmCommand() {}

    static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher()
                .register(Commands.literal("ddtfilm")
                        .then(Commands.literal("next").executes(context -> {
                            queued = true;
                            context.getSource()
                                    .sendSuccess(
                                            () -> Component.translatable("commands.dawnduskterminal.film.next"), false);
                            return Command.SINGLE_SUCCESS;
                        })));
    }

    static boolean consume() {
        boolean requested = queued;
        queued = false;
        return requested;
    }

    static void clear() {
        queued = false;
    }
}

package dev.mathcraft.disaster;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/** Kleine Hilfe: Nachricht an alle Spieler. */
final class Messages {
    private Messages() {
    }

    static void broadcast(ServerLevel level, String text) {
        level.getServer().getPlayerList().broadcastSystemMessage(Component.literal(text), false);
    }
}

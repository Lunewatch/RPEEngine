package net.lunewatch.rpg.dev.handlers;

import net.lunewatch.rpg.dev.ModStats;
import net.lunewatch.rpg.dev.attachments.TestAttachment;
import net.lunewatch.rpg.statengine.StatEngine;
import net.lunewatch.rpg.statengine.StatType;
import net.minecraft.world.entity.player.Player;

public class TestAttachmentHandler {
    public static void register(StatEngine statEngine) {
        statEngine.registerTickHandler(TestAttachmentHandler::tick);
        statEngine.registerResetHandler(TestAttachmentHandler::reset);
    }

    public static boolean tick(Player player) {
        StatType<TestAttachment> test = ModStats.TEST;
        test.set(player, new TestAttachment(test.get(player).value() + 1));
        return true;
    }

    public static boolean reset(Player player) {
        StatType<TestAttachment> test = ModStats.TEST;
        test.set(player, new TestAttachment(0));
        return true;
    }
}

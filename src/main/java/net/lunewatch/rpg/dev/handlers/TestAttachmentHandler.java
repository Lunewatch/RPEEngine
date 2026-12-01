package net.lunewatch.rpg.dev.handlers;

import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.api.stat.Stats;
import net.lunewatch.rpg.dev.ModStats;
import net.lunewatch.rpg.dev.attachments.TestAttachment;
import net.lunewatch.rpg.api.stat.StatTickContext;
import net.lunewatch.rpg.api.stat.StatType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

public class TestAttachmentHandler {
    public static final TestAttachmentHandler INSTANCE = new TestAttachmentHandler();

    private TestAttachmentHandler() {}

    public void register() {
        Stats.engine().registerTickHandler(this::tick);
        Stats.engine().registerResetHandler(this::reset);

        Stats.engine().bindStat(ModStats.TEST, Identifier.fromNamespaceAndPath(RPGEngine.MODID, "test/value"),
                (s, v) -> s.withValue((int) v));
    }

    public boolean tick(StatTickContext ctx) {
        StatType<TestAttachment> test = ModStats.TEST;
        Player player = ctx.player();
        test.set(player, Stats.engine().apply(player, test));
        return true;
    }

    public boolean reset(Player player) {
        StatType<TestAttachment> test = ModStats.TEST;
        test.set(player, new TestAttachment(0));
        return true;
    }
}

package net.lunewatch.rpg.dev;

import net.lunewatch.rpg.RPGEngine;
import net.lunewatch.rpg.dev.attachments.TestAttachment;
import net.lunewatch.rpg.statengine.StatRegistry;
import net.lunewatch.rpg.statengine.StatType;

public final class ModStats {
    private ModStats() {}

    public static final StatRegistry STATS = new StatRegistry(RPGEngine.MODID);  // must be first

    public static final StatType<TestAttachment> TEST =
            STATS.synced("test_attachment", () -> new TestAttachment(0),
                    TestAttachment.CODEC, TestAttachment.STREAM_CODEC, true);
}
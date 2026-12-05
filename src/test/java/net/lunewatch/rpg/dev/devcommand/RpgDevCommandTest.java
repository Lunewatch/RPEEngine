package net.lunewatch.rpg.dev.devcommand;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import net.minecraft.commands.CommandSourceStack;
import org.junit.jupiter.api.Test;

class RpgDevCommandTest {
    @Test
    void setGoldAcceptsNonnegativeDecimalsAndRejectsInvalidAmounts() {
        CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        dispatcher.register(RpgDevCommand.setGoldCommand());
        assertComplete(dispatcher, "setgold 0");
        assertComplete(dispatcher, "setgold 12.5");
        assertIncomplete(dispatcher, "setgold -1");
        assertIncomplete(dispatcher, "setgold");
        assertIncomplete(dispatcher, "setgold not_a_number");
    }

    private static void assertComplete(CommandDispatcher<CommandSourceStack> dispatcher, String command) {
        ParseResults<CommandSourceStack> result = dispatcher.parse(command, null);
        assertFalse(result.getReader().canRead(), command);
        assertNotNull(result.getContext().getCommand(), command);
    }

    private static void assertIncomplete(CommandDispatcher<CommandSourceStack> dispatcher, String command) {
        ParseResults<CommandSourceStack> result = dispatcher.parse(command, null);
        assertTrue(result.getReader().canRead() || result.getContext().getCommand() == null, command);
    }
}

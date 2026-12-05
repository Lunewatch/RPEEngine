package net.lunewatch.rpg.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundResetScorePacket;
import net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetScorePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A per-player sidebar scoreboard that is delivered entirely with packets.
 *
 * <h2>Overview</h2>
 * <p>Vanilla has a single, server-wide scoreboard, so every player sees the same sidebar. This
 * class bypasses that: it builds a detached {@link Objective} and sends the relevant packets
 * straight to individual clients. Nothing is ever registered on the real server
 * {@link Scoreboard}, so commands, datapacks and other mods cannot see or interfere with it,
 * and each player can see different content.</p>
 *
 * <h2>Defining a board</h2>
 * <p>Boards are created with {@link #builder()}. Lines are declared top to bottom, and the
 * handler computes the underlying scores itself, so you never deal with line numbers. Every
 * line is either a fixed {@link Component} or a function of the viewing {@link ServerPlayer},
 * which is how per-player content (health, level, quests) is produced.</p>
 *
 * <pre>{@code
 * ScoreboardHandler sb = ScoreboardHandler.builder()
 *     .title(Component.literal("My RPG").withStyle(ChatFormatting.GOLD))
 *     .line(p -> Component.literal("HP: " + hp(p)))
 *     .blank()
 *     .lines(p -> questLines(p))           // 0..n lines, count may change
 *     .line(Component.literal("play.example.net"))
 *     .refreshEvery(10)                    // auto-update every 10 ticks
 *     .build();
 *
 * sb.show(player);      // start displaying
 * sb.update(player);    // force a refresh for one player
 * sb.hide(player);      // stop displaying
 * }</pre>
 *
 * <h2>Player separation</h2>
 * <p>An instance keeps independent state for every viewer. All public methods that act on a
 * board take the {@link ServerPlayer} they apply to, and none of them affect other players. The
 * same handler instance can be shown to any number of players at once, and different handler
 * instances can be shown to different players.</p>
 *
 * <h2>Update behaviour</h2>
 * <ul>
 *   <li>Only lines whose {@link Component} changed since the last send are transmitted.</li>
 *   <li>If the number of lines changes, every line is re-sent, because scores are derived
 *       from the line count.</li>
 *   <li>Lines that disappeared are removed with reset packets.</li>
 *   <li>The title is re-sent only when it changed.</li>
 * </ul>
 *
 * <h2>Lifecycle</h2>
 * <p>The first call to {@link Builder#build()} registers listeners on the NeoForge event bus
 * for server ticks (auto-refresh), player logout (state cleanup) and server stop (reset of
 * static state). No manual setup is required.</p>
 *
 * <h2>Limits and caveats</h2>
 * <ul>
 *   <li>A client has exactly one sidebar. Showing a handler to a player hides whichever
 *       {@code ScoreboardHandler} they were previously seeing.</li>
 *   <li>Vanilla renders at most {@value #MAX_LINES} lines. Extra lines are silently dropped.</li>
 *   <li>The score numbers are hidden using {@link BlankFormat}.</li>
 *   <li>All methods must be called on the server thread.</li>
 *   <li>This class is server-side only. Do not reference it from client-only code.</li>
 * </ul>
 *
 * @see Builder
 */
public final class ScoreboardHandler {
    /** Maximum number of lines the vanilla sidebar will display. */
    private static final int MAX_LINES = 15;

    /** Source of unique objective names so several handlers never collide on a client. */
    private static final AtomicInteger IDS = new AtomicInteger();

    /**
     * The handler each player currently sees. Needed because a client only has one sidebar, so
     * showing a new handler must first hide the old one.
     */
    private static final Map<UUID, ScoreboardHandler> ACTIVE = new HashMap<>();

    /** Global server tick counter used to schedule per-handler auto-refresh. */
    private static int tickCounter;

    /** Whether the event listeners have been registered yet. */
    private static boolean initialized;

    /** Name of this handler's objective as known to clients. Unique per instance. */
    private final String objectiveName = "rpg_sb" + IDS.incrementAndGet();

    /** Produces the board title for a given viewer. */
    private final Function<ServerPlayer, Component> title;

    /** Line producers in display order, top to bottom. Each may return zero or more lines. */
    private final List<Function<ServerPlayer, List<Component>>> sources;

    /** Auto-refresh interval in ticks, or {@code 0} for manual updates only. */
    private final int refreshTicks;

    /** Per-player state for everyone currently viewing this handler. */
    private final Map<UUID, View> views = new HashMap<>();

    /**
     * Mutable record of what one player's client currently displays for this handler. Used to
     * compute which packets need to be sent on the next update.
     */
    private static final class View {
        /** Detached objective instance whose state mirrors what the client has. */
        final Objective objective;
        /** Last title sent to the client. */
        Component title;
        /** Last line components sent to the client, top to bottom. */
        List<Component> lines = List.of();

        View(Objective objective, Component title) {
            this.objective = objective;
            this.title = title;
        }
    }

    private ScoreboardHandler(Function<ServerPlayer, Component> title,
                              List<Function<ServerPlayer, List<Component>>> sources, int refreshTicks) {
        this.title = title;
        this.sources = List.copyOf(sources);
        this.refreshTicks = refreshTicks;
    }

    /**
     * Starts defining a new scoreboard.
     *
     * @return a fresh {@link Builder}
     */
    public static Builder builder() { return new Builder(); }

    // ------------------------------------------------------------------ public API

    /**
     * Displays this board to a player.
     *
     * <p>If the player is already seeing a different {@code ScoreboardHandler}, that one is
     * hidden first. If the player is already seeing <em>this</em> handler, it is rebuilt from
     * scratch. The board is fully populated before this method returns.</p>
     *
     * @param player the player who should see the board
     */
    public void show(ServerPlayer player) {
        ScoreboardHandler previous = ACTIVE.get(player.getUUID());
        if (previous != null) previous.hide(player);

        Component t = title.apply(player);
        Objective obj = new Objective(new Scoreboard(), objectiveName, ObjectiveCriteria.DUMMY, t,
            ObjectiveCriteria.RenderType.INTEGER, false, BlankFormat.INSTANCE);
        View view = new View(obj, t);
        views.put(player.getUUID(), view);
        ACTIVE.put(player.getUUID(), this);

        send(player, new ClientboundSetObjectivePacket(obj, ClientboundSetObjectivePacket.METHOD_ADD));
        send(player, new ClientboundSetDisplayObjectivePacket(DisplaySlot.SIDEBAR, obj));
        syncLines(player, view);
    }

    /**
     * Removes this board from a player's screen and forgets their state.
     *
     * <p>Does nothing if the player was not viewing this handler.</p>
     *
     * @param player the player whose board should be removed
     */
    public void hide(ServerPlayer player) {
        View view = views.remove(player.getUUID());
        ACTIVE.remove(player.getUUID(), this);
        if (view != null) {
            send(player, new ClientboundSetObjectivePacket(view.objective, ClientboundSetObjectivePacket.METHOD_REMOVE));
        }
    }

    /**
     * Re-evaluates the title and every line for one player and sends only what changed.
     *
     * <p>Does nothing if this board is not currently shown to the player, so it is always safe
     * to call. Use this after a stat the board depends on changes (damage taken, gold earned,
     * quest progress) when {@link Builder#refreshEvery(int)} is not enough or not enabled.</p>
     *
     * @param player the player whose view should be refreshed
     */
    public void update(ServerPlayer player) {
        View view = views.get(player.getUUID());
        if (view == null) return;

        Component t = title.apply(player);
        if (!t.equals(view.title)) {
            view.title = t;
            view.objective.setDisplayName(t);
            send(player, new ClientboundSetObjectivePacket(view.objective, ClientboundSetObjectivePacket.METHOD_CHANGE));
        }
        syncLines(player, view);
    }

    /**
     * Tells whether this handler is currently displayed to a player.
     *
     * @param player the player to check
     * @return {@code true} if {@link #show(ServerPlayer)} was called for them and they have not
     *         since been hidden, switched to another handler, or logged out
     */
    public boolean isShownTo(ServerPlayer player) { return views.containsKey(player.getUUID()); }

    // ------------------------------------------------------------------ internals

    /**
     * Computes the player's current lines and sends the minimal set of packets that brings the
     * client up to date.
     *
     * <p>Line {@code i} of {@code n} is sent with score {@code n - i}, so the first declared
     * line ends up on top. Owner names are {@code "line" + i}; the visible text is carried in
     * the packet's display component, so owner names are never shown.</p>
     *
     * @param player the viewer
     * @param view   that viewer's tracked state, updated in place
     */
    private void syncLines(ServerPlayer player, View view) {
        List<Component> now = new ArrayList<>();
        for (var source : sources) now.addAll(source.apply(player));
        if (now.size() > MAX_LINES) now = new ArrayList<>(now.subList(0, MAX_LINES));

        int n = now.size();
        int old = view.lines.size();
        boolean resendAll = n != old; // scores derive from count, so a size change shifts every score

        for (int i = 0; i < n; i++) {
            if (resendAll || !now.get(i).equals(view.lines.get(i))) {
                send(player, new ClientboundSetScorePacket("line" + i, objectiveName, n - i,
                    Optional.of(now.get(i)), Optional.of(BlankFormat.INSTANCE)));
            }
        }
        for (int i = n; i < old; i++) {
            send(player, new ClientboundResetScorePacket("line" + i, objectiveName));
        }
        view.lines = List.copyOf(now);
    }

    /** Sends a packet to a single player's connection. */
    private static void send(ServerPlayer player, Packet<?> packet) { player.connection.send(packet); }

    // ------------------------------------------------------------------ lifecycle

    /**
     * Registers the event listeners this class needs. Idempotent; called automatically by
     * {@link Builder#build()}.
     */
    private static synchronized void init() {
        if (initialized) return;
        initialized = true;
        NeoForge.EVENT_BUS.addListener(ScoreboardHandler::onTick);
        NeoForge.EVENT_BUS.addListener(ScoreboardHandler::onLogout);
        NeoForge.EVENT_BUS.addListener(ScoreboardHandler::onServerStopped);
    }

    /** Drives {@link Builder#refreshEvery(int)} for every active viewer. */
    private static void onTick(ServerTickEvent.Post e) {
        tickCounter++;
        if (ACTIVE.isEmpty()) return;
        for (var entry : new ArrayList<>(ACTIVE.entrySet())) {
            ScoreboardHandler h = entry.getValue();
            if (h.refreshTicks <= 0 || tickCounter % h.refreshTicks != 0) continue;
            ServerPlayer p = e.getServer().getPlayerList().getPlayer(entry.getKey());
            if (p != null) h.update(p);
        }
    }

    /** Drops a player's state when they disconnect so nothing leaks. */
    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        UUID id = e.getEntity().getUUID();
        ScoreboardHandler h = ACTIVE.remove(id);
        if (h != null) h.views.remove(id);
    }

    /** Clears static state so a singleplayer world reload starts clean. */
    private static void onServerStopped(ServerStoppedEvent e) {
        ACTIVE.clear();
    }

    // ------------------------------------------------------------------ builder

    /**
     * Fluent builder for {@link ScoreboardHandler}.
     *
     * <p>Lines are shown in the order the builder methods are called. A builder can be reused
     * to build several independent handlers, though each {@link #build()} snapshots the lines
     * declared so far.</p>
     */
    public static final class Builder {
        private Function<ServerPlayer, Component> title = p -> Component.empty();
        private final List<Function<ServerPlayer, List<Component>>> sources = new ArrayList<>();
        private int refresh = 0;

        private Builder() {}

        /**
         * Sets a fixed title shown at the top of the sidebar.
         *
         * @param c the title text
         * @return this builder
         */
        public Builder title(Component c) { this.title = p -> c; return this; }

        /**
         * Sets a title computed per viewer, re-evaluated on every update.
         *
         * @param f function from the viewing player to the title
         * @return this builder
         */
        public Builder title(Function<ServerPlayer, Component> f) { this.title = f; return this; }

        /**
         * Appends one fixed line.
         *
         * @param c the line text
         * @return this builder
         */
        public Builder line(Component c) { sources.add(p -> List.of(c)); return this; }

        /**
         * Appends one line computed per viewer, re-evaluated on every update.
         *
         * @param f function from the viewing player to the line text
         * @return this builder
         */
        public Builder line(Function<ServerPlayer, Component> f) { sources.add(p -> List.of(f.apply(p))); return this; }

        /**
         * Appends a variable-length section computed per viewer.
         *
         * <p>The function may return any number of lines, including none, and the count may
         * differ between updates and between players. Use it for conditional content such as an
         * active quest list or party members.</p>
         *
         * @param f function from the viewing player to the lines of this section, top to bottom
         * @return this builder
         */
        public Builder lines(Function<ServerPlayer, List<Component>> f) { sources.add(f); return this; }

        /**
         * Appends an empty spacer line.
         *
         * @return this builder
         */
        public Builder blank() { return line(Component.empty()); }

        /**
         * Enables automatic refreshing of every player currently viewing the board.
         *
         * @param ticks update interval in ticks (20 ticks = 1 second). {@code 0} or negative
         *              disables auto-refresh, meaning the board changes only when
         *              {@link ScoreboardHandler#update(ServerPlayer)} is called
         * @return this builder
         */
        public Builder refreshEvery(int ticks) { this.refresh = Math.max(0, ticks); return this; }

        /**
         * Creates the handler and, on first use, registers the shared event listeners.
         *
         * @return a new, independent {@link ScoreboardHandler}
         */
        public ScoreboardHandler build() {
            init();
            return new ScoreboardHandler(title, sources, refresh);
        }
    }
}
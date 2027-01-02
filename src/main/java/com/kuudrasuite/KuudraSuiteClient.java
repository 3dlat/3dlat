package com.kuudrasuite;

import com.kuudrasuite.config.KuudraConfig;
import com.kuudrasuite.feature.chat.AutoReply;
import com.kuudrasuite.feature.lastbreath.LastBreathTracker;
import com.kuudrasuite.feature.look.CustomSkins;
import com.kuudrasuite.feature.look.MobLooks;
import com.kuudrasuite.feature.run.PlayerHistory;
import com.kuudrasuite.feature.run.PlayerNotes;
import com.kuudrasuite.feature.run.PreTimes;
import com.kuudrasuite.feature.run.PullStats;
import com.kuudrasuite.feature.run.RunLog;
import com.kuudrasuite.feature.run.RunReporter;
import com.kuudrasuite.feature.run.Session;
import com.kuudrasuite.feature.run.TeamWatcher;
import com.kuudrasuite.feature.stun.PearlReminder;
import com.kuudrasuite.feature.weapon.WeaponRunes;
import com.kuudrasuite.integration.ChatParser;
import com.kuudrasuite.integration.HypixelApiClient;
import com.kuudrasuite.integration.LocationState;
import com.kuudrasuite.tracker.EntitySurvey;
import com.kuudrasuite.tracker.GrabReach;
import com.kuudrasuite.tracker.KuudraBossTracker;
import com.kuudrasuite.tracker.KuudraPhase;
import com.kuudrasuite.tracker.KuudraPhaseTracker;
import com.kuudrasuite.tracker.RendTracker;
import com.kuudrasuite.tracker.TentacleWatcher;
import com.kuudrasuite.ui.Chat;
import com.kuudrasuite.ui.DisclaimerScreen;
import com.kuudrasuite.ui.Draw;
import com.kuudrasuite.ui.SettingsScreen;
import com.kuudrasuite.ui.hud.HudCard;
import com.kuudrasuite.ui.hud.HudEditor;
import com.kuudrasuite.ui.hud.NumbersCard;
import com.kuudrasuite.ui.hud.TentacleCard;
import com.kuudrasuite.util.DebugLog;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Client entrypoint. Wires config, integrations, commands, cards and screens. */
public final class KuudraSuiteClient implements ClientModInitializer {
    public static final String MOD_ID = "kuudrasuite";
    /** The mod id cannot start with a digit, so the visible name and main command are kept apart from it. */
    private static final String COMMAND = "3dlat";
    private static final int TOP_PLAYERS = 10;
    private static final Logger LOGGER = LoggerFactory.getLogger(COMMAND);

    private static KuudraSuiteClient instance;

    private final Path folder = FabricLoader.getInstance().getConfigDir().resolve(MOD_ID);
    private final DebugLog debugLog = new DebugLog(folder, () -> KuudraConfig.get().kuudraDataLogging);
    private final HypixelApiClient hypixelApi = new HypixelApiClient(debugLog);
    private final ChatParser chatParser = new ChatParser();
    private final KuudraPhaseTracker phaseTracker = new KuudraPhaseTracker(debugLog);
    private final KuudraBossTracker bossTracker = new KuudraBossTracker();
    private final RendTracker rendTracker = new RendTracker(debugLog);
    private final PearlReminder pearlReminder = new PearlReminder(debugLog);
    private final TentacleWatcher tentacles = new TentacleWatcher(debugLog,
            new GrabReach(folder.resolve("tentacle.json")));
    private final EntitySurvey survey = new EntitySurvey(debugLog);
    private final PlayerHistory history = new PlayerHistory(folder.resolve("players.json"));
    private final PlayerNotes notes = new PlayerNotes(folder.resolve("notes.json"));
    private final RunReporter runReporter = new RunReporter(history, folder, bossTracker::tier);
    private final TeamWatcher teamWatcher = new TeamWatcher(history, notes);
    private final LastBreathTracker lastBreath = new LastBreathTracker(debugLog, runReporter::onLastBreath);
    private final WeaponRunes weaponRunes = new WeaponRunes(folder.resolve("weapons.json"));
    private final CustomSkins customSkins = new CustomSkins(folder.resolve("skins"));
    private final MobLooks mobLooks = new MobLooks(phaseTracker::phase,
            () -> bossTracker.found() ? bossTracker.health() / bossTracker.maxHealth() : 1, customSkins, tentacles);
    private final AutoReply autoReply = new AutoReply(folder.resolve("replies.json"),
            () -> Minecraft.getInstance().getUser().getName());
    private final PullStats pullStats = new PullStats(folder.resolve("solo_pulls.json"),
            () -> Minecraft.getInstance().getUser().getName());
    private final List<HudCard<?>> cards = List.of(teamWatcher.card(), lastBreath.card(),
            new NumbersCard("rend", "MY REND", 0.99F, 0.44F, this::rendLines,
                    rendLines("130.2M by 2", "49.8M", "93.6M", "48.2M", "12")),
            new NumbersCard("session", "SESSION", 0.99F, 0.9F, this::sessionLines,
                    sessionLines("24 (1 failed)", "62.7s", "54.2s", "41")),
            new TentacleCard(() -> KuudraConfig.get().tentacleWarning && tentacles.danger()),
            new NumbersCard("pace", "PACE", 0.99F, 0.03F, this::paceLines,
                    paceLines(new RunReporter.Pace(31.4, -1.8, 56.2), 55)),
            runReporter.card());

    /** A screen requested by a command; opened next tick so the chat screen can close first. */
    private Screen pendingScreen;
    private long tick;

    @Override
    public void onInitializeClient() {
        instance = this;
        KuudraConfig.load();
        hypixelApi.register();
        chatParser.register();
        lastBreath.register();
        weaponRunes.register();
        pearlReminder.register();
        // Location packets may arrive off the render thread; hand them over before touching tracker state.
        hypixelApi.addListener(location -> Minecraft.getInstance().execute(() -> phaseTracker.onLocation(location)));
        // Before the phase tracker, because the killing hit is worked out from the health the phase change forgets.
        chatParser.addListener(rendTracker::onChat);
        // Then the phase tracker, so the others already know the phase a line starts.
        chatParser.addListener(phaseTracker::onChat);
        chatParser.addListener(lastBreath::onChat);
        chatParser.addListener(runReporter::onChat);
        chatParser.addListener(pearlReminder::onChat);
        chatParser.addListener(tentacles::onChat);
        chatParser.addListener(line -> pullStats.onChat(line, System.currentTimeMillis()));
        chatParser.addListener(line -> {
            if (autoReplyOn()) {
                autoReply.onChat(line, tick, Util.getMillis());
            }
        });
        chatParser.addListener(line -> PlayerNotes.joined(line).stream().filter(name -> notes.get(name) != null)
                .forEach(name -> Chat.show(noteLine(name, notes.get(name)))));
        phaseTracker.addListener(rendTracker::onPhaseChange);
        phaseTracker.addListener(pearlReminder::onPhaseChange);
        phaseTracker.addListener(survey::onPhaseChange);
        phaseTracker.addListener(lastBreath::onPhaseChange);
        phaseTracker.addListener(runReporter::onPhaseChange);
        phaseTracker.addListener(teamWatcher::onPhaseChange);
        // Last, because the run that just ended still needs the tier.
        phaseTracker.addListener((previous, next) -> {
            if (next == KuudraPhase.NONE) {
                bossTracker.reset();
            }
        });
        for (final HudCard<?> card : cards) {
            HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, card.id()),
                    (graphics, delta) -> card.draw(graphics));
        }
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(command(COMMAND));
            dispatcher.register(command(MOD_ID));
        });
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> customSkins.load());
        ClientTickEvents.END_CLIENT_TICK.register(this::onEndTick);
        LOGGER.info("3dlat initialised");
    }

    public static Screen menu(final Screen parent) {
        return new SettingsScreen(parent, instance.history, instance.notes, instance.runReporter.pres(),
                instance.runReporter.runs(), instance.customSkins, instance.weaponRunes, instance::editor);
    }

    public static EntityRenderState changeLook(final EntityRenderState state, final Entity entity,
                                               final float partialTick) {
        return instance == null ? state : instance.mobLooks.change(state, entity, partialTick);
    }

    public static KuudraPhaseTracker phaseTracker() {
        return instance.phaseTracker;
    }

    public static RunReporter runReporter() {
        return instance.runReporter;
    }

    public static PlayerNotes notes() {
        return instance.notes;
    }

    public static LastBreathTracker lastBreath() {
        return instance.lastBreath;
    }

    public static PearlReminder pearlReminder() {
        return instance.pearlReminder;
    }

    private Screen editor(final Screen parent) {
        return new HudEditor(parent, cards);
    }

    public static PreTimes pres() {
        return instance.runReporter.pres();
    }

    public static RunLog runs() {
        return instance.runReporter.runs();
    }

    public static WeaponRunes weaponRunes() {
        return instance.weaponRunes;
    }

    public static CustomSkins customSkins() {
        return instance.customSkins;
    }

    public static TentacleWatcher tentacles() {
        return instance.tentacles;
    }

    public static PullStats pullStats() {
        return instance.pullStats;
    }

    private boolean betweenRuns() {
        final KuudraPhase phase = phaseTracker.phase();
        return phase != KuudraPhase.NONE && !phase.inRun();
    }

    private List<NumbersCard.Line> sessionLines() {
        final Session session = runReporter.session();
        return !KuudraConfig.get().sessionCard || session.isEmpty() || !betweenRuns() ? null
                : sessionLines(session.runs(), session.average(), session.best(), session.perHour());
    }

    private static List<NumbersCard.Line> sessionLines(final String runs, final String average, final String best,
                                                       final String hourly) {
        return List.of(new NumbersCard.Line("Runs", runs), new NumbersCard.Line("Average", average),
                new NumbersCard.Line("Best", best), new NumbersCard.Line("Per hour", hourly));
    }

    private List<NumbersCard.Line> paceLines() {
        final RunReporter.Pace pace = KuudraConfig.get().livePace ? runReporter.pace() : null;
        return pace == null ? null : paceLines(pace, KuudraConfig.get().targetSeconds);
    }

    private static List<NumbersCard.Line> paceLines(final RunReporter.Pace pace, final float target) {
        final List<NumbersCard.Line> lines = new ArrayList<>();
        lines.add(new NumbersCard.Line("Time", String.format(Locale.ROOT, "%.1fs", pace.seconds())));
        if (!Double.isNaN(pace.behind())) {
            // Adding zero turns -0.0 into 0.0.
            final double tenths = Math.round(pace.behind() * 10) / 10.0 + 0.0;
            lines.add(new NumbersCard.Line("Best run", String.format(Locale.ROOT, "%+.1fs", tenths),
                    tenths <= 0 ? Draw.GOOD : Draw.BAD));
        }
        if (!Double.isNaN(pace.expected())) {
            lines.add(new NumbersCard.Line("On for", String.format(Locale.ROOT, "%.1fs", pace.expected()),
                    target <= 0 ? Draw.TEXT : pace.expected() <= target ? Draw.GOOD : Draw.BAD));
        }
        if (target > 0) {
            lines.add(new NumbersCard.Line("Target", String.format(Locale.ROOT, "%.1fs", target),
                    pace.seconds() <= target ? Draw.TEXT : Draw.BAD));
        }
        return lines;
    }

    private List<NumbersCard.Line> rendLines() {
        return !KuudraConfig.get().rendCard || pullStats.isEmpty() || !betweenRuns() ? null
                : rendLines(pullStats.last(), pullStats.average(), pullStats.best(), pullStats.allTime(),
                        pullStats.pulls());
    }

    private static List<NumbersCard.Line> rendLines(final String last, final String average, final String best,
                                                    final String allTime, final String pulls) {
        return List.of(new NumbersCard.Line("Last", last), new NumbersCard.Line("Average alone", average),
                new NumbersCard.Line("Best alone", best), new NumbersCard.Line("Pulls", pulls),
                new NumbersCard.Line("All-time alone", allTime));
    }

    private LiteralArgumentBuilder<FabricClientCommandSource> command(final String name) {
        return ClientCommands.literal(name)
                .executes(context -> {
                    pendingScreen = menu(null);
                    return 1;
                })
                .then(ClientCommands.literal("hud").executes(context -> {
                    pendingScreen = editor(null);
                    return 1;
                }))
                .then(ClientCommands.literal("location").executes(context -> {
                    printLocation(context.getSource());
                    return 1;
                }))
                .then(replyCommand())
                .then(noteCommand())
                .then(ClientCommands.literal("tentacle").then(ClientCommands.literal("reset").executes(context -> {
                    tentacles.reach().forget();
                    context.getSource().sendFeedback(Chat.line(Component.translatable("kuudrasuite.tentacle.reset")));
                    return 1;
                })))
                .then(ClientCommands.literal("players")
                        .executes(context -> {
                            printPlayers(context.getSource());
                            return 1;
                        })
                        .then(ClientCommands.argument("name", StringArgumentType.word()).executes(context -> {
                            printPlayer(context.getSource(), StringArgumentType.getString(context, "name"));
                            return 1;
                        })));
    }

    /** Lists the automatic answers; "add brb tyt" and "remove brb" change them. */
    private LiteralArgumentBuilder<FabricClientCommandSource> replyCommand() {
        return ClientCommands.literal("reply")
                .executes(context -> {
                    if (!KuudraConfig.get().autoReply) {
                        context.getSource().sendFeedback(Chat.line(Component.translatable("kuudrasuite.reply.off")));
                    }
                    autoReply.all().forEach((word, answer) -> printReply(context.getSource(), word, answer));
                    return 1;
                })
                .then(ClientCommands.literal("add").then(ClientCommands.argument("word", StringArgumentType.string())
                        .then(ClientCommands.argument("answer", StringArgumentType.greedyString()).executes(context -> {
                            final String word = StringArgumentType.getString(context, "word");
                            final String answer = StringArgumentType.getString(context, "answer");
                            autoReply.set(word, answer);
                            printReply(context.getSource(), word, answer);
                            return 1;
                        }))))
                .then(ClientCommands.literal("remove").then(ClientCommands.argument("word",
                        StringArgumentType.greedyString()).executes(context -> {
                            final String word = StringArgumentType.getString(context, "word");
                            context.getSource().sendFeedback(Chat.line(Component.translatable(autoReply.remove(word)
                                    ? "kuudrasuite.reply.removed" : "kuudrasuite.reply.unknown", word)));
                            return 1;
                        })));
    }

    /** Lists the notes; "note Name slow" writes one and "note remove Name" deletes it. */
    private LiteralArgumentBuilder<FabricClientCommandSource> noteCommand() {
        return ClientCommands.literal("note")
                .executes(context -> {
                    if (notes.all().isEmpty()) {
                        context.getSource().sendFeedback(Chat.line(Component.translatable("kuudrasuite.note.empty")));
                    }
                    notes.all().forEach((name, note) -> context.getSource().sendFeedback(Chat.line(noteLine(name, note))));
                    return 1;
                })
                .then(ClientCommands.literal("remove").then(ClientCommands.argument("name", StringArgumentType.word())
                        .executes(context -> {
                            final String name = StringArgumentType.getString(context, "name");
                            context.getSource().sendFeedback(Chat.line(Component.translatable(notes.remove(name)
                                    ? "kuudrasuite.note.removed" : "kuudrasuite.note.unknown", name)));
                            return 1;
                        })))
                .then(ClientCommands.argument("name", StringArgumentType.word())
                        .then(ClientCommands.argument("text", StringArgumentType.greedyString()).executes(context -> {
                            final String name = StringArgumentType.getString(context, "name");
                            notes.set(name, StringArgumentType.getString(context, "text"));
                            context.getSource().sendFeedback(Chat.line(noteLine(name, notes.get(name))));
                            return 1;
                        })));
    }

    private static Component noteLine(final String name, final String note) {
        return Component.translatable("kuudrasuite.note.entry", Chat.strong(name),
                Component.literal(note).withStyle(ChatFormatting.GOLD));
    }

    private static void printReply(final FabricClientCommandSource source, final String word, final String answer) {
        source.sendFeedback(Chat.line(Component.translatable("kuudrasuite.reply.entry", word, Chat.strong(answer))));
    }

    private void printPlayers(final FabricClientCommandSource source) {
        final var top = history.top(TOP_PLAYERS);
        if (top.isEmpty()) {
            source.sendFeedback(Chat.line(Component.translatable("kuudrasuite.history.empty")));
        }
        top.forEach(entry -> source.sendFeedback(Component.literal(entry.getKey() + ": " + entry.getValue())));
    }

    private void printPlayer(final FabricClientCommandSource source, final String name) {
        final PlayerHistory.Totals totals = history.get(name);
        source.sendFeedback(Chat.line(totals == null ? Component.translatable("kuudrasuite.history.unknown", name)
                : Component.literal(name + ": " + totals)));
    }

    private void printLocation(final FabricClientCommandSource source) {
        final LocationState loc = hypixelApi.location();
        source.sendFeedback(Component.translatable("kuudrasuite.location.phase",
                Component.translatable(phaseTracker.phase().translationKey())));
        if (!loc.isKnown()) {
            source.sendFeedback(Component.translatable("kuudrasuite.location.unknown"));
            return;
        }
        source.sendFeedback(Component.translatable("kuudrasuite.location.summary",
                loc.serverName(), loc.serverType(), loc.mode(), loc.map(), loc.lobbyName()));
        source.sendFeedback(Component.translatable("kuudrasuite.location.flags",
                String.valueOf(loc.isSkyBlock()), String.valueOf(loc.isKuudra())));
        source.sendFeedback(Component.translatable("kuudrasuite.location.log_path", debugLog.path().toString()));
    }

    private void onEndTick(final Minecraft client) {
        try {
            phaseTracker.onTick(client);
            tickKuudra(client);
            lastBreath.tick(client, phaseTracker.phase() != KuudraPhase.NONE);
            runReporter.tick(client);
            teamWatcher.tick(client);
            pearlReminder.tick(client);
            tentacles.tick(client, phaseTracker.phase().inRun());
            reply(client);
            openScreens(client);
        } catch (final RuntimeException e) {
            LOGGER.error("Error in client tick handler", e);
        }
    }

    private static boolean autoReplyOn() {
        return KuudraConfig.get().autoReply && KuudraConfig.get().chatFeaturesAllowed();
    }

    private void reply(final Minecraft client) {
        tick++;
        if (client.player == null || !autoReplyOn()) {
            autoReply.clear();
            return;
        }
        final String command = autoReply.due(tick);
        if (command != null) {
            client.getConnection().sendCommand(command);
        }
    }

    private void tickKuudra(final Minecraft client) {
        final KuudraPhase phase = phaseTracker.phase();
        if (phase == KuudraPhase.NONE) {
            return;
        }
        if (bossTracker.tier() == 0) {
            phaseTracker.sidebar().forEach(bossTracker::readTier);
        }
        bossTracker.tick(client);
        if (KuudraConfig.get().kuudraDataLogging && client.level != null) {
            survey.tick(client, phase);
        }
        rendTracker.tick(client, phase, phaseTracker.phaseElapsedMillis(), bossTracker);
    }

    private void openScreens(final Minecraft client) {
        if (pendingScreen != null) {
            client.gui.setScreen(pendingScreen);
            pendingScreen = null;
            return;
        }
        final KuudraConfig config = KuudraConfig.get();
        if (!config.disclaimerAccepted && client.gui.screen() instanceof TitleScreen titleScreen) {
            client.gui.setScreen(new DisclaimerScreen(titleScreen, () -> {
                config.disclaimerAccepted = true;
                KuudraConfig.save();
            }));
        }
    }
}

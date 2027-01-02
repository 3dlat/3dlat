package com.kuudrasuite.feature.run;

import com.kuudrasuite.config.KuudraConfig;
import com.kuudrasuite.feature.lastbreath.PartyMessage;
import com.kuudrasuite.tracker.KuudraPhase;
import com.kuudrasuite.ui.Chat;
import com.kuudrasuite.ui.hud.RunCard;
import com.kuudrasuite.util.Team;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntSupplier;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;

/** Times every run, compares it with earlier ones, and shows the result after a win. */
public final class RunReporter {
    private static final String VICTORY = "KUUDRA DOWN!";
    private static final String DEFEAT = "DEFEAT";
    /** The last pulls are announced just after the run's end message. */
    private static final int WAIT_TICKS = 40;
    private static final int RUN_PHASES = 4;
    private static final int TIP_WINS = 10;

    /** A run while it is going on: seconds so far, behind the best run, and in total if the rest goes as usual. */
    public record Pace(double seconds, double behind, double expected) {
    }

    private final PlayerHistory history;
    private final BestTimes bests;
    private final RunLog runs;
    private final PreTimes pres;
    private final PreTimer preTimer;
    private final Set<String> team = new TreeSet<>();
    private final IntSupplier tier;
    private final Session session = new Session();
    private final PartyMessage party = new PartyMessage();
    private final RunCard card = new RunCard();
    private final Map<KuudraPhase, Double> times = new EnumMap<>(KuudraPhase.class);
    private RunReport report;
    private final Celebration celebration = new Celebration();
    private KuudraPhase phase = KuudraPhase.NONE;
    private long startMillis;
    private long phaseMillis;
    private long finishAt;
    private boolean won;
    private boolean lost;
    private long tick;

    public RunReporter(final PlayerHistory history, final Path folder, final IntSupplier tier) {
        this.history = history;
        this.tier = tier;
        bests = new BestTimes(folder.resolve("bests.json"));
        runs = new RunLog(folder.resolve("runs.json"));
        pres = new PreTimes(folder.resolve("pres.json"));
        preTimer = new PreTimer(pres);
    }

    public RunCard card() {
        return card;
    }

    public RunLog runs() {
        return runs;
    }

    public PreTimes pres() {
        return pres;
    }

    public Celebration celebration() {
        return celebration;
    }

    /** Null outside a run. */
    public Pace pace() {
        if (report == null || !phase.inRun()) {
            return null;
        }
        final long now = Util.getMillis();
        final double inPhase = (now - phaseMillis) / 1000.0;
        return new Pace((now - startMillis) / 1000.0, bests.behind(tier.getAsInt(), times, phase, inPhase),
                runs.expected(tier.getAsInt(), times, phase, inPhase));
    }

    public Session session() {
        return session;
    }

    public void onPhaseChange(final KuudraPhase previous, final KuudraPhase next) {
        final long now = Util.getMillis();
        final boolean abandoned = previous.inRun() && (next == KuudraPhase.WAITING || next == KuudraPhase.SUPPLIES);
        if (abandoned && report != null) {
            abandon(now);
        }
        if (next == KuudraPhase.SUPPLIES || next == KuudraPhase.NONE) {
            finish();
        }
        if (next == KuudraPhase.SUPPLIES) {
            report = new RunReport();
            times.clear();
            team.clear();
            preTimer.start();
            startMillis = now;
            session.start(now);
        } else if (report != null && previous.inRun()) {
            times.put(previous, (now - phaseMillis) / 1000.0);
            rememberTeam();
            if (next == KuudraPhase.ENDED) {
                finishAt = tick + WAIT_TICKS;
            }
        }
        phaseMillis = now;
        phase = next;
        announce(next);
    }

    /** The team went on to a new run. Leaving before the supplies are done is a fresh start, later it is a loss. */
    private void abandon(final long now) {
        report = null;
        if (!times.isEmpty()) {
            session.failed(now);
            log(false, null);
        }
    }

    /** The new phase in the player's own chat, with the distance to the best run. */
    private void announce(final KuudraPhase next) {
        if (!KuudraConfig.get().phaseAnnouncements || !next.inRun()) {
            return;
        }
        final MutableComponent line = Component.translatable("kuudrasuite.phase.changed",
                Component.translatable(next.translationKey()).withStyle(ChatFormatting.WHITE));
        final double behind = report == null || times.isEmpty() ? Double.NaN : bests.behind(tier.getAsInt(), times);
        if (!Double.isNaN(behind)) {
            // Adding zero turns -0.0 into 0.0.
            final double tenths = Math.round(behind * 10) / 10.0 + 0.0;
            line.append(Component.literal(String.format(Locale.ROOT, "  %+.1fs", tenths))
                    .withStyle(tenths <= 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        Chat.show(line);
    }

    public void onChat(final String line) {
        party.message(line, tick);
        if (report != null) {
            won |= line.equals(VICTORY);
            lost |= line.equals(DEFEAT);
            report.chat(line, (Util.getMillis() - startMillis) / 1000.0);
            preTimer.onChat(line, report);
        }
    }

    public void onLastBreath(final String player) {
        if (report != null) {
            report.lastBreath(player);
        }
    }

    public void tick(final Minecraft client) {
        tick++;
        celebration.tick(client);
        if (finishAt != 0 && tick >= finishAt) {
            finish();
        }
        final KuudraConfig config = KuudraConfig.get();
        if (client.player == null || !config.runSummaryPartyMessage || !config.chatFeaturesAllowed()) {
            party.clear();
        }
        final String text = party.due(tick);
        if (text != null) {
            client.getConnection().sendCommand("pc " + text);
        }
    }

    private void finish() {
        final RunReport done = report;
        final boolean ended = finishAt != 0;
        final boolean victory = ended && won;
        final boolean defeat = ended && lost;
        report = null;
        won = false;
        lost = false;
        finishAt = 0;
        if (defeat) {
            session.failed(Util.getMillis());
            log(false, null);
        }
        if (done != null && victory) {
            won(done);
        }
    }

    private void won(final RunReport done) {
        final KuudraConfig config = KuudraConfig.get();
        final double seconds = BestTimes.total(times);
        // A run with a missed phase message cannot be compared.
        final boolean complete = times.size() == RUN_PHASES;
        final BestTimes.Loss loss = complete ? bests.biggestLoss(tier.getAsInt(), times) : null;
        final boolean newBest = complete && bests.add(tier.getAsInt(), times);
        session.won(seconds, Util.getMillis());
        if (config.playerHistory) {
            history.add(done);
        }
        final String mvp = done.mvp();
        log(true, mvp);
        final int streak = mvp == null ? 0 : session.mvp(mvp);
        if (mvp != null && config.runSummaryPartyMessage && config.chatFeaturesAllowed()) {
            party.set("MVP " + mvp + (streak > 1 ? " (" + streak + " in a row)" : "") + " | " + done.highlights(), tick);
        }
        if (config.celebration && (newBest || Minecraft.getInstance().getUser().getName().equals(mvp))) {
            celebration.start();
        }
        final BestTimes.Loss usual = runs.usualLoss(TIP_WINS);
        if (config.timeTip && session.wins() % TIP_WINS == 0 && usual != null) {
            Chat.show(Component.translatable("kuudrasuite.run.tip", TIP_WINS, Component.translatable(usual.phase().nameKey())
                    .withStyle(ChatFormatting.RED), String.format(Locale.ROOT, "%.1fs", usual.seconds())));
        }
        if (!config.runSummary) {
            return;
        }
        if (newBest) {
            celebrate();
        }
        final String time = String.format(Locale.ROOT, "%.1fs", seconds);
        final MutableComponent line = Component.translatable("kuudrasuite.run.time", Chat.strong(time));
        if (mvp != null) {
            line.append(Component.translatable("kuudrasuite.run.mvp", Chat.strong(mvp)));
            card.show(mvp, streak, String.join(", ", done.reasons(mvp)), time, newBest, rows(done, loss));
        }
        if (loss != null) {
            line.append(Component.translatable("kuudrasuite.run.lost",
                    String.format(Locale.ROOT, "%.1fs", loss.seconds()), Component.translatable(loss.phase().nameKey()))
                    .withStyle(ChatFormatting.RED));
        }
        if (config.targetSeconds > 0 && complete) {
            final double over = seconds - config.targetSeconds;
            line.append(Component.translatable(over <= 0 ? "kuudrasuite.run.target" : "kuudrasuite.run.over",
                    String.format(Locale.ROOT, "%.1fs", Math.abs(over)))
                    .withStyle(over <= 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        Chat.show(line);
    }

    /** At every new phase, because players can leave before the end. */
    private void rememberTeam() {
        if (KuudraConfig.get().playerHistory) {
            Team.players().stream().filter(player -> player != Minecraft.getInstance().player)
                    .map(player -> player.getScoreboardName()).filter(name -> name.matches(RunReport.NAME))
                    .forEach(team::add);
        }
    }

    private void log(final boolean victory, final String mvp) {
        if (!times.isEmpty()) {
            runs.add(new RunLog.Entry(System.currentTimeMillis(), tier.getAsInt(), victory, new EnumMap<>(times),
                    List.copyOf(team), mvp));
        }
    }

    private static List<RunCard.Row> rows(final RunReport done, final BestTimes.Loss loss) {
        final List<RunCard.Row> rows = new ArrayList<>();
        done.highlightList().stream().filter(line -> !line.label().equals(RunReport.LAST_BREATH))
                .forEach(line -> add(rows, line));
        add(rows, done.mostSupplies());
        if (done.shooters() != null) {
            add(rows, done.shooters());
        } else if (KuudraConfig.get().lastBreathTracker) {
            rows.add(new RunCard.Row(RunReport.LAST_BREATH, "Nobody", "x0", true));
        }
        add(rows, done.own(Minecraft.getInstance().getUser().getName()));
        done.late().forEach((name, late) ->
                rows.add(new RunCard.Row("Late pull", name, String.format(Locale.ROOT, "+%.2fs", late), true)));
        if (loss != null) {
            rows.add(new RunCard.Row("Lost most in", Component.translatable(loss.phase().nameKey()).getString(),
                    String.format(Locale.ROOT, "+%.1fs", loss.seconds()), true));
            if (loss.phase() == KuudraPhase.SUPPLIES && done.lastSupply() != null) {
                final RunReport.Highlight last = done.lastSupply();
                rows.add(new RunCard.Row(last.label(), last.player(), last.value(), true));
            }
        }
        return rows;
    }

    private static void add(final List<RunCard.Row> rows, final RunReport.Highlight line) {
        if (line != null) {
            rows.add(new RunCard.Row(line.label(), line.player(), line.value(), false));
        }
    }

    private static void celebrate() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1F));
    }
}

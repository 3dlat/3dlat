package com.kuudrasuite.feature.run;

import com.google.gson.reflect.TypeToken;
import com.kuudrasuite.util.JsonFile;
import java.nio.file.Path;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * The player's own Rend damage: this session, and all time in a file. The numbers come from IQ's chat lines,
 * the only place that says who pulled. Averages and bests leave out pulls shared with others, because only the
 * damage of all of them together is known.
 */
public final class PullStats {
    /** Damage in millions. */
    static final class Totals {
        int pulls;
        double damage;
        double best;

        void add(final double millions) {
            pulls++;
            damage += millions;
            best = Math.max(best, millions);
        }
    }

    private final JsonFile<Totals> file;
    private final Supplier<String> self;
    private final Totals allTime;
    private Totals session = new Totals();
    private RunReport.Pull last;
    private int sessionPulls;
    private long lastMillis;

    public PullStats(final Path path, final Supplier<String> self) {
        this.self = self;
        file = new JsonFile<>(path, new TypeToken<>() { });
        allTime = file.load(new Totals());
    }

    public void onChat(final String line, final long now) {
        final RunReport.Pull pull = RunReport.pull(line);
        if (pull == null || !pull.names().contains(self.get())) {
            return;
        }
        if (now - lastMillis > Session.BREAK_MILLIS) {
            session = new Totals();
            sessionPulls = 0;
        }
        lastMillis = now;
        last = pull;
        sessionPulls++;
        if (!pull.shared()) {
            session.add(pull.total());
            allTime.add(pull.total());
            file.save(allTime);
        }
    }

    public boolean isEmpty() {
        return sessionPulls == 0;
    }

    /** The damage of everybody who hit at once, with their number. */
    public String last() {
        return last.damage();
    }

    public String average() {
        return average(session);
    }

    public String best() {
        return session.pulls == 0 ? "-" : millions(session.best);
    }

    public String allTime() {
        return average(allTime);
    }

    public String pulls() {
        return String.valueOf(sessionPulls);
    }

    private static String average(final Totals totals) {
        return totals.pulls == 0 ? "-" : millions(totals.damage / totals.pulls);
    }

    private static String millions(final double damage) {
        return String.format(Locale.ROOT, "%.1fM", damage);
    }
}

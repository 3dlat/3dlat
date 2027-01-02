package com.kuudrasuite.feature.run;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Collects who did what in one run from chat lines and Last Breath shots. Names of who pulled only exist in
 * IQ's chat lines; without IQ the report simply has no pulls.
 */
public final class RunReport {
    /** In 45 logged runs, 70% of players pulled within 0.3 s of the first pull; the rest came from 0.48 s on. */
    static final double LATE_SECONDS = 0.4;

    static final String NAME = "[A-Za-z0-9_]{1,16}";
    private static final Pattern SUPPLY = Pattern.compile("(?:\\[[^\\]]+\\] )?(" + NAME
            + ") recovered (?:a supply in (\\d+(?:\\.\\d+)?)s|one of Elle's supplies!?) \\((\\d+)/\\d+\\)!?");
    private static final Pattern PULL = Pattern.compile("\\[IQ\\] (" + NAME + "(?:(?:, | and )" + NAME
            + ")*) pulled for (\\d+(?:\\.\\d+)?)M damage at (\\d+(?:\\.\\d+)?)s\\.?");
    private static final String UNKNOWN = "Someone";
    static final String LAST_BREATH = "Last Breath";

    /** What one player did in this run. */
    static final class Player {
        final List<Double> supplies = new ArrayList<>();
        Pull bestPull;
        /** The best pull nobody else had a part in, in millions: only its damage is surely this player's. */
        double alone;
        double firstPull = Double.NaN;
        int lastBreath;

        /** To compare pulls; somebody of a shared one did at least this. */
        double pull() {
            return bestPull == null ? 0 : bestPull.each();
        }
    }

    private final Map<String, Player> players = new LinkedHashMap<>();
    private final Set<Integer> countedSupplies = new HashSet<>();
    private Highlight lastSupply;

    /** Reads one plain chat line; the time is only used when the line itself has none. */
    public void chat(final String line, final double secondsSinceStart) {
        final Matcher supply = SUPPLY.matcher(line);
        if (supply.matches()) {
            // The game and IQ may both announce the same supply.
            if (countedSupplies.add(Integer.parseInt(supply.group(3)))) {
                final double seconds = supply.group(2) == null
                        ? secondsSinceStart : Double.parseDouble(supply.group(2));
                player(supply.group(1)).supplies.add(seconds);
                lastSupply = new Highlight("Last supply", supply.group(1),
                        String.format(Locale.ROOT, "%.1fs", seconds));
            }
            return;
        }
        final Pull pull = pull(line);
        if (pull != null) {
            for (final String name : pull.names()) {
                if (!name.equals(UNKNOWN)) {
                    final Player player = player(name);
                    if (pull.each() > player.pull()) {
                        player.bestPull = pull;
                    }
                    if (!pull.shared()) {
                        player.alone = Math.max(player.alone, pull.total());
                    }
                    if (Double.isNaN(player.firstPull)) {
                        player.firstPull = pull.at();
                    }
                }
            }
        }
    }

    /**
     * One pull from IQ's chat line: who hit together, the millions of damage of all of them, and when. Kuudra's
     * health drops once for all who hit at the same moment, so nobody can tell how much each of them did.
     */
    record Pull(List<String> names, double total, double at) {
        double each() {
            return total / names.size();
        }

        boolean shared() {
            return names.size() > 1;
        }

        /** Such as "54.5M", or "130.2M by 2" for a shared one. */
        String damage() {
            return String.format(Locale.ROOT, "%.1fM", total) + (shared() ? " by " + names.size() : "");
        }
    }

    /** Reads a pull, or returns null for any other line. */
    static Pull pull(final String line) {
        final Matcher matcher = PULL.matcher(line);
        if (!matcher.matches()) {
            return null;
        }
        final List<String> names = List.of(matcher.group(1).split(", | and "));
        return new Pull(names, Double.parseDouble(matcher.group(2)), Double.parseDouble(matcher.group(3)));
    }

    public void lastBreath(final String name) {
        player(name).lastBreath++;
    }

    /** The supply that was placed last, or null. */
    public Highlight lastSupply() {
        return lastSupply;
    }

    public Map<String, Player> players() {
        return players;
    }

    /** Players whose first pull came clearly after the team's first, with the seconds they were behind. */
    public Map<String, Double> late() {
        final double first = players.values().stream().mapToDouble(player -> player.firstPull)
                .filter(at -> !Double.isNaN(at)).min().orElse(0);
        final Map<String, Double> late = new LinkedHashMap<>();
        players.forEach((name, player) -> {
            if (player.firstPull - first > LATE_SECONDS) {
                late.put(name, player.firstPull - first);
            }
        });
        return late;
    }

    /** One line of the result, such as "Best pull", "Alex", "74.6M". */
    public record Highlight(String label, String player, String value) {
    }

    public List<Highlight> highlightList() {
        final List<Highlight> list = new ArrayList<>();
        final String supply = fastestSupply();
        if (supply != null) {
            list.add(new Highlight("Fastest supply", supply,
                    String.format(Locale.ROOT, "%.1fs", fastest(players.get(supply)))));
        }
        final Pull pull = bestPull();
        if (pull != null) {
            list.add(new Highlight("Best pull", String.join(", ", pull.names()), pull.damage()));
        }
        final String shooter = best(player -> player.lastBreath);
        if (shooter != null) {
            list.add(new Highlight(LAST_BREATH, shooter, "x" + players.get(shooter).lastBreath));
        }
        return list;
    }

    /** All highlights in one line for the party, or an empty text. */
    public String highlights() {
        return highlightList().stream()
                .map(highlight -> highlight.label + " " + highlight.player + " " + highlight.value)
                .collect(Collectors.joining(" | "));
    }

    /**
     * One point each for the fastest supply, the most supplies, the best pull (for all who shared it)
     * and the most Last Breath shots.
     * With equal points the better pull decides. Null when nobody has a point.
     */
    public String mvp() {
        final Map<String, Integer> points = new LinkedHashMap<>();
        final List<String> winners = new ArrayList<>(Arrays.asList(fastestSupply(),
                best(player -> player.supplies.size()), best(player -> player.lastBreath)));
        if (bestPull() != null) {
            winners.addAll(bestPull().names());
        }
        for (final String winner : winners) {
            if (winner != null && players.containsKey(winner)) {
                points.merge(winner, 1, Integer::sum);
            }
        }
        String mvp = null;
        for (final String name : points.keySet()) {
            if (mvp == null || points.get(name) > points.get(mvp) || points.get(name).equals(points.get(mvp))
                    && players.get(name).pull() > players.get(mvp).pull()) {
                mvp = name;
            }
        }
        return mvp;
    }

    /** What a player was the best at, in short words. */
    public List<String> reasons(final String name) {
        final List<String> reasons = new ArrayList<>();
        if (name.equals(fastestSupply()) || name.equals(best(player -> player.supplies.size()))) {
            reasons.add("supply");
        }
        if (bestPull() != null && bestPull().names().contains(name)) {
            reasons.add("pull");
        }
        if (name.equals(best(player -> player.lastBreath))) {
            reasons.add("LB");
        }
        return reasons;
    }

    /** The most supplies, or null when nobody has more than one. */
    public Highlight mostSupplies() {
        final String name = best(player -> player.supplies.size());
        return name == null || players.get(name).supplies.size() < 2 ? null
                : new Highlight("Most supplies", name, "x" + players.get(name).supplies.size());
    }

    /** Everybody who shot Last Breath with the number of all shots, or null. */
    public Highlight shooters() {
        final List<String> names = new ArrayList<>();
        int shots = 0;
        for (final Map.Entry<String, Player> entry : players.entrySet()) {
            if (entry.getValue().lastBreath > 0) {
                names.add(entry.getKey());
                shots += entry.getValue().lastBreath;
            }
        }
        return names.isEmpty() ? null : new Highlight(LAST_BREATH, String.join(", ", names), "x" + shots);
    }

    /** One player's own fastest supply and best pull, or null without either. */
    public Highlight own(final String name) {
        final Player player = players.get(name);
        if (player == null || player.supplies.isEmpty() && player.bestPull == null) {
            return null;
        }
        return new Highlight("You", player.supplies.isEmpty() ? "No supply"
                : String.format(Locale.ROOT, "Supply %.1fs", fastest(player)),
                player.bestPull == null ? "No pull" : player.bestPull.damage());
    }

    private Player player(final String name) {
        return players.computeIfAbsent(name, key -> new Player());
    }

    private static double fastest(final Player player) {
        return player.supplies.stream().mapToDouble(Double::doubleValue).min().orElse(Double.POSITIVE_INFINITY);
    }

    private Pull bestPull() {
        final String name = best(Player::pull);
        return name == null ? null : players.get(name).bestPull;
    }

    private String fastestSupply() {
        return best(player -> 1 / fastest(player));
    }

    /** The player with the highest value above zero; the one who got there first when equal. */
    private String best(final ToDoubleFunction<Player> value) {
        String best = null;
        double highest = 0;
        for (final Map.Entry<String, Player> entry : players.entrySet()) {
            final double current = value.applyAsDouble(entry.getValue());
            if (current > highest) {
                highest = current;
                best = entry.getKey();
            }
        }
        return best;
    }
}

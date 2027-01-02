package com.kuudrasuite.ui;

import com.kuudrasuite.config.KuudraConfig;
import com.kuudrasuite.feature.look.CustomSkins;
import com.kuudrasuite.feature.look.MobLook;
import com.kuudrasuite.feature.run.BestTimes;
import com.kuudrasuite.feature.run.PlayerHistory;
import com.kuudrasuite.feature.run.PlayerNotes;
import com.kuudrasuite.feature.run.PreSpot;
import com.kuudrasuite.feature.run.PreTimes;
import com.kuudrasuite.feature.run.RunLog;
import com.kuudrasuite.feature.weapon.WeaponRunes;
import com.kuudrasuite.tracker.KuudraPhase;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import java.util.function.ToDoubleBiFunction;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

/** The mod's menu: pages on the left, switches on the right. Every change is saved at once. */
public final class SettingsScreen extends Screen {
    private static final String PREFIX = "kuudrasuite.";
    private static final int SIDEBAR = 98;
    private static final int PAD = 10;
    private static final int CONTENT_TOP = 34;
    private static final int PLAYER_ROW = 15;
    private static final int RUN_COLUMN = 48;
    private static final List<KuudraPhase> RUN_PHASES = List.of(KuudraPhase.SUPPLIES, KuudraPhase.BUILD,
            KuudraPhase.STUN_DPS, KuudraPhase.FINAL);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM", Locale.ROOT);
    private static final int PRE_ROW = 20;
    private static final int PRE_COLUMN = 54;
    private static final int PRE_BARS = 20;
    private static final int WEAPON_ROW = 26;
    private static final int SKIN_TILE = 28;
    private static final int SKIN_STEP = 32;
    private static final int SKIN_TILES_X = 142;
    private static final float PEARL_STEP = 0.25F;
    private static final float PEARL_MAX = 12F;
    private static final float TARGET_STEP = 0.5F;
    private static final float TARGET_FIRST = 55F;
    private static final float TARGET_MIN = 30F;
    private static final float TARGET_MAX = 300F;
    private static final int PANEL = 0xF20E0E12;
    private static final int SIDE = 0xFF15151B;
    private static final int ROW = 0xFF1A1A21;
    private static final int ROW_HOVER = 0xFF23232C;
    private static final int SWITCH_OFF = 0xFF3A3A45;

    private enum Page {
        LAST_BREATH, RUN, GOALS, TEAM, STUN, PLAYERS, PRES, RUNS, LOOKS, WEAPON, STYLE;

        private Component title() {
            return Component.translatable(PREFIX + "page." + name().toLowerCase(Locale.ROOT));
        }
    }

    private enum Column {
        RATING("Rating", (history, totals) -> rank(history.rating(totals)), "", false),
        RUNS("Runs", (history, totals) -> totals.runs(), "%.0f", true),
        SUPPLY("Supply", (history, totals) -> totals.supplyAverage(), "%.1fs", false),
        LATE("Late", (history, totals) -> totals.latePercent(), "%.0f%%", false);

        private static final int WIDTH = 44;
        private final String label;
        private final ToDoubleBiFunction<PlayerHistory, PlayerHistory.Totals> value;
        private final String format;
        private final boolean highFirst;

        Column(final String label, final ToDoubleBiFunction<PlayerHistory, PlayerHistory.Totals> value, final String format,
               final boolean highFirst) {
            this.label = label;
            this.value = value;
            this.format = format;
            this.highFirst = highFirst;
        }

        private static double rank(final PlayerHistory.Rating rating) {
            return rating == PlayerHistory.Rating.NEW ? Double.NaN : rating.ordinal();
        }

        private String text(final PlayerHistory history, final PlayerHistory.Totals totals) {
            if (this == RATING) {
                return history.rating(totals).name();
            }
            final double number = value.applyAsDouble(history, totals);
            return Double.isNaN(number) ? "-" : String.format(Locale.ROOT, format, number);
        }

        private int color(final PlayerHistory history, final PlayerHistory.Totals totals) {
            return switch (this) {
                case RATING -> Draw.rating(history.rating(totals));
                case RUNS -> Draw.MUTED;
                case SUPPLY -> Draw.side(history.supplySide(totals));
                case LATE -> Draw.side(history.lateSide(totals));
            };
        }

        /** Best first, then the most runs; players without a value always last. */
        private Comparator<Map.Entry<String, PlayerHistory.Totals>> order(final PlayerHistory history) {
            return Comparator.comparingDouble((Map.Entry<String, PlayerHistory.Totals> entry) -> {
                final double number = value.applyAsDouble(history, entry.getValue());
                return Double.isNaN(number) ? Double.POSITIVE_INFINITY : highFirst ? -number : number;
            }).thenComparing(entry -> -entry.getValue().runs());
        }
    }

    /** Stays the same while the game runs, so the menu opens where it was left. */
    private static Page page = Page.LAST_BREATH;
    private static boolean phaseLooks;

    private final Screen parent;
    private final PlayerHistory history;
    private final PlayerNotes notes;
    private final PreTimes pres;
    private final RunLog runs;
    private final CustomSkins skins;
    private final WeaponRunes weapons;
    private final UnaryOperator<Screen> editor;
    private Column sorted = Column.RATING;
    private List<Map.Entry<String, PlayerHistory.Totals>> players = List.of();
    private int scroll;
    private PreSpot shownSpot;
    private int nextRow;
    private int skinScroll;
    private Component skinStatus = Component.translatable(PREFIX + "skins.hint");
    private boolean choosing;
    private EditBox nameBox;
    private long pageOpened = Util.getMillis();

    /** The editor for the card positions is made from the screen to return to. */
    public SettingsScreen(final Screen parent, final PlayerHistory history, final PlayerNotes notes,
                          final PreTimes pres, final RunLog runs,
                          final CustomSkins skins, final WeaponRunes weapons, final UnaryOperator<Screen> editor) {
        super(Component.literal("3dlat"));
        this.parent = parent;
        this.history = history;
        this.notes = notes;
        this.pres = pres;
        this.runs = runs;
        this.skins = skins;
        this.weapons = weapons;
        this.editor = editor;
    }

    @Override
    protected void init() {
        int y = top() + 40;
        for (final Page target : Page.values()) {
            addRenderableWidget(new Tab(left() + 6, y, target));
            y += 13;
        }
        addRenderableWidget(new FlatButton(left() + 6, top() + panelHeight() - 42, SIDEBAR - 12, 18,
                Component.translatable(PREFIX + "hud.open"), true, () -> minecraft.gui.setScreen(editor.apply(this))));
        nextRow = top() + CONTENT_TOP;
        final KuudraConfig config = KuudraConfig.get();
        switch (page) {
            case LAST_BREATH -> {
                toggle("last_breath_tracker", () -> config.lastBreathTracker, v -> config.lastBreathTracker = v);
                toggle("last_breath_party_message", () -> config.lastBreathPartyMessage,
                        v -> config.lastBreathPartyMessage = v);
            }
            case RUN -> {
                toggle("run_summary", () -> config.runSummary, v -> config.runSummary = v);
                toggle("run_summary_party_message", () -> config.runSummaryPartyMessage,
                        v -> config.runSummaryPartyMessage = v);
                toggle("session_card", () -> config.sessionCard, v -> config.sessionCard = v);
                toggle("phase_announcements", () -> config.phaseAnnouncements, v -> config.phaseAnnouncements = v);
                toggle("tentacle_warning", () -> config.tentacleWarning, v -> config.tentacleWarning = v);
            }
            case GOALS -> {
                toggle("live_pace", () -> config.livePace, v -> config.livePace = v);
                stepper("target", steps -> config.targetSeconds = target(config.targetSeconds, steps),
                        () -> config.targetSeconds == 0 ? "None" : seconds(config.targetSeconds));
                toggle("time_tip", () -> config.timeTip, v -> config.timeTip = v);
                toggle("celebration", () -> config.celebration, v -> config.celebration = v);
            }
            case TEAM -> {
                toggle("team_card", () -> config.teamCard, v -> config.teamCard = v);
                toggle("player_history", () -> config.playerHistory, v -> config.playerHistory = v);
                toggle("auto_reply", () -> config.autoReply, v -> config.autoReply = v);
            }
            case STUN -> {
                toggle("pearl_reminder", () -> config.pearlReminder, v -> config.pearlReminder = v);
                stepper("pearl_delay", steps -> config.pearlAfterPodSeconds = Math.clamp(
                        config.pearlAfterPodSeconds + steps * PEARL_STEP, 0F, PEARL_MAX),
                        () -> String.format(Locale.ROOT, "%.2fs", config.pearlAfterPodSeconds));
                toggle("rend_card", () -> config.rendCard, v -> config.rendCard = v);
                toggle("rend_tracker", () -> config.rendTracker, v -> config.rendTracker = v);
                toggle("rend_tuxedo_only", () -> config.rendTuxedoOnly, v -> config.rendTuxedoOnly = v);
            }
            case PLAYERS -> {
                sort();
                for (final Column column : Column.values()) {
                    addRenderableWidget(new Header(column));
                }
            }
            case PRES, RUNS -> {
                // Only drawn, see drawPres() and drawRuns().
            }
            case LOOKS -> {
                addRenderableWidget(new FlatButton(contentX() + contentWidth() - 70, top() + 9, 70, 16,
                        Component.translatable(PREFIX + (phaseLooks ? "looks.back" : "looks.phases")), !phaseLooks, () -> {
                            phaseLooks = !phaseLooks;
                            rebuildWidgets();
                        }));
                if (phaseLooks) {
                    addPhaseLooks(config);
                    return;
                }
                stepper("kuudra_look", steps -> config.kuudraLook = config.kuudraLook.step(steps),
                        () -> config.kuudraLook.label());
                stepper("tentacle_look", steps -> config.tentacleLook = config.tentacleLook.step(steps),
                        () -> config.tentacleLook.label());
                stepper("mob_look", steps -> config.mobLook = config.mobLook.step(steps),
                        () -> config.mobLook.label());
                effect(0, "upside_down", () -> config.upsideDown, v -> config.upsideDown = v);
                effect(1, "big_heads", () -> config.bigHeads, v -> config.bigHeads = v);
                effect(2, "disco", () -> config.disco, v -> config.disco = v);
                addSkinButtons();
            }
            case WEAPON -> {
                if (!WeaponRunes.weapon().isEmpty()) {
                    nextRow += WEAPON_ROW + 4;
                    stepper("weapon_sound", weapons::changeSound, () -> weapons.held().sound().label());
                    stepper("weapon_effect", weapons::changeEffect, () -> weapons.held().effect().label());
                }
            }
            case STYLE -> {
                for (final Theme theme : Theme.values()) {
                    addRenderableWidget(new Swatch(contentX() + 8 + theme.ordinal() * 26, nextRow + 19, theme));
                }
                nextRow += 45;
                toggle("safe_mode", () -> config.safeMode, v -> config.safeMode = v);
                toggle("kuudra_data_logging", () -> config.kuudraDataLogging, v -> config.kuudraDataLogging = v);
            }
        }
    }

    private void addPhaseLooks(final KuudraConfig config) {
        for (final KuudraPhase phase : RUN_PHASES) {
            stepper("phase_look." + phase.name().toLowerCase(Locale.ROOT), steps -> {
                final MobLook look = MobLook.stepOrNone(config.phaseLooks.get(phase), steps);
                if (look == null) {
                    config.phaseLooks.remove(phase);
                } else {
                    config.phaseLooks.put(phase, look);
                }
            }, () -> config.phaseLooks.containsKey(phase) ? config.phaseLooks.get(phase).label() : "Usual look");
        }
        stepper("rage", steps -> config.rage = config.rage.step(steps), () -> config.rage.label());
    }

    /** No target below the shortest one; the first one is a fast run. */
    private static float target(final float now, final int steps) {
        final float next = now == 0 ? steps > 0 ? TARGET_FIRST : 0 : now + steps * TARGET_STEP;
        return next < TARGET_MIN ? 0 : Math.min(next, TARGET_MAX);
    }

    private void toggle(final String key, final BooleanSupplier get, final Consumer<Boolean> set) {
        final Switch row = new Switch(contentX(), nextRow, key, get, set);
        addRenderableWidget(row);
        nextRow += row.getHeight() + 4;
    }

    private void stepper(final String key, final IntConsumer change, final Supplier<String> value) {
        final Stepper row = new Stepper(contentX(), nextRow, key, change, value);
        addRenderableWidget(row);
        nextRow += row.getHeight() + 4;
    }

    private void effect(final int column, final String key, final BooleanSupplier get, final Consumer<Boolean> set) {
        final int chipWidth = (contentWidth() - 8) / 3;
        addRenderableWidget(new Chip(contentX() + column * (chipWidth + 4), nextRow, chipWidth, key, get, set));
    }

    private int skinsTop() {
        return top() + CONTENT_TOP + 126;
    }

    private int visibleSkins() {
        return (contentWidth() - SKIN_TILES_X - 8) / SKIN_STEP;
    }

    private void addSkinButtons() {
        final int y = skinsTop() + 19;
        final int x = contentX() + 8;
        final int half = SKIN_TILE / 2 - 1;
        addRenderableWidget(new FlatButton(x, y, 40, half, Component.literal("+"), true, this::chooseSkins));
        addRenderableWidget(new FlatButton(x, y + half + 2, 40, half, Component.translatable(PREFIX + "skins.folder"),
                false, () -> Util.getPlatform().openPath(skins.folder())));
        nameBox = new EditBox(font, x + 44, y, 84, half, Component.translatable(PREFIX + "skins.name"));
        nameBox.setMaxLength(16);
        nameBox.setHint(Component.translatable(PREFIX + "skins.name"));
        addRenderableWidget(nameBox);
        addRenderableWidget(new FlatButton(x + 44, y + half + 2, 84, half,
                Component.translatable(PREFIX + "skins.player"), true, this::addPlayerSkin));
        final List<CustomSkins.Skin> all = skins.all();
        skinScroll = Math.clamp(skinScroll, 0, Math.max(0, all.size() - visibleSkins()));
        for (int i = 0; i < Math.min(visibleSkins(), all.size() - skinScroll); i++) {
            addRenderableWidget(new SkinTile(contentX() + SKIN_TILES_X + i * SKIN_STEP, y, all.get(skinScroll + i)));
        }
    }

    /** The system's own file window, away from the render thread because it blocks until it is closed. */
    private void chooseSkins() {
        if (choosing) {
            return;
        }
        choosing = true;
        Thread.ofPlatform().daemon().name("3dlat skin chooser").start(() -> {
            final String chosen;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                final PointerBuffer filter = stack.mallocPointer(1).put(stack.UTF8("*.png")).flip();
                chosen = TinyFileDialogs.tinyfd_openFileDialog("3dlat", null, filter, "PNG", true);
            }
            minecraft.execute(() -> {
                choosing = false;
                if (chosen != null) {
                    addSkins(Stream.of(chosen.split("\\|")).map(Path::of).toList());
                }
            });
        });
    }

    private void addPlayerSkin() {
        final String name = nameBox.getValue().trim();
        if (choosing || !name.matches("[A-Za-z0-9_]{1,16}")) {
            return;
        }
        choosing = true;
        skinStatus = Component.translatable(PREFIX + "skins.loading");
        Util.nonCriticalIoPool().execute(() -> {
            final boolean added = skins.addPlayer(name);
            minecraft.execute(() -> {
                choosing = false;
                showSkins(added ? "skins.added" : "skins.unknown");
            });
        });
    }

    @Override
    public boolean keyPressed(final KeyEvent event) {
        if (page == Page.LOOKS && !phaseLooks && nameBox != null && nameBox.isFocused() && event.key() == InputConstants.KEY_RETURN) {
            addPlayerSkin();
            return true;
        }
        return super.keyPressed(event);
    }

    private void addSkins(final List<Path> files) {
        final long added = files.stream().filter(skins::add).count();
        showSkins(added == files.size() ? "skins.added" : "skins.wrong");
    }

    private void showSkins(final String status) {
        skins.load();
        skinStatus = Component.translatable(PREFIX + status);
        skinScroll = skins.all().size();
        if (minecraft.gui.screen() == this) {
            rebuildWidgets();
        }
    }

    @Override
    public void onFilesDrop(final List<Path> files) {
        if (page == Page.LOOKS) {
            addSkins(files);
        }
    }

    private void open(final Page target) {
        if (page != target) {
            page = target;
            scroll = 0;
            pageOpened = Util.getMillis();
            rebuildWidgets();
        }
    }

    private void sort() {
        players = new ArrayList<>(history.all());
        // The user stays on top to compare with.
        players.sort(Comparator.comparing((Map.Entry<String, PlayerHistory.Totals> entry) -> !isUser(entry.getKey()))
                .thenComparing(sorted.order(history)));
        scroll = Math.clamp(scroll, 0, Math.max(0, players.size() - visibleRows()));
    }

    private int panelWidth() {
        return Math.min(410, width - 12);
    }

    private int panelHeight() {
        return Math.min(226, height - 10);
    }

    private int left() {
        return (width - panelWidth()) / 2;
    }

    private int top() {
        return (height - panelHeight()) / 2;
    }

    private int contentX() {
        return left() + SIDEBAR + PAD;
    }

    private int contentWidth() {
        return panelWidth() - SIDEBAR - 2 * PAD;
    }

    private int visiblePlayers() {
        return (panelHeight() - CONTENT_TOP - 16 - PAD) / PLAYER_ROW;
    }

    /** 0 to 1 while a page fades in. */
    private float pageProgress() {
        final float progress = Math.min(1F, (Util.getMillis() - pageOpened) / 180F);
        return 1 - (1 - progress) * (1 - progress);
    }

    @Override
    public void extractBackground(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY,
                                  final float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        final int x = left();
        final int y = top();
        Draw.rounded(graphics, x - 1, y - 1, panelWidth() + 2, panelHeight() + 2, 9,
                Draw.fade(Draw.theme().main(), 0.55F), Draw.fade(Draw.theme().deep(), 0.15F));
        Draw.rounded(graphics, x, y, panelWidth(), panelHeight(), 8, PANEL);
        Draw.rounded(graphics, x, y, SIDEBAR, panelHeight(), 8, SIDE);
        graphics.fill(x + SIDEBAR - 8, y, x + SIDEBAR, y + panelHeight(), SIDE);

        graphics.pose().pushMatrix();
        graphics.pose().translate(x + 12, y + 11);
        graphics.pose().scale(2F, 2F);
        Draw.gradientText(graphics, font, "3dlat", 0, 0, 1F);
        graphics.pose().popMatrix();
        graphics.text(font, "Kuudra", x + 12, y + 30, Draw.MUTED, false);
        graphics.text(font, "v" + FabricLoader.getInstance().getModContainer("kuudrasuite").orElseThrow()
                .getMetadata().getVersion().getFriendlyString(), x + 12, y + panelHeight() - 16, 0xFF5C5A64, false);

        graphics.text(font, page.title(), contentX(), y + 13, Draw.TEXT, false);
        Draw.rounded(graphics, contentX(), y + 25, 18, 2, 1, Draw.theme().main(), Draw.theme().deep());
        if (page == Page.STYLE) {
            Draw.rounded(graphics, contentX(), y + CONTENT_TOP, contentWidth(), 41, 5, ROW);
            graphics.text(font, Component.translatable(PREFIX + "style.color"), contentX() + 8, y + CONTENT_TOP + 6,
                    Draw.TEXT, false);
        } else if (page == Page.LOOKS && !phaseLooks) {
            Draw.rounded(graphics, contentX(), skinsTop(), contentWidth(), 53, 5, ROW);
            graphics.text(font, Component.translatable(PREFIX + "skins.title"), contentX() + 8, skinsTop() + 6,
                    Draw.TEXT, false);
            graphics.text(font, skinStatus, contentX() + contentWidth() - 8 - font.width(skinStatus), skinsTop() + 6,
                    Draw.MUTED, false);
        } else if (page == Page.PLAYERS) {
            drawPlayers(graphics, mouseX, mouseY);
        } else if (page == Page.WEAPON) {
            final ItemStack weapon = WeaponRunes.weapon();
            if (weapon.isEmpty()) {
                drawEmpty(graphics, "weapon.empty");
            } else {
                Draw.rounded(graphics, contentX(), y + CONTENT_TOP, contentWidth(), WEAPON_ROW, 5, ROW);
                graphics.item(weapon, contentX() + 8, y + CONTENT_TOP + 5);
                graphics.text(font, font.plainSubstrByWidth(weapon.getHoverName().getString(), contentWidth() - 40),
                        contentX() + 30, y + CONTENT_TOP + 9, Draw.TEXT, false);
            }
        } else if (page == Page.PRES) {
            drawPres(graphics, mouseX, mouseY);
        } else if (page == Page.RUNS) {
            drawRuns(graphics, mouseX, mouseY);
        }
    }

    private void drawPlayers(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
        final int x = contentX();
        int y = top() + CONTENT_TOP + 16;
        if (players.isEmpty()) {
            drawEmpty(graphics, "history.empty");
            return;
        }
        final int visible = visibleRows();
        Map.Entry<String, PlayerHistory.Totals> chosen = players.get(scroll);
        for (int i = scroll; i < Math.min(players.size(), scroll + visible); i++) {
            final Map.Entry<String, PlayerHistory.Totals> entry = players.get(i);
            final boolean hovered = mouseX >= x && mouseX < x + contentWidth() && mouseY >= y && mouseY < y + PLAYER_ROW;
            if (hovered) {
                chosen = entry;
            }
            Draw.rounded(graphics, x, y, contentWidth(), PLAYER_ROW - 1, 3, hovered ? ROW_HOVER : ROW);
            graphics.text(font, font.plainSubstrByWidth(entry.getKey(), contentWidth()
                    - Column.values().length * Column.WIDTH - 10), x + 6, y + 3,
                    isUser(entry.getKey()) ? Draw.theme().main() : Draw.TEXT, false);
            for (final Column column : Column.values()) {
                Draw.textRight(graphics, font, column.text(history, entry.getValue()), columnRight(column), y + 3,
                        column.color(history, entry.getValue()));
            }
            y += PLAYER_ROW;
        }
        drawScrollBar(graphics, players.size(), visible);
        y = top() + CONTENT_TOP + 16 + visible * PLAYER_ROW + 4;
        final String note = notes.get(chosen.getKey());
        final String shown = font.plainSubstrByWidth(note == null ? "/3dlat note " + chosen.getKey() + " ..." : note,
                contentWidth() - 60);
        Draw.textRight(graphics, font, shown, x + contentWidth(), top() + 13,
                note == null ? Draw.MUTED : Draw.theme().main());
        graphics.text(font, compared(chosen.getValue()), x, y, Draw.TEXT, false);
        graphics.text(font, together(chosen.getKey()), x, y + 12, Draw.theme().main(), false);
    }

    /** A player's supplies and pulls next to everyone's average. */
    private Component compared(final PlayerHistory.Totals totals) {
        final double faster = history.supplyAverage() - totals.supplyAverage();
        final Component supply = Double.isNaN(faster) ? Component.translatable(PREFIX + "players.no_supply")
                : Component.translatable(PREFIX + (faster >= 0 ? "players.faster" : "players.slower"),
                        seconds(Math.abs(faster)));
        return Double.isNaN(totals.latePercent()) ? supply : Component.translatable(PREFIX + "players.late", supply,
                Math.round(totals.latePercent()), Math.round(history.latePercent()));
    }

    /** How long won runs with this player take. */
    private Component together(final String name) {
        if (isUser(name)) {
            return Double.isNaN(runs.average()) ? Component.empty()
                    : Component.translatable(PREFIX + "runs.average", RunLog.RECENT, seconds(runs.average()));
        }
        final RunLog.Together together = runs.with(name);
        if (together == null) {
            return Component.translatable(PREFIX + "players.unknown");
        }
        final Component average = Component.translatable(PREFIX + "players.with", seconds(together.average()));
        return Double.isNaN(together.faster()) ? average : Component.translatable(PREFIX
                + (together.faster() >= 0 ? "players.with_faster" : "players.with_slower"), average,
                seconds(Math.abs(together.faster())));
    }

    private boolean isUser(final String name) {
        return name.equalsIgnoreCase(minecraft.getUser().getName());
    }

    private void drawEmpty(final GuiGraphicsExtractor graphics, final String key) {
        int y = top() + CONTENT_TOP + 20;
        for (final FormattedCharSequence line : font.split(Component.translatable(PREFIX + key), contentWidth())) {
            graphics.text(font, line, contentX(), y, Draw.MUTED, false);
            y += 11;
        }
    }

    private void drawScrollBar(final GuiGraphicsExtractor graphics, final int rows, final int visible) {
        if (rows > visible) {
            final float track = visible * PLAYER_ROW - 1;
            final float bar = Math.max(12, track * visible / rows);
            final float at = (track - bar) * scroll / (rows - visible);
            Draw.rounded(graphics, contentX() + contentWidth() + 3, top() + CONTENT_TOP + 16 + at, 2, bar, 1,
                    Draw.theme().main(), Draw.theme().deep());
        }
    }

    /** The rows of a table above two lines of details. */
    private int visibleRows() {
        return visiblePlayers() - 2;
    }

    private void drawPres(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
        final int x = contentX();
        int y = top() + CONTENT_TOP;
        final List<Component> titles = List.of(Component.translatable(PREFIX + "pre.runs"),
                Component.translatable(PREFIX + "pre.average"),
                Component.translatable(PREFIX + "pre.recent", PreTimes.RECENT),
                Component.translatable(PREFIX + "pre.record"));
        for (int i = 0; i < titles.size(); i++) {
            preCell(graphics, i, titles.get(i), y + 3, Draw.MUTED);
        }
        y += 16;
        PreSpot chosen = null;
        for (final PreSpot spot : PreSpot.values()) {
            final boolean hovered = mouseX >= x && mouseX < x + contentWidth() && mouseY >= y && mouseY < y + PRE_ROW;
            // Without the mouse on a spot, the one used most.
            if (hovered) {
                shownSpot = spot;
            }
            if (chosen == null || pres.all(spot).size() > pres.all(chosen).size()) {
                chosen = spot;
            }
            Draw.rounded(graphics, x, y, contentWidth(), PRE_ROW - 2, 4, hovered ? ROW_HOVER : ROW);
            graphics.text(font, spot.label(), x + 8, y + 5, Draw.TEXT, false);
            final double average = pres.average(spot);
            final double recent = pres.recent(spot);
            preCell(graphics, 0, Component.literal(String.valueOf(pres.all(spot).size())), y + 5, Draw.MUTED);
            preCell(graphics, 1, preTime(average), y + 5, Draw.TEXT);
            preCell(graphics, 2, preTime(recent), y + 5, Draw.side(Double.compare(average, recent)));
            preCell(graphics, 3, preTime(pres.best(spot)), y + 5, Draw.theme().main());
            y += PRE_ROW;
        }
        if (shownSpot != null) {
            chosen = shownSpot;
        }
        drawPreBars(graphics, chosen, y + 6);
    }

    /** The latest times at a spot, oldest on the left: a short bar is a fast one, and the best is marked. */
    private void drawPreBars(final GuiGraphicsExtractor graphics, final PreSpot spot, final int y) {
        final List<Double> latest = pres.latest(spot, PRE_BARS);
        if (latest.isEmpty()) {
            graphics.text(font, Component.translatable(PREFIX + "pre.empty", spot.label()), contentX(), y, Draw.MUTED,
                    false);
            return;
        }
        graphics.text(font, Component.translatable(PREFIX + "pre.latest", latest.size(), spot.label()), contentX(), y,
                Draw.MUTED, false);
        final double best = pres.best(spot);
        final double worst = Math.max(best + 1, latest.stream().mapToDouble(Double::doubleValue).max().orElse(best));
        final float step = (float) contentWidth() / PRE_BARS;
        final int bottom = top() + panelHeight() - 12;
        final int room = bottom - y - 14;
        for (int i = 0; i < latest.size(); i++) {
            final double time = latest.get(i);
            final float bar = (float) (4 + (room - 4) * (time - best) / (worst - best));
            final int color = time <= best ? Draw.theme().main() : Draw.side(Double.compare(pres.average(spot), time));
            Draw.rounded(graphics, contentX() + i * step, bottom - bar, step - 3, bar, 2, color);
        }
    }

    private void preCell(final GuiGraphicsExtractor graphics, final int column, final Component text, final int y,
                         final int color) {
        final int right = contentX() + contentWidth() - 8 - (3 - column) * PRE_COLUMN;
        graphics.text(font, text, right - font.width(text), y, color, false);
    }

    private static Component preTime(final double time) {
        return Component.literal(Double.isNaN(time) ? "-" : seconds(time));
    }

    private void drawRuns(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
        final List<RunLog.Entry> all = runs.all();
        if (all.isEmpty()) {
            drawEmpty(graphics, "runs.empty");
            return;
        }
        final int x = contentX();
        final int right = x + contentWidth();
        final BestTimes.Loss usual = runs.usualLoss();
        if (!Double.isNaN(runs.average())) {
            final Component summary = Component.translatable(PREFIX + "runs.average", RunLog.RECENT, seconds(runs.average()));
            graphics.text(font, summary, right - font.width(summary), top() + 13, Draw.MUTED, false);
        }
        int y = top() + CONTENT_TOP;
        runCell(graphics, 0, Component.translatable(PREFIX + "runs.total"), y + 3, Draw.MUTED);
        for (int i = 0; i < RUN_PHASES.size(); i++) {
            final KuudraPhase phase = RUN_PHASES.get(i);
            runCell(graphics, i + 1, Component.translatable(phase.nameKey()), y + 3,
                    usual != null && usual.phase() == phase ? Draw.BAD : Draw.MUTED);
        }
        y += 16;
        RunLog.Entry chosen = all.get(scroll);
        for (int i = scroll; i < Math.min(all.size(), scroll + visibleRows()); i++) {
            final RunLog.Entry run = all.get(i);
            final boolean hovered = mouseX >= x && mouseX < right && mouseY >= y && mouseY < y + PLAYER_ROW;
            if (hovered) {
                chosen = run;
            }
            Draw.rounded(graphics, x, y, contentWidth(), PLAYER_ROW - 1, 3, hovered ? ROW_HOVER : ROW);
            graphics.text(font, when(run.at()), x + 6, y + 3, Draw.MUTED, false);
            runCell(graphics, 0, run.won() ? Component.literal(seconds(run.total()))
                    : Component.translatable(PREFIX + "runs.failed"), y + 3, run.won() ? Draw.TEXT : Draw.BAD);
            final BestTimes.Loss loss = runs.loss(run);
            for (int column = 0; column < RUN_PHASES.size(); column++) {
                final KuudraPhase phase = RUN_PHASES.get(column);
                final Double time = run.times().get(phase);
                runCell(graphics, column + 1, Component.literal(time == null ? "-" : seconds(time)), y + 3,
                        loss != null && loss.phase() == phase ? Draw.BAD : Draw.MUTED);
            }
            y += PLAYER_ROW;
        }
        drawScrollBar(graphics, all.size(), visibleRows());
        y = top() + CONTENT_TOP + 16 + visibleRows() * PLAYER_ROW + 4;
        final String team = chosen.team().isEmpty() ? "-" : String.join(", ", chosen.team());
        final Component names = Component.translatable(PREFIX + "runs.team", team);
        graphics.text(font, font.plainSubstrByWidth(names.getString(), contentWidth()), x, y, Draw.TEXT, false);
        final Component mvp = Component.translatable(PREFIX + "runs.mvp", chosen.mvp() == null ? "-" : chosen.mvp());
        graphics.text(font, mvp, x, y + 12, Draw.theme().main(), false);
        if (usual != null) {
            final Component cost = Component.translatable(PREFIX + "runs.usual_loss",
                    Component.translatable(usual.phase().nameKey()), seconds(usual.seconds()));
            graphics.text(font, cost, right - font.width(cost), y + 12, Draw.BAD, false);
        }
    }

    private void runCell(final GuiGraphicsExtractor graphics, final int column, final Component text, final int y,
                         final int color) {
        final int right = contentX() + contentWidth() - 6 - (RUN_PHASES.size() - column) * RUN_COLUMN;
        graphics.text(font, text, right - font.width(text), y, color, false);
    }

    private static String seconds(final double seconds) {
        return String.format(Locale.ROOT, "%.1fs", seconds);
    }

    /** The time for today's runs, the date for older ones. */
    private static String when(final long millis) {
        final ZonedDateTime at = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault());
        return (at.toLocalDate().equals(LocalDate.now()) ? TIME : DATE).format(at);
    }

    private int columnRight(final Column column) {
        return contentX() + contentWidth() - 6 - (Column.values().length - 1 - column.ordinal()) * Column.WIDTH;
    }

    @Override
    public boolean mouseScrolled(final double x, final double y, final double horizontal, final double vertical) {
        if (page == Page.PLAYERS) {
            scroll = Math.clamp(scroll - (int) Math.signum(vertical), 0,
                    Math.max(0, players.size() - visibleRows()));
            return true;
        }
        if (page == Page.LOOKS && !phaseLooks && y >= skinsTop() && skins.all().size() > visibleSkins()) {
            skinScroll -= (int) Math.signum(vertical);
            rebuildWidgets();
            return true;
        }
        if (page == Page.RUNS) {
            scroll = Math.clamp(scroll - (int) Math.signum(vertical), 0,
                    Math.max(0, runs.all().size() - visibleRows()));
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void removed() {
        KuudraConfig.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private final class Tab extends GlowWidget {
        private final Page target;

        private Tab(final int x, final int y, final Page target) {
            super(x, y, SIDEBAR - 12, 12, target.title());
            this.target = target;
        }

        @Override
        public void onPress(final InputWithModifiers input) {
            open(target);
        }

        @Override
        protected void extractContents(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY,
                                       final float partialTick) {
            final float glow = glow(isHoveredOrFocused());
            final boolean chosen = page == target;
            if (chosen) {
                Draw.rounded(graphics, getX(), getY(), width, height, 5, Draw.fade(Draw.theme().main(), 0.28F),
                        Draw.fade(Draw.theme().deep(), 0.28F));
                Draw.rounded(graphics, getX(), getY() + 3, 2, height - 6, 1, Draw.theme().main(), Draw.theme().deep());
            } else if (glow > 0) {
                Draw.rounded(graphics, getX(), getY(), width, height, 5, Draw.fade(ROW_HOVER, glow));
            }
            graphics.text(font, getMessage(), getX() + 8, getY() + 3,
                    chosen ? Draw.TEXT : Draw.mix(Draw.MUTED, Draw.TEXT, glow), false);
        }
    }

    private final class Switch extends GlowWidget {
        private static final int SWITCH_WIDTH = 24;
        private final Component label;
        private final List<FormattedCharSequence> description;
        private final BooleanSupplier get;
        private final Consumer<Boolean> set;
        private float knob;
        private long lastKnob = Util.getMillis();

        private Switch(final int x, final int y, final String key, final BooleanSupplier get,
                       final Consumer<Boolean> set) {
            super(x, y, contentWidth(), 0, Component.empty());
            label = Component.translatable(PREFIX + "option." + key);
            description = font.split(Component.translatable(PREFIX + "option." + key + ".desc"),
                    contentWidth() - SWITCH_WIDTH - 24);
            this.get = get;
            this.set = set;
            knob = get.getAsBoolean() ? 1 : 0;
            setHeight(20 + description.size() * 10);
            describe();
        }

        private void describe() {
            setMessage(CommonComponents.optionStatus(label, get.getAsBoolean()));
        }

        @Override
        public void onPress(final InputWithModifiers input) {
            set.accept(!get.getAsBoolean());
            KuudraConfig.save();
            describe();
        }

        @Override
        protected void extractContents(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY,
                                       final float partialTick) {
            final float opacity = pageProgress();
            Draw.rounded(graphics, getX(), getY(), width, height, 5,
                    Draw.fade(Draw.mix(ROW, ROW_HOVER, glow(isHoveredOrFocused())), opacity));
            graphics.text(font, label, getX() + 8, getY() + 6, Draw.fade(Draw.TEXT, opacity), false);
            int y = getY() + 17;
            for (final FormattedCharSequence line : description) {
                graphics.text(font, line, getX() + 8, y, Draw.fade(Draw.MUTED, opacity), false);
                y += 10;
            }
            final long now = Util.getMillis();
            final float step = (now - lastKnob) / 130F;
            lastKnob = now;
            knob = Math.clamp(knob + (get.getAsBoolean() ? step : -step), 0F, 1F);
            final int x = getX() + width - SWITCH_WIDTH - 8;
            final float middle = getY() + height / 2F;
            Draw.rounded(graphics, x, middle - 6, SWITCH_WIDTH, 12, 6,
                    Draw.fade(Draw.mix(SWITCH_OFF, Draw.theme().main(), knob), opacity),
                    Draw.fade(Draw.mix(SWITCH_OFF, Draw.theme().deep(), knob), opacity));
            final float eased = knob * knob * (3 - 2 * knob);
            Draw.rounded(graphics, x + 2 + eased * (SWITCH_WIDTH - 12), middle - 4, 8, 8, 4,
                    Draw.fade(0xFFFFFFFF, opacity));
        }
    }

    /** A value to go through: click its left or right half, or scroll. */
    private final class Stepper extends GlowWidget {
        private static final int CONTROL = 86;
        private final Component label;
        private final Component description;
        private final IntConsumer change;
        private final Supplier<String> value;

        private Stepper(final int x, final int y, final String key, final IntConsumer change,
                        final Supplier<String> value) {
            super(x, y, contentWidth(), 30, Component.empty());
            label = Component.translatable(PREFIX + "option." + key);
            description = Component.translatable(PREFIX + "option." + key + ".desc");
            this.change = change;
            this.value = value;
            describe();
        }

        private void describe() {
            setMessage(CommonComponents.optionNameValue(label, Component.literal(value.get())));
        }

        private void step(final int steps) {
            change.accept(steps);
            describe();
        }

        private int controlX() {
            return getX() + width - CONTROL - 8;
        }

        @Override
        public void onClick(final MouseButtonEvent event, final boolean doubleClick) {
            step(event.x() < controlX() + CONTROL / 2F ? -1 : 1);
        }

        /** From the keyboard. */
        @Override
        public void onPress(final InputWithModifiers input) {
            step(1);
        }

        @Override
        public boolean mouseScrolled(final double x, final double y, final double horizontal, final double vertical) {
            step((int) Math.signum(vertical));
            return true;
        }

        @Override
        protected void extractContents(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY,
                                       final float partialTick) {
            final float opacity = pageProgress();
            Draw.rounded(graphics, getX(), getY(), width, height, 5,
                    Draw.fade(Draw.mix(ROW, ROW_HOVER, glow(isHoveredOrFocused())), opacity));
            graphics.text(font, label, getX() + 8, getY() + 6, Draw.fade(Draw.TEXT, opacity), false);
            graphics.text(font, description, getX() + 8, getY() + 17, Draw.fade(Draw.MUTED, opacity), false);
            Draw.rounded(graphics, controlX(), getY() + 7, CONTROL, 16, 5, Draw.fade(SWITCH_OFF, opacity));
            final int y = getY() + 11;
            final String text = value.get();
            graphics.text(font, "<", controlX() + 6, y, Draw.fade(Draw.theme().main(), opacity), false);
            Draw.textRight(graphics, font, ">", controlX() + CONTROL - 6, y, Draw.fade(Draw.theme().main(), opacity));
            graphics.text(font, text, controlX() + (CONTROL - font.width(text)) / 2, y,
                    Draw.fade(Draw.TEXT, opacity), false);
        }
    }

    /** A small switch without a description: filled while it is on. */
    private static final class Chip extends GlowWidget {
        private final BooleanSupplier get;
        private final Consumer<Boolean> set;

        private Chip(final int x, final int y, final int width, final String key, final BooleanSupplier get,
                     final Consumer<Boolean> set) {
            super(x, y, width, 20, Component.translatable(PREFIX + "option." + key));
            this.get = get;
            this.set = set;
        }

        @Override
        public void onPress(final InputWithModifiers input) {
            set.accept(!get.getAsBoolean());
            KuudraConfig.save();
        }

        @Override
        protected void extractContents(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY,
                                       final float partialTick) {
            final int plain = Draw.mix(ROW, ROW_HOVER, glow(isHoveredOrFocused()));
            final boolean on = get.getAsBoolean();
            Draw.rounded(graphics, getX(), getY(), width, height, 5, on ? Draw.theme().main() : plain,
                    on ? Draw.theme().deep() : plain);
            final Font font = Minecraft.getInstance().font;
            graphics.text(font, getMessage(), getX() + (width - font.width(getMessage())) / 2, getY() + 6,
                    on ? Draw.TEXT : Draw.MUTED, false);
        }
    }

    /** The face of one of the user's skins; a click switches it on or off. */
    private final class SkinTile extends GlowWidget {
        private final CustomSkins.Skin skin;

        private SkinTile(final int x, final int y, final CustomSkins.Skin skin) {
            super(x, y, SKIN_TILE, SKIN_TILE, Component.literal(skin.file()));
            this.skin = skin;
        }

        @Override
        public void onPress(final InputWithModifiers input) {
            skins.toggle(skin);
        }

        @Override
        protected void extractContents(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY,
                                       final float partialTick) {
            final int plain = Draw.mix(SWITCH_OFF, ROW_HOVER, glow(isHoveredOrFocused()));
            Draw.rounded(graphics, getX(), getY(), width, height, 4, skin.on() ? Draw.theme().main() : plain,
                    skin.on() ? Draw.theme().deep() : plain);
            Draw.face(graphics, font, skin.look(), skin.file(), getX() + 2, getY() + 2, SKIN_TILE - 4,
                    skin.on() ? 1F : 0.35F);
        }
    }

    private final class Header extends GlowWidget {
        private final Column column;

        private Header(final Column column) {
            super(columnRight(column) - Column.WIDTH + 6, top() + CONTENT_TOP, Column.WIDTH, 13,
                    Component.literal(column.label));
            this.column = column;
        }

        @Override
        public void onPress(final InputWithModifiers input) {
            sorted = column;
            scroll = 0;
            sort();
        }

        @Override
        protected void extractContents(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY,
                                       final float partialTick) {
            final int color = sorted == column ? Draw.theme().main()
                    : Draw.mix(Draw.MUTED, Draw.TEXT, glow(isHoveredOrFocused()));
            Draw.textRight(graphics, font, column.label, columnRight(column), getY() + 3, color);
        }
    }

    private static final class Swatch extends GlowWidget {
        private final Theme theme;

        private Swatch(final int x, final int y, final Theme theme) {
            super(x, y, 18, 18, Component.literal(theme.name().toLowerCase(Locale.ROOT)));
            this.theme = theme;
        }

        @Override
        public void onPress(final InputWithModifiers input) {
            KuudraConfig.get().theme = theme;
            KuudraConfig.save();
        }

        @Override
        protected void extractContents(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY,
                                       final float partialTick) {
            final float ring = Draw.theme() == theme ? 1F : 0.4F * glow(isHoveredOrFocused());
            Draw.rounded(graphics, getX(), getY(), 18, 18, 9, Draw.fade(0xFFFFFFFF, ring));
            Draw.rounded(graphics, getX() + 1.5F, getY() + 1.5F, 15, 15, 7.5F, ROW);
            Draw.rounded(graphics, getX() + 3, getY() + 3, 12, 12, 6, theme.main(), theme.deep());
        }
    }
}

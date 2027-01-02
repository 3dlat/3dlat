package com.kuudrasuite.test;

import com.kuudrasuite.KuudraSuiteClient;
import com.kuudrasuite.config.KuudraConfig;
import com.kuudrasuite.feature.look.CustomSkins;
import com.kuudrasuite.feature.look.MobLook;
import com.kuudrasuite.feature.look.Rage;
import com.kuudrasuite.feature.run.PreSpot;
import com.kuudrasuite.feature.run.RunReporter;
import com.kuudrasuite.feature.weapon.HitSound;
import com.kuudrasuite.integration.LocationState;
import com.kuudrasuite.tracker.KuudraPhase;
import com.kuudrasuite.tracker.TentacleWatcher;
import net.minecraft.core.registries.BuiltInRegistries;
import com.kuudrasuite.ui.SettingsScreen;
import com.kuudrasuite.ui.hud.HudEditor;
import com.kuudrasuite.ui.hud.HudLayout;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Giant;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Plays Elle's lines and real arrows in a test world, and records what would go to the party. */
public final class KuudraSuiteGameTest implements ClientModInitializer, FabricClientGameTest {
    private static final List<String> PARTY = new CopyOnWriteArrayList<>();
    private static final int MATE_ID = 987654;
    private static final String START = "Okay adventurers, I will go and fish up Kuudra!";
    private static final String SUPPLIED = "OMG! Great work collecting my supplies!";
    private static final String BALLISTA = "Phew! The Ballista is finally ready!";
    private static final String POD = " destroyed one of Kuudra's pods!";
    private static final String FINAL = "POW! SURELY THAT'S IT!";
    private static final String LAST_BREATH_BOW = "bow[custom_name=\"Heroic Last Breath\"]";
    /** Middle of the first page tab, and the distance between tabs, in the 854x480 test window. */
    private static final int TAB_TOP = 106;
    private static final int TAB_STEP = 26;

    @Override
    public void onInitializeClient() {
        // The first-start notice would cover the title screen the test framework waits for.
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            KuudraConfig.get().disclaimerAccepted = true;
            KuudraConfig.get().kuudraDataLogging = true;
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(
                Commands.literal("pc").then(Commands.argument("text", StringArgumentType.greedyString())
                        .executes(command -> {
                            final String text = StringArgumentType.getString(command, "text");
                            PARTY.add(text);
                            // Refuses the very first message, like Hypixel does after another one.
                            command.getSource().sendSystemMessage(Component.literal(PARTY.size() == 1
                                    ? "Woah slow down, you're doing that too fast!" : "Party > [MVP] me: " + text));
                            return 1;
                        }))));
    }

    @Override
    public void runTest(final ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getServer().runCommand("gamemode creative @a");
            context.waitTicks(20);
            final String part = System.getProperty("kuudrasuite.part", "");
            if (!part.equals("2")) {
                skins(context);
                menu(context);
                editor(context);
                lastBreath(context, world);
                looks(context, world);
            }
            if (!part.equals("1")) {
                weapon(context, world);
                rend(context, world);
                pearl(context, world);
                runs(context, world);
                pres(context, world);
                replies(context, world);
                leaving(context, world);
            }
        }
    }

    /** One of the game's own skins saved as a file stands in for the user's picture. */
    private static void skins(final ClientGameTestContext context) {
        final int[] result = context.computeOnClient(client -> {
            final CustomSkins skins = KuudraSuiteClient.customSkins();
            try (Stream<Path> old = Files.list(skins.folder())) {
                for (final Path file : old.toList()) {
                    Files.delete(file);
                }
                final Path folder = Files.createTempDirectory("skins");
                final Path good = folder.resolve("noor.png");
                try (InputStream in = client.getResourceManager().open(
                        Identifier.withDefaultNamespace("textures/entity/player/slim/noor.png"))) {
                    Files.copy(in, good);
                }
                final Path wrong = folder.resolve("wrong.png");
                try (NativeImage image = new NativeImage(50, 50, true)) {
                    image.writeToFile(wrong);
                }
                final Path broken = Files.writeString(folder.resolve("broken.png"), "no picture");
                final int added = (skins.add(good) ? 1 : 0) + (skins.add(wrong) ? 10 : 0) + (skins.add(broken) ? 100 : 0);
                skins.load();
                return new int[] {added, skins.all().size(),
                        skins.all().getFirst().look().model() == PlayerModelType.SLIM ? 1 : 0};
            } catch (final IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        check("only the real skin is added, with slim arms: " + Arrays.toString(result),
                Arrays.equals(result, new int[] {1, 1, 1}));
    }

    /** Asks Mojang for a real skin, so this needs the internet. */
    private static void addPlayer(final ClientGameTestContext context, final String name, final int expected) {
        clickAt(context, 420, 385);
        context.getInput().typeChars(name);
        clickAt(context, 420, 415);
        for (int i = 0; i < 20 && skinCount(context) < expected; i++) {
            context.waitTicks(10);
        }
        context.waitTicks(10);
        check("skins after adding \"" + name + "\": " + skinCount(context), skinCount(context) == expected);
        for (int i = 0; i < 16; i++) {
            clickAt(context, 420, 385);
            context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        }
    }

    private static int skinCount(final ClientGameTestContext context) {
        return context.computeOnClient(client -> KuudraSuiteClient.customSkins().all().size());
    }

    private static boolean skinOn(final ClientGameTestContext context) {
        return context.computeOnClient(client -> KuudraSuiteClient.customSkins().all().getFirst().on());
    }

    private static void menu(final ClientGameTestContext context) {
        open(context, "/kuudrasuite");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(2);
        open(context, "/3dlat");
        clickAt(context, 575, 100);
        check("a click on the first switch turns it off",
                !context.computeOnClient(client -> KuudraConfig.get().lastBreathTracker));
        clickAt(context, 575, 100);
        check("and on again", context.computeOnClient(client -> KuudraConfig.get().lastBreathTracker));
        for (int tab = 0; tab < 11; tab++) {
            clickAt(context, 90, TAB_TOP + TAB_STEP * tab);
            if (tab == 4) {
                clickAt(context, 790, 180);
                check("the delay goes up: " + delay(context), delay(context) == 2.25F);
                clickAt(context, 685, 180);
                check("and down: " + delay(context), delay(context) == 2F);
            }
            if (tab == 8) {
                clickAt(context, 545, 400);
                check("a click on a skin turns it off", !skinOn(context));
                clickAt(context, 545, 400);
                check("and on again", skinOn(context));
                addPlayer(context, "not a name", 1);
                addPlayer(context, "jeb_", 2);
            }
            if (tab == 2) {
                clickAt(context, 790, 170);
                clickAt(context, 790, 170);
                check("target after two steps", context.computeOnClient(client -> KuudraConfig.get().targetSeconds) == 55.5F);
            }
            context.takeScreenshot("page " + tab);
            if (tab == 8) {
                clickAt(context, 780, 50);
                clickAt(context, 790, 310);
                context.takeScreenshot("phase looks");
                check("Kuudra has a look for the last phase only", context.computeOnClient(client ->
                        KuudraConfig.get().phaseLooks.keySet()).equals(Set.of(KuudraPhase.FINAL)));
                clickAt(context, 685, 310);
                check("and none again", context.computeOnClient(client -> KuudraConfig.get().phaseLooks.isEmpty()));
                clickAt(context, 780, 50);
            }
        }
    }

    private static float delay(final ClientGameTestContext context) {
        return context.computeOnClient(client -> KuudraConfig.get().pearlAfterPodSeconds);
    }

    /** Opened from the menu: drag a card, resize it, and put it back. */
    private static void editor(final ClientGameTestContext context) {
        final TestInput input = context.getInput();
        clickAt(context, 90, 400);
        check("Move cards opens the editor", context.computeOnClient(client ->
                client.gui.screen() instanceof HudEditor));
        context.takeScreenshot("editor");
        final HudLayout.Place before = lastBreathPlace(context);
        // The Last Breath card starts at the left edge, below the team card.
        input.setCursorPos(60, 190);
        context.waitTick();
        input.holdMouse(0);
        context.waitTick();
        input.setCursorPos(400, 200);
        context.waitTicks(2);
        input.setCursorPos(560, 300);
        context.waitTicks(2);
        context.takeScreenshot("dragging");
        input.releaseMouse(0);
        input.scroll(1);
        context.waitTicks(2);
        final HudLayout.Place after = lastBreathPlace(context);
        check("card moved and resized: " + before + " -> " + after,
                after.x() > before.x() + 0.3F && after.y() > before.y() + 0.15F && after.scale() > 1.05F);
        context.takeScreenshot("moved");
        input.pressMouse(1);
        context.waitTicks(2);
        check("right click puts it back", lastBreathPlace(context).equals(before));
        input.pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(2);
        input.pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(2);
    }

    private static HudLayout.Place lastBreathPlace(final ClientGameTestContext context) {
        return context.computeOnClient(client -> HudLayout.get(KuudraSuiteClient.lastBreath().card()));
    }

    private static void lastBreath(final ClientGameTestContext context, final TestSingleplayerContext world) {
        final String me = context.computeOnClient(client -> client.player.getScoreboardName());
        hold(world, LAST_BREATH_BOW);
        context.waitTicks(5);
        shoot(context);
        check("not counted outside Kuudra: " + shots(context), shots(context).isEmpty());

        missing(context, world, "party message is off at first");
        check("nothing sent: " + PARTY, PARTY.isEmpty());
        context.runOnClient(client -> {
            KuudraConfig.get().lastBreathPartyMessage = true;
            KuudraConfig.get().safeMode = true;
        });
        missing(context, world, "Safe Mode");
        check("nothing sent in Safe Mode: " + PARTY, PARTY.isEmpty());
        context.runOnClient(client -> KuudraConfig.get().safeMode = false);
        missing(context, world, "party message on");
        check("sent again after a refusal: " + PARTY, PARTY.equals(List.of("No Last Breath!", "No Last Breath!")));

        elle(world, START);
        context.waitTicks(5);
        shoot(context);
        check("nothing sent before the supplies are done: " + PARTY, PARTY.size() == 2);
        hold(world, "bow");
        context.waitTicks(15);
        shoot(context);
        check("own shot, and no normal bow: " + shots(context), shots(context).equals(Map.of(me, 1)));
        hold(world, "air");
        addMate(context, "Teammate");
        context.waitTicks(5);
        final int before = alerts(context);
        elle(world, SUPPLIED);
        context.waitTicks(20);
        world.getServer().runCommand("execute at @p run summon arrow ~8 ~1.6 ~1");
        context.waitTicks(5);
        check("teammate shot: " + shots(context), shots(context).equals(Map.of(me, 1, "Teammate", 1)));
        context.takeScreenshot("last breath");
        context.waitTicks(100);
        check("no alert after shots", alerts(context) == before);
        check("party told once, with everybody: " + PARTY, PARTY.size() == 3
                && PARTY.get(2).equals("Last Breath: " + me + " x1, Teammate x1"));
        removeMate(context);
        worldReplaced(context, world, me);
    }

    /** The game makes a new world object in the middle of a run; the run has to go on. */
    private static void worldReplaced(final ClientGameTestContext context, final TestSingleplayerContext world,
                                      final String me) {
        elle(world, START);
        context.waitTicks(5);
        check("a new run starts at zero: " + shots(context), shots(context).isEmpty());
        context.takeScreenshot("last breath zero");
        world.getServer().runCommand("execute in minecraft:the_end run tp @a 0 120 0");
        context.waitTicks(60);
        hold(world, LAST_BREATH_BOW);
        context.waitTicks(5);
        shoot(context);
        elle(world, SUPPLIED);
        context.waitTicks(90);
        check("shots count after a new world: " + PARTY, PARTY.size() == 4
                && PARTY.get(3).equals("Last Breath: " + me + " x1"));
        hold(world, "air");
        world.getServer().runCommand("execute in minecraft:overworld run tp @a 0 -60 0");
        context.waitTicks(60);
    }

    private static void weapon(final ClientGameTestContext context, final TestSingleplayerContext world) {
        check("the game has every hit sound", context.computeOnClient(client -> Arrays.stream(HitSound.values())
                .allMatch(sound -> sound.sound() == null
                        || BuiltInRegistries.SOUND_EVENT.containsKey(sound.sound().location()))));
        hold(world, "bow");
        context.waitTicks(5);
        arrowHit(context, world);
        check("no sound before one is chosen", weaponHits(context) == 0);
        open(context, "/3dlat");
        clickAt(context, 90, TAB_TOP + TAB_STEP * 9);
        clickAt(context, 790, 165);
        clickAt(context, 790, 235);
        clickAt(context, 790, 235);
        context.takeScreenshot("weapon");
        final String rune = context.computeOnClient(client -> KuudraSuiteClient.weaponRunes().held().toString());
        check("the bow has a sound and an effect: " + rune, rune.equals("Rune[sound=MEOW, effect=HEARTS]"));
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(2);
        final int before = weaponHits(context);
        arrowHit(context, world);
        check("an arrow's hit plays it", weaponHits(context) == before + 1);
        context.takeScreenshot("weapon effect");
        hold(world, "diamond_sword");
        context.waitTicks(5);
        arrowHit(context, world);
        check("another weapon does not", weaponHits(context) == before + 1);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(3);
        check("a right click without a sound plays none", weaponHits(context) == before + 1);
        context.runOnClient(client -> KuudraSuiteClient.weaponRunes().changeSound(1));
        final int sword = weaponHits(context);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(3);
        check("a right click with the sword plays it", weaponHits(context) == sword + 1);
        context.runOnClient(client -> KuudraSuiteClient.weaponRunes().changeSound(-1));
        final int bow = weaponHits(context);
        hold(world, "bow");
        context.waitTicks(5);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(3);
        check("drawing the bow is no hit", weaponHits(context) == bow);
        world.getServer().runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 0");
        world.getServer().runCommand("execute at @p run summon pig ~ ~ ~2 {NoAI:1b,Tags:[\"hit\"]}");
        context.waitTicks(10);
        context.getInput().setCursorPos(427, 240);
        context.runOnClient(client -> client.gameMode.attack(client.player, client.level.getEntities(client.player,
                client.player.getBoundingBox().inflate(4)).getFirst()));
        context.waitTicks(2);
        check("a blow plays it too", weaponHits(context) == bow + 1);
        world.getServer().runCommand("kill @e[tag=hit]");
        context.runOnClient(client -> {
            KuudraSuiteClient.weaponRunes().changeSound(-1);
            KuudraSuiteClient.weaponRunes().changeEffect(-2);
        });
        hold(world, "air");
        context.waitTicks(5);
    }

    /** What the server sends to an archer whose arrow has hit. */
    private static void arrowHit(final ClientGameTestContext context, final TestSingleplayerContext world) {
        world.getServer().runCommand("execute as @p at @s run playsound entity.arrow.hit_player player @s");
        context.waitTicks(5);
    }

    private static int weaponHits(final ClientGameTestContext context) {
        return context.computeOnClient(client -> KuudraSuiteClient.weaponRunes().hits());
    }

    /** Every look is drawn once; outside Kuudra and for the supply giants nothing changes. */
    private static void looks(final ClientGameTestContext context, final TestSingleplayerContext world) {
        world.getServer().runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 0");
        world.getServer().runCommand("execute at @p run summon magma_cube ~ ~ ~32 {Size:29,NoAI:1b,Rotation:[180f,0f],Tags:[\"look\"]}");
        for (int i = 0; i < 5; i++) {
            world.getServer().runCommand("execute at @p run summon magma_cube ~" + (i * 2 - 4)
                    + " ~ ~7 {Size:2,NoAI:1b,Rotation:[180f,0f],Tags:[\"look\"]}");
        }
        world.getServer().runCommand("execute at @p run summon magma_cube ~-24 ~ ~22 {Size:12,NoAI:1b,Tags:[\"look\",\"tent\"]}");
        world.getServer().runCommand("execute at @p run summon giant ~20 ~ ~10 {NoAI:1b,Tags:[\"look\"]}");
        // From the command, because hits of an earlier test run are still in the file.
        context.runOnClient(client -> client.getConnection().sendCommand("3dlat tentacle reset"));
        elle(world, START);
        context.waitTicks(10);
        for (final MobLook look : MobLook.values()) {
            context.runOnClient(client -> {
                KuudraConfig.get().kuudraLook = look;
                KuudraConfig.get().mobLook = look;
                KuudraConfig.get().tentacleLook = look;
            });
            context.waitTicks(3);
            final String drawn = drawn(context);
            check(look + " draws " + drawn, drawn.equals(Map.of(MobLook.NORMAL, "giant magma_cube", MobLook.CAT,
                    "cat giant", MobLook.JERRY, "giant villager", MobLook.GIRLS, "giant player", MobLook.TEAM, "giant player",
                    MobLook.CUSTOM, "giant player", MobLook.OCTOPUS_ARM, "giant squid", MobLook.BIRDS, "giant player")
                    .getOrDefault(look, drawn)) && drawn.startsWith("giant") | drawn.endsWith("giant"));
            context.takeScreenshot("look " + look);
        }
        context.runOnClient(client -> {
            KuudraConfig.get().mobLook = MobLook.BIRDS;
            KuudraConfig.get().rage = Rage.ALWAYS;
            KuudraConfig.get().phaseLooks.put(KuudraPhase.SUPPLIES, MobLook.TOUCAN);
        });
        context.waitTicks(3);
        check("the phase's look is a mad toucan: " + kuudraSkin(context), kuudraSkin(context).endsWith("heads/toucan_2.png"));
        context.takeScreenshot("rage");
        context.runOnClient(client -> KuudraConfig.get().rage = Rage.HEALTH);
        for (final String[] mood : new String[][] {{"1f", "toucan"}, {"0.5f", "toucan_1"}, {"0.1f", "toucan_2"}}) {
            final float share = Float.parseFloat(mood[0]);
            context.runOnClient(client -> client.level.entitiesForRendering().forEach(entity -> {
                if (entity instanceof MagmaCube cube && cube.getSize() == 30) {
                    cube.setHealth(cube.getMaxHealth() * share);
                }
            }));
            context.waitTicks(2);
            check("at " + mood[0] + " of his health: " + kuudraSkin(context),
                    kuudraSkin(context).endsWith("/" + mood[1] + ".png"));
        }
        context.runOnClient(client -> KuudraConfig.get().phaseLooks.clear());
        for (final String effect : List.of("upside down", "big heads", "disco")) {
            context.runOnClient(client -> {
                final KuudraConfig config = KuudraConfig.get();
                config.kuudraLook = MobLook.CUSTOM;
                config.mobLook = MobLook.GIRLS;
                config.tentacleLook = MobLook.OCTOPUS_ARM;
                config.upsideDown = effect.equals("upside down");
                config.bigHeads = effect.equals("big heads");
                config.disco = effect.equals("disco");
            });
            context.waitTicks(3);
            context.takeScreenshot("effect " + effect);
        }
        context.runOnClient(client -> KuudraConfig.get().disco = false);
        context.runOnClient(client -> KuudraConfig.get().kuudraLook = MobLook.CUSTOM_HEAD);
        context.waitTicks(3);
        check("the user's skin is on Kuudra", context.computeOnClient(client -> {
            for (final Entity entity : client.level.entitiesForRendering()) {
                if (entity instanceof MagmaCube cube && cube.getSize() == 30) {
                    return client.getEntityRenderDispatcher().extractEntity(entity, 1F) instanceof AvatarRenderState state
                            && state.skin.body().texturePath().getNamespace().equals("kuudrasuite");
                }
            }
            return false;
        }));
        context.runOnClient(client -> KuudraConfig.get().kuudraLook = MobLook.CAT);
        context.runOnClient(client -> KuudraConfig.get().mobLook = MobLook.JERRY);
        context.runOnClient(client -> KuudraConfig.get().tentacleLook = MobLook.SHOES);
        context.waitTicks(3);
        context.takeScreenshot("look mixed");
        check("no card far from the tentacle", !danger(context));
        check("a safe tentacle is green", Boolean.FALSE.equals(reaches(context)));
        context.takeScreenshot("tentacle safe");
        world.getServer().runCommand("execute as @p at @s run tp @e[tag=tent] ~-6 ~ ~");
        context.waitTicks(10);
        check("next to it is not", danger(context));
        check("a dangerous one is red", Boolean.TRUE.equals(reaches(context)));
        world.getServer().runCommand("execute as @p at @s run tp @e[tag=tent] ~-10 ~ ~16");
        context.waitTicks(10);
        context.takeScreenshot("tentacle red");
        world.getServer().runCommand("execute as @p at @s run tp @e[tag=tent] ~-6 ~ ~");
        context.waitTicks(10);
        context.takeScreenshot("tentacle");
        final int hits = tentacleHits(context);
        say(world, "Kuudra's Tentacle hit you for 5,819.6 true damage.");
        say(world, "Kuudra's Tentacle hit you for 5,819.6 true damage.");
        context.waitTicks(3);
        check("two lines of one attack are measured once", tentacleHits(context) == hits + 1);
        final double measured = context.computeOnClient(client -> KuudraSuiteClient.tentacles().reach().last());
        check("at the tentacle's distance: " + measured, Math.abs(measured - 6) < 0.5);
        context.runOnClient(client -> KuudraConfig.get().kuudraLook = MobLook.NORMAL);
        context.runOnClient(client -> KuudraConfig.get().mobLook = MobLook.NORMAL);
        context.runOnClient(client -> KuudraConfig.get().tentacleLook = MobLook.NORMAL);
        world.getServer().runCommand("kill @e[tag=look]");
        context.waitTicks(30);
        check("no card without a tentacle, also where one has hit", !danger(context));
        world.getServer().runCommand("execute as @p at @s run tp @s ~-5 ~ ~");
        context.waitTicks(5);
        say(world, "DEFEAT");
        context.waitTicks(50);
    }

    private static String kuudraSkin(final ClientGameTestContext context) {
        return context.computeOnClient(client -> {
            for (final Entity entity : client.level.entitiesForRendering()) {
                if (entity instanceof MagmaCube cube && cube.getSize() == 30 && client.getEntityRenderDispatcher()
                        .extractEntity(entity, 1F) instanceof AvatarRenderState state) {
                    return state.skin.body().texturePath().toString();
                }
            }
            return "none";
        });
    }

    private static Boolean reaches(final ClientGameTestContext context) {
        return context.computeOnClient(client -> {
            for (final Entity entity : client.level.entitiesForRendering()) {
                if (TentacleWatcher.isTentacle(entity)) {
                    return KuudraSuiteClient.tentacles().reaches(entity);
                }
            }
            return null;
        });
    }

    private static int tentacleHits(final ClientGameTestContext context) {
        return context.computeOnClient(client -> KuudraSuiteClient.tentacles().reach().measuredHits());
    }

    private static boolean danger(final ClientGameTestContext context) {
        return context.computeOnClient(client -> KuudraSuiteClient.tentacles().danger());
    }

    /** The kinds of things drawn for the mobs of the looks check. */
    private static String drawn(final ClientGameTestContext context) {
        return context.computeOnClient(client -> {
            final Set<String> kinds = new TreeSet<>();
            for (final Entity entity : client.level.entitiesForRendering()) {
                if (entity instanceof MagmaCube || entity instanceof Giant) {
                    kinds.add(EntityType.getKey(client.getEntityRenderDispatcher().extractEntity(entity, 1F).entityType)
                            .getPath());
                }
            }
            return String.join(" ", kinds);
        });
    }

    /** A giant magma cube loses a big share of its health in the final phase, next to one that stays at 1. */
    private static void rend(final ClientGameTestContext context, final TestSingleplayerContext world) {
        world.getServer().runCommand("execute at @p run summon magma_cube ~30 ~ ~40 "
                + "{Size:29,NoAI:1b,Tags:[\"boss\"],Health:1f}");
        context.waitTicks(5);
        world.getServer().runCommand("execute at @p run summon magma_cube ~ ~ ~40 "
                + "{Size:29,NoAI:1b,Tags:[\"boss\",\"real\"],attributes:[{id:\"max_health\",base:1000}],Health:1000f}");
        elle(world, FINAL);
        context.waitTicks(20);
        final int before = pulls(context);
        world.getServer().runCommand("damage @e[tag=real,limit=1] 1 generic");
        context.waitTicks(20);
        check("small hit is no pull", pulls(context) == before);
        world.getServer().runCommand("damage @e[tag=real,limit=1] 100 generic");
        context.waitTicks(20);
        check("big hit is one pull", pulls(context) == before + 1);
        world.getServer().runCommand("damage @e[tag=real,limit=1] 30 generic");
        context.waitTicks(20);
        check("normal damage is no pull", pulls(context) == before + 1);
        world.getServer().runCommand("kill @e[tag=boss]");
        context.waitTicks(30);
        say(world, "KUUDRA DOWN!");
        context.waitTicks(50);
        check("the killing hit is one pull", pulls(context) == before + 2);
    }

    /** The reminder comes after the chosen delay, and not at all when the pearl is already on its way. */
    private static void pearl(final ClientGameTestContext context, final TestSingleplayerContext world) {
        final String me = context.computeOnClient(client -> client.player.getScoreboardName());
        final int before = reminders(context);
        context.runOnClient(client -> KuudraConfig.get().pearlAfterPodSeconds = 1F);
        elle(world, START);
        elle(world, BALLISTA);
        context.waitTicks(30);
        check("no reminder before a pod breaks", reminders(context) == before);
        say(world, "Ann" + POD);
        context.waitTicks(35);
        check("no reminder when somebody else breaks it", reminders(context) == before);
        say(world, me + POD);
        context.waitTicks(10);
        check("no reminder before the delay", reminders(context) == before);
        context.waitTicks(20);
        check("one reminder after it", reminders(context) == before + 1);
        context.takeScreenshot("pearl");
        elle(world, START);
        hold(world, "ender_pearl");
        context.waitTicks(5);
        elle(world, BALLISTA);
        say(world, me + POD);
        context.waitTicks(5);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(35);
        check("no reminder when it was already thrown", reminders(context) == before + 1);
        elle(world, START);
        elle(world, BALLISTA);
        say(world, me + POD);
        context.waitTicks(5);
        elle(world, FINAL);
        context.waitTicks(30);
        check("no reminder once the skip has begun", reminders(context) == before + 1);
        hold(world, "air");
        say(world, "DEFEAT");
        context.runOnClient(client -> KuudraConfig.get().pearlAfterPodSeconds = 2F);
        context.waitTicks(50);
    }

    private static int reminders(final ClientGameTestContext context) {
        return context.computeOnClient(client -> KuudraSuiteClient.pearlReminder().reminders());
    }

    /** Three whole won runs with IQ's lines: the first sets the times, the second is slow, the third a record. */
    private static void runs(final ClientGameTestContext context, final TestSingleplayerContext world) {
        context.runOnClient(client -> {
            KuudraConfig.get().runSummaryPartyMessage = true;
            KuudraConfig.get().lastBreathPartyMessage = false;
        });
        PARTY.clear();
        PARTY.add("(so that nothing is refused)");
        run(context, world, 20, 20);
        check("summary to the party: " + PARTY, PARTY.size() == 2
                && PARTY.get(1).equals("MVP Ann | Fastest supply Ann 14.9s | Best pull Ann 74.6M"));
        final String me = context.computeOnClient(client -> client.player.getScoreboardName());
        run(context, world, 60, 20);
        say(world, "[IQ] " + me + " pulled for 54.54M damage at 2.56s.");
        say(world, "[IQ] " + me + " and Ann pulled for 130.20M damage at 2.29s.");
        context.waitTicks(15);
        final String rend = context.computeOnClient(client -> KuudraSuiteClient.pullStats().last() + " "
                + KuudraSuiteClient.pullStats().average());
        check("own rend damage: " + rend, rend.equals("130.2M by 2 54.5M"));
        context.takeScreenshot("slow run");
        check("MVP again: " + PARTY, PARTY.size() == 3 && PARTY.get(2).startsWith("MVP Ann (2 in a row) | "));
        addMate(context, "Ann");
        context.runOnClient(client -> KuudraConfig.get().targetSeconds = 55);
        final int rockets = rockets(context);
        run(context, world, 20, 4);
        check("fireworks for the record: " + (rockets(context) - rockets), rockets(context) > rockets);
        context.takeScreenshot("record");
        context.runOnClient(client -> client.getConnection().sendCommand("3dlat note ann slow at supplies"));
        context.waitTicks(3);
        check("a note about Ann", context.computeOnClient(client -> KuudraSuiteClient.notes().get("Ann"))
                .equals("slow at supplies"));
        say(world, "Party Finder > Ann joined the group! (Combat Level 60)");
        elle(world, START);
        context.waitTicks(75);
        final RunReporter.Pace pace = context.computeOnClient(client -> KuudraSuiteClient.runReporter().pace());
        check("the pace against the best run: " + pace, pace != null && pace.seconds() > 1 && pace.behind() > 0 && pace.expected() > pace.seconds());
        context.takeScreenshot("pace");
        context.takeScreenshot("team");
        removeMate(context);
        open(context, "/3dlat");
        clickAt(context, 90, TAB_TOP + TAB_STEP * 5);
        context.takeScreenshot("players");
        clickAt(context, 90, TAB_TOP + TAB_STEP * 7);
        context.getInput().setCursorPos(500, 150);
        context.waitTicks(2);
        context.takeScreenshot("last runs");
        final String logged = context.computeOnClient(client -> KuudraSuiteClient.runs().all().stream().limit(3)
                .map(run -> run.won() + " " + run.times().size() + " " + run.mvp() + " " + run.team()).toList().toString());
        check("the three runs are in the log: " + logged,
                logged.equals("[true 4 Ann [Ann], true 4 Ann [], true 4 Ann []]"));
    }

    /** The team gives up and is sent to a new server, so no end message comes. */
    private static void leaving(final ClientGameTestContext context, final TestSingleplayerContext world) {
        location(context, "mini1A");
        elle(world, START);
        context.waitTicks(5);
        final int logged = context.computeOnClient(client -> KuudraSuiteClient.runs().all().size());
        location(context, "mini1B");
        check("leaving during the supplies is a fresh start", context.computeOnClient(client ->
                KuudraSuiteClient.runs().all().size()) == logged);
        elle(world, START);
        context.waitTicks(5);
        elle(world, SUPPLIED);
        context.waitTicks(5);
        elle(world, BALLISTA);
        context.waitTicks(5);
        location(context, "mini1B");
        check("the same server goes on", context.computeOnClient(client -> KuudraSuiteClient.phaseTracker().phase())
                == KuudraPhase.STUN_DPS);
        location(context, "mini1C");
        check("another server waits for a new run", context.computeOnClient(client ->
                KuudraSuiteClient.phaseTracker().phase()) == KuudraPhase.WAITING);
        check("and the clock stops", context.computeOnClient(client -> KuudraSuiteClient.runReporter().pace() == null));
        check("the left run is lost: " + newestRun(context), newestRun(context).equals("false [SUPPLIES, BUILD]"));
        final long size = logSize(context);
        context.runOnClient(client -> KuudraConfig.get().kuudraDataLogging = false);
        elle(world, START);
        context.waitTicks(25);
        elle(world, SUPPLIED);
        context.waitTicks(5);
        check("nothing is logged when switched off", logSize(context) == size);
    }

    private static void location(final ClientGameTestContext context, final String server) {
        context.runOnClient(client -> KuudraSuiteClient.phaseTracker().onLocation(
                new LocationState(server, "SKYBLOCK", "", "kuudra", "Kuudra")));
        context.waitTicks(3);
    }

    private static String newestRun(final ClientGameTestContext context) {
        return context.computeOnClient(client -> {
            final var run = KuudraSuiteClient.runs().all().getFirst();
            return run.won() + " " + new TreeSet<>(run.times().keySet());
        });
    }

    private static long logSize(final ClientGameTestContext context) {
        return context.computeOnClient(client -> {
            try {
                return Files.size(FabricLoader.getInstance().getConfigDir().resolve("kuudrasuite/debug.log"));
            } catch (final IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    private static int rockets(final ClientGameTestContext context) {
        return context.computeOnClient(client -> KuudraSuiteClient.runReporter().celebration().launched());
    }

    private static void replies(final ClientGameTestContext context, final TestSingleplayerContext world) {
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(2);
        PARTY.clear();
        PARTY.add("(so that nothing is refused)");
        say(world, "Party > [MVP+] Ann: gg");
        context.waitTicks(30);
        check("no answer while switched off", PARTY.size() == 1);
        open(context, "/3dlat");
        clickAt(context, 90, TAB_TOP + TAB_STEP * 3);
        clickAt(context, 788, 235);
        context.takeScreenshot("auto reply");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(2);
        say(world, "Party > [MVP+] Ann: brb");
        context.waitTicks(30);
        say(world, "Party > [MVP+] Ann: brb");
        context.waitTicks(30);
        check("one answer to brb: " + PARTY, PARTY.size() == 2 && PARTY.get(1).equals("tyt"));
        context.runOnClient(client -> client.getConnection().sendCommand("3dlat reply"));
        context.waitTicks(3);
        context.takeScreenshot("replies");
    }

    /** Three runs from Equals, and one from nowhere near a spot. */
    private static void pres(final ClientGameTestContext context, final TestSingleplayerContext world) {
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(2);
        pre(context, world, "-68 78 -90", "16.50");
        check("time at Equals: " + equals(context), equals(context).equals("[16.5]"));
        pre(context, world, "-68 78 -90", "18.00");
        pre(context, world, "-68 78 -90", "14.35");
        context.takeScreenshot("pre best");
        pre(context, world, "-100 78 -105", "9.00");
        check("only the first supply, and only from a spot: " + equals(context),
                equals(context).equals("[16.5, 18.0, 14.35]"));
        open(context, "/3dlat");
        clickAt(context, 90, TAB_TOP + TAB_STEP * 6);
        context.takeScreenshot("pre times");
    }

    private static void pre(final ClientGameTestContext context, final TestSingleplayerContext world,
                            final String position, final String seconds) {
        elle(world, START);
        world.getServer().runCommand("tp @p " + position);
        context.waitTicks(5);
        elle(world, "Head over to the main platform, I will join you when I get a bite!");
        final String me = context.computeOnClient(client -> client.player.getScoreboardName());
        say(world, "[IQ] Ann recovered a supply in 13.00s (1/6)");
        say(world, "[IQ] " + me + " recovered a supply in " + seconds + "s (2/6)");
        say(world, "[IQ] " + me + " recovered a supply in 25.00s (3/6)");
        elle(world, SUPPLIED);
        context.waitTicks(10);
    }

    private static String equals(final ClientGameTestContext context) {
        return context.computeOnClient(client -> KuudraSuiteClient.pres().all(PreSpot.EQUALS).toString());
    }

    private static void run(final ClientGameTestContext context, final TestSingleplayerContext world,
                            final int supplyTicks, final int finalTicks) {
        elle(world, START);
        context.waitTicks(supplyTicks);
        say(world, "[IQ] Ann recovered a supply in 14.93s (1/6)");
        say(world, "[IQ] Bob recovered a supply in 38.50s (2/6)");
        elle(world, SUPPLIED);
        context.waitTicks(4);
        elle(world, BALLISTA);
        context.waitTicks(4);
        elle(world, FINAL);
        context.waitTicks(finalTicks);
        say(world, "KUUDRA DOWN!");
        say(world, "[IQ] Ann pulled for 74.56M damage at 1.77s.");
        say(world, "[IQ] Bob, Cat, Dan, Eve, Fay, Gus, Hal, Ida, Jon, Kim, Leo, Max and Ned pulled for 400.00M damage"
                + " at 2.00s.");
        say(world, "[IQ] Oz pulled for 44.05M damage at 2.53s.");
        context.waitTicks(55);
    }

    /** Counts pulls in the mod's own log file, which is where they can be checked after a real run. */
    private static int pulls(final ClientGameTestContext context) {
        return context.computeOnClient(client -> {
            try {
                return (int) Files.readAllLines(FabricLoader.getInstance().getConfigDir()
                        .resolve("kuudrasuite/debug.log")).stream()
                        .filter(line -> line.contains("[rend] pull")).count();
            } catch (final IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    private static void missing(final ClientGameTestContext context, final TestSingleplayerContext world,
                                final String when) {
        final int before = alerts(context);
        elle(world, START);
        context.waitTicks(5);
        elle(world, SUPPLIED);
        context.waitTicks(70);
        check("alert when nobody shot, " + when, alerts(context) == before + 1);
        context.waitTicks(50);
        say(world, "KUUDRA DOWN!");
        context.waitTicks(5);
    }

    private static void addMate(final ClientGameTestContext context, final String name) {
        context.runOnClient(client -> {
            final RemotePlayer mate = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), name));
            mate.setId(MATE_ID);
            mate.setPos(client.player.getX() + 8, client.player.getY(), client.player.getZ());
            final ItemStack bow = new ItemStack(Items.BOW);
            bow.set(DataComponents.CUSTOM_NAME, Component.literal("Last Breath"));
            mate.setItemInHand(InteractionHand.MAIN_HAND, bow);
            client.level.addEntity(mate);
        });
    }

    private static void removeMate(final ClientGameTestContext context) {
        context.runOnClient(client -> client.level.removeEntity(MATE_ID, Entity.RemovalReason.DISCARDED));
    }

    private static void hold(final TestSingleplayerContext world, final String item) {
        world.getServer().runCommand("item replace entity @a weapon.mainhand with " + item);
    }

    private static void say(final TestSingleplayerContext world, final String line) {
        world.getServer().runCommand("tellraw @a \"" + line + "\"");
    }

    private static void elle(final TestSingleplayerContext world, final String line) {
        say(world, "[NPC] Elle: " + line);
    }

    private static void open(final ClientGameTestContext context, final String command) {
        context.getInput().pressKey(options -> options.keyChat);
        context.waitTicks(2);
        context.getInput().typeChars(command);
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(10);
        check(command + " opens the menu", context.computeOnClient(client ->
                client.gui.screen() instanceof SettingsScreen));
    }

    private static void clickAt(final ClientGameTestContext context, final int x, final int y) {
        context.getInput().setCursorPos(x, y);
        context.waitTick();
        context.getInput().pressMouse(0);
        context.waitTicks(8);
    }

    private static void shoot(final ClientGameTestContext context) {
        context.getInput().holdKeyFor(options -> options.keyUse, 25);
        context.waitTicks(10);
    }

    private static int alerts(final ClientGameTestContext context) {
        return context.computeOnClient(client -> KuudraSuiteClient.lastBreath().alerts());
    }

    private static Map<String, Integer> shots(final ClientGameTestContext context) {
        return context.computeOnClient(client -> KuudraSuiteClient.lastBreath().shots());
    }

    private static void check(final String what, final boolean ok) {
        System.out.println("3DLAT-CHECK " + (ok ? "PASS " : "FAIL ") + what);
        if (!ok) {
            throw new AssertionError(what);
        }
    }
}

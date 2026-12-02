package fr.takuma.backrooms.client;

import fr.takuma.backrooms.TakumaBackrooms;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.server.integrated.IntegratedServer;

import java.io.File;

/**
 * Outil de tournage pour la vidéo du menu, actif seulement avec -Dtakuma.film=&lt;dossier&gt; (jamais chez les joueurs).
 * En solo : va au Level 0, passe spectateur, cache l'interface, puis avance en ligne droite en enregistrant
 * une image par tick. Avec -Dtakuma.film.mode=probe, il prend juste quatre vues (N, E, S, O) pour choisir l'axe.
 */
public final class FilmDirector {
    private static final String DIR = System.getProperty("takuma.film");
    private static final String MODE = System.getProperty("takuma.film.mode", "film");
    private static final float YAW = Float.parseFloat(System.getProperty("takuma.film.yaw", "0"));
    private static final int FRAMES = Integer.getInteger("takuma.film.frames", 260);
    private static final double SPEED = Double.parseDouble(System.getProperty("takuma.film.speed", "0.09"));
    private static final double OFFSET_X = Double.parseDouble(System.getProperty("takuma.film.dx", "0"));
    private static final double OFFSET_Z = Double.parseDouble(System.getProperty("takuma.film.dz", "0"));

    private static int tick = -1;
    private static int shot = 0;
    private static double sx, sy, sz;

    private FilmDirector() {}

    public static void init() {
        if (DIR == null) return;
        new File(DIR).mkdirs();
        ClientTickEvents.END_CLIENT_TICK.register(FilmDirector::onTick);
        TakumaBackrooms.LOGGER.info("FILM : tournage vers {}", DIR);
    }

    private static void command(MinecraftClient client, String cmd) {
        IntegratedServer server = client.getServer();
        if (server == null || client.player == null) return;
        String name = client.player.getGameProfile().getName();
        server.execute(() -> server.getCommandManager().executeWithPrefix(server.getCommandSource(), cmd.replace("@me", name)));
    }

    private static void save(MinecraftClient client, String name) {
        NativeImage image = ScreenshotRecorder.takeScreenshot(client.getFramebuffer());
        try (image) {
            image.writeTo(new File(DIR, name));
        } catch (Exception e) {
            TakumaBackrooms.LOGGER.error("FILM : image ratée", e);
        }
    }

    /**
     * Test de bout en bout avec un vrai joueur : /bk start (chute comprise), puis un Skinwalker lancé sur nous.
     * On reste immobile, on journalise sa distance et on prend des images jusqu'à la capture.
     */
    private static int caughtAt = -1;

    private static void hunt(MinecraftClient client) {
        if (tick == 30) command(client, "bk fin");
        if (tick == 40) command(client, "bk start 30");
        if (tick == 40 + 120 + 240 + 80) {
            command(client, "time set 6000");
            command(client, "bk skinwalker @me");
            TakumaBackrooms.LOGGER.info("FILM : atterri dans {} en {}", client.world.getRegistryKey().getValue(), client.player.getBlockPos());
        }
        int t = tick - (40 + 120 + 240 + 80);
        if (t == 2) client.options.hudHidden = true;
        if (t > 0 && t % 20 == 0) {
            double best = -1;
            for (var e : client.world.getEntities()) {
                if (net.minecraft.registry.Registries.ENTITY_TYPE.getId(e.getType()).getPath().equals("skin_walker")) {
                    double dd = e.distanceTo(client.player);
                    if (best < 0 || dd < best) best = dd;
                }
            }
            var server = client.getServer();
            var rec = fr.takuma.backrooms.game.GameState.get(server).players.get(client.player.getUuid());
            boolean caged = rec != null && rec.caged;
            TakumaBackrooms.LOGGER.info("FILM : t={}s skinwalker à {} blocs, en cage={}, monde={}", t / 20, best < 0 ? "aucun" : String.format("%.1f", best), caged, client.world.getRegistryKey().getValue());
            if (caged && caughtAt < 0) caughtAt = t;
        }
        if (t > 0 && t % 40 == 0) save(client, String.format("hunt_%03d.png", t / 20));
        if ((caughtAt > 0 && t > caughtAt + 100) || t > 20 * 75) client.scheduleStop();
    }

    private static int findGun(MinecraftClient client) {
        for (int i = 0; i < 9; i++) {
            var id = net.minecraft.registry.Registries.ITEM.getId(client.player.getInventory().getStack(i).getItem());
            if (id.getNamespace().equals("tacz") && id.getPath().contains("gun")) return i;
        }
        return 0;
    }

    private static long countSkinwalkers(MinecraftClient client) {
        long n = 0;
        for (var e : client.world.getEntities()) {
            if (net.minecraft.registry.Registries.ENTITY_TYPE.getId(e.getType()).getPath().equals("skin_walker")) n++;
        }
        return n;
    }

    /** Rallume les néons du Level 0 (le mod peut laisser le niveau en coupure de courant). */
    private static void lightsOn(MinecraftClient client) {
        var server = client.getServer();
        if (server == null) return;
        server.execute(() -> {
            if (com.sp.init.BackroomsLevels.LEVEL0_BACKROOMS_LEVEL instanceof com.sp.world.levels.BackroomsLevelWithLights lights) {
                lights.setLightState(com.sp.world.levels.BackroomsLevelWithLights.LightState.ON);
                TakumaBackrooms.LOGGER.info("FILM : néons rallumés");
            }
        });
    }

    private static void onTick(MinecraftClient client) {
        if (client.player == null || client.world == null || client.getServer() == null) return;
        tick++;
        if (MODE.equals("hunt")) { hunt(client); return; }
        if (MODE.equals("skin")) {
            int land = 40 + 120 + 240 + 140;
            var server = client.getServer();
            var uuid = client.player.getUuid();
            if (tick == 30) command(client, "bk fin");
            if (tick == 40) command(client, "bk start 30");
            if (tick == land) {
                command(client, "time set 6000");
                TakumaBackrooms.LOGGER.info("FILM : avant capture, monde={} pos={}", client.world.getRegistryKey().getValue(), client.player.getBlockPos());
                command(client, "bk skinwalker @me");
            }
            if (tick == land + 60) {
                TakumaBackrooms.LOGGER.info("FILM : après capture, monde={} pos={} mode={} yeux={}", client.world.getRegistryKey().getValue(), client.player.getBlockPos(),
                        client.interactionManager.getCurrentGameMode(), client.player.getInventory().containsAny(s -> net.minecraft.registry.Registries.ITEM.getId(s.getItem()).getPath().equals("ses_yeux")));
                save(client, "prison.png");
                server.execute(() -> { var sp = server.getPlayerManager().getPlayer(uuid); if (sp != null) fr.takuma.backrooms.game.SkinwalkerDirector.watch(sp); });
            }
            if (tick == land + 140) {
                var cam = client.getCameraEntity();
                TakumaBackrooms.LOGGER.info("FILM : POV, caméra={} mode={} monde={}", cam == null ? "?" : net.minecraft.registry.Registries.ENTITY_TYPE.getId(cam.getType()),
                        client.interactionManager.getCurrentGameMode(), client.world.getRegistryKey().getValue());
                client.options.hudHidden = true;
                save(client, "pov.png");
            }
            if (tick > land + 140 && (tick - land) % 100 == 0) {
                var cam = client.getCameraEntity();
                long walkers = 0;
                for (var en : client.getServer().getWorld(client.world.getRegistryKey()).iterateEntities()) {
                    if (net.minecraft.registry.Registries.ENTITY_TYPE.getId(en.getType()).getPath().equals("skin_walker")) walkers++;
                }
                TakumaBackrooms.LOGGER.info("FILM : t={}s caméra={} mode={} monde={} pos={} skinwalkers={}", (tick - land) / 20, cam == null ? "?" : net.minecraft.registry.Registries.ENTITY_TYPE.getId(cam.getType()),
                        client.interactionManager.getCurrentGameMode(), client.world.getRegistryKey().getValue(), client.player.getBlockPos(), walkers);
            }
            if (tick == land + 760) save(client, "retour.png");
            if (tick > land + 780) client.scheduleStop();
            return;
        }
        if (MODE.equals("puzzle")) {
            int land = 40 + 120 + 240 + 140;
            var server = client.getServer();
            if (tick == 30) command(client, "bk fin");
            if (tick == 40) command(client, "bk start 30");
            if (tick == land) {
                command(client, "execute as @me at @s run fill ~ 6 ~ ~ 6 ~ minecraft:stone");
                command(client, "execute as @me at @s run fill ~ 7 ~ ~ 20 ~ minecraft:air");
                TakumaBackrooms.LOGGER.info("FILM : trou creusé sans le code, dans {}", client.world.getRegistryKey().getValue());
            }
            if (tick == land + 100) {
                TakumaBackrooms.LOGGER.info("FILM : sans le code -> monde={} y={}", client.world.getRegistryKey().getValue(), String.format("%.1f", client.player.getY()));
                var uuid = client.player.getUuid();
                server.execute(() -> {
                    var st = fr.takuma.backrooms.game.GameState.get(server);
                    var sp = server.getPlayerManager().getPlayer(uuid);
                    var pz = st.puzzleOf(uuid);
                    if (pz == null || sp == null) { TakumaBackrooms.LOGGER.info("FILM : pas d'énigme"); return; }
                    for (int s : pz.code()) fr.takuma.backrooms.game.Puzzles.enter(sp, s);
                    TakumaBackrooms.LOGGER.info("FILM : code entré, résolu={}, panneaux={}, tableaux={}, caisses0={}", pz.solved0,
                            st.doors.getOrDefault("panneaux", java.util.List.of()).size(), st.doors.getOrDefault("tableaux", java.util.List.of()).size(),
                            st.doors.getOrDefault("caisses|spb-revamped:level0", java.util.List.of()).size());
                });
            }
            if (tick == land + 140) {
                command(client, "execute as @me at @s run fill ~ 6 ~ ~ 6 ~ minecraft:stone");
                command(client, "execute as @me at @s run fill ~ 7 ~ ~ 20 ~ minecraft:air");
            }
            if (tick == land + 260) {
                TakumaBackrooms.LOGGER.info("FILM : avec le code -> monde={}", client.world.getRegistryKey().getValue());
                // Photo d'un panneau et d'un tableau : on se met devant.
                var st = fr.takuma.backrooms.game.GameState.get(server);
                var tab = st.doors.getOrDefault("tableaux", java.util.List.of());
                if (!tab.isEmpty()) {
                    var t = tab.get(0);
                    command(client, "effect give @me minecraft:night_vision 60 0 true");
                    command(client, "execute in spb-revamped:level1 run tp @me " + (t.getX() + 1.5) + " " + (t.getY() - 1) + " " + (t.getZ() + 3.5) + " 160 10");
                }
            }
            if (tick == land + 300) { client.options.hudHidden = true; save(client, "tableau.png"); }
            if (tick == land + 310) {
                var st = fr.takuma.backrooms.game.GameState.get(server);
                var pan = st.doors.getOrDefault("panneaux", java.util.List.of());
                if (!pan.isEmpty()) {
                    var p = pan.get(0);
                    var face = client.getServer().getWorld(net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.WORLD, new net.minecraft.util.Identifier("spb-revamped", "level0")))
                            .getBlockState(p).get(fr.takuma.backrooms.block.SymbolPanelBlock.FACING);
                    var front = p.offset(face, 2);
                    float yaw = face.getOpposite().asRotation();
                    command(client, "execute in spb-revamped:level0 run tp @me " + (front.getX() + 0.5) + " " + (front.getY() - 1) + " " + (front.getZ() + 0.5) + " " + yaw + " 10");
                }
            }
            if (tick == land + 400) save(client, "panneau.png");
            if (tick > land + 420) client.scheduleStop();
            return;
        }
        if (MODE.equals("gun")) {
            int land = 40 + 120 + 240 + 80;
            if (tick == 30) command(client, "bk fin");
            if (tick == 40) command(client, "bk start 30");
            if (tick == land) {
                command(client, "give @me tacz:modern_kinetic_gun{GunId:\"tacz:ak47\",GunCurrentAmmoCount:30,HasBulletInBarrel:1b}");
                command(client, "give @me tacz:ammo{AmmoId:\"tacz:762x39\"} 90");
                command(client, "time set 6000");
            }
            if (tick == land + 20) client.player.getInventory().selectedSlot = findGun(client);
            if (tick == land + 60) save(client, "gun_main.png");
            if (tick == land + 80) command(client, "bk skinwalker @me");
            if (tick == land + 140) {
                long before = countSkinwalkers(client);
                command(client, "damage @e[type=spb-revamped:skin_walker,limit=1,sort=nearest] 200 minecraft:player_attack by @me");
                TakumaBackrooms.LOGGER.info("FILM : Skinwalkers avant les dégâts : {}", before);
            }
            if (tick == land + 200) {
                TakumaBackrooms.LOGGER.info("FILM : Skinwalkers après 200 de dégâts : {}", countSkinwalkers(client));
                save(client, "gun_after.png");
            }
            if (tick > land + 220) client.scheduleStop();
            return;
        }
        if (MODE.equals("pit")) {
            int land = 40 + 120 + 240 + 80;
            if (tick == 30) command(client, "bk fin");
            if (tick == 40) command(client, "bk start 30");
            if (tick == land) {
                command(client, "execute as @me at @s run fill ~ 6 ~ ~ 6 ~ minecraft:stone");
                command(client, "execute as @me at @s run fill ~ 7 ~ ~ 20 ~ minecraft:air");
                TakumaBackrooms.LOGGER.info("FILM : puits creusé sous {} dans {}", client.player.getBlockPos(), client.world.getRegistryKey().getValue());
            }
            if (tick > land && (tick - land) % 20 == 0) {
                TakumaBackrooms.LOGGER.info("FILM : t={}s monde={} y={}", (tick - land) / 20, client.world.getRegistryKey().getValue(), String.format("%.1f", client.player.getY()));
            }
            if (tick > land + 20 * 25) client.scheduleStop();
            return;
        }
        if (MODE.equals("lobby")) {
            if (tick == 40) command(client, "bk lobby tous");
            if (tick == 60) { command(client, "gamemode spectator @me"); client.options.hudHidden = true; }
            int[][] views = {{0, 2, 180, 5}, {0, 2, 90, 5}, {-2, 2, 0, 8}, {6, 2, 135, 10}, {0, 2, 0, -20}};
            int v = (tick - 100) / 40;
            if (tick >= 100 && v < views.length) {
                int[] w = views[v];
                var spawn = fr.takuma.backrooms.game.LobbyBuilder.ORIGIN;
                client.player.refreshPositionAndAngles(spawn.getX() + w[0] + 0.5, spawn.getY() + 0.2, spawn.getZ() + w[1] + 0.5 + (v == 4 ? 14 : 0), w[2], w[3]);
                if ((tick - 100) % 40 == 39) save(client, "lobby_" + v + ".png");
            }
            if (tick >= 100 + views.length * 40) client.scheduleStop();
            return;
        }
        if (tick == 20) {
            command(client, "gamemode spectator @me");
            command(client, "execute as @me run level level0");
            command(client, "execute as @me run level LEVEL0");
            command(client, "time set 6000");
        }
        if (tick == 40) command(client, "gamerule doDaylightCycle false");
        if (tick == 60 || tick == 190) lightsOn(client);
        if (tick < 200) return; // le niveau se charge et les shaders s'installent
        if (tick == 200) {
            client.options.hudHidden = true;
            sx = client.player.getX() + OFFSET_X;
            sy = client.player.getY();
            sz = client.player.getZ() + OFFSET_Z;
            TakumaBackrooms.LOGGER.info("FILM : départ en {} {} {} dans {}", sx, sy, sz, client.world.getRegistryKey().getValue());
        }
        if (MODE.equals("probe")) {
            int view = (tick - 200) / 30;
            if (view >= 4) { client.scheduleStop(); return; }
            client.player.refreshPositionAndAngles(sx, sy, sz, view * 90f, 0f);
            if ((tick - 200) % 30 == 29) save(client, "probe_" + (view * 90) + ".png");
            return;
        }
        if (MODE.equals("pan")) {
            // Plan en boucle parfaite : balayage lent gauche-droite et petit travelling avant-arrière.
            int j = tick - 200;
            int warm = 40;
            if (j >= FRAMES + warm) { client.scheduleStop(); return; }
            double ph = 2 * Math.PI * Math.max(0, j - warm) / FRAMES;
            double rad = Math.toRadians(YAW);
            double dolly = SPEED * (1 - Math.cos(ph)) / 2;
            float yaw = YAW + (float) (Math.sin(ph) * 15);
            float pitch = (float) (2 + Math.sin(ph * 2) * 1.5);
            double bob = Math.sin(ph * 6) * 0.03;
            client.player.refreshPositionAndAngles(sx - Math.sin(rad) * dolly, sy + bob, sz + Math.cos(rad) * dolly, yaw, pitch);
            client.player.setVelocity(0, 0, 0);
            if (j > warm) save(client, String.format("f%04d.png", j - warm - 1));
            return;
        }
        int i = tick - 200;
        if (i >= FRAMES) { client.scheduleStop(); return; }
        // Marche lente : on avance tout droit, la tête balance un peu, comme une caméra portée.
        double rad = Math.toRadians(YAW);
        double dist = i * SPEED;
        double bob = Math.sin(i * 0.32) * 0.035;
        float yaw = YAW + (float) (Math.sin(i * 0.045) * 2.5);
        float pitch = (float) (Math.sin(i * 0.07) * 1.2);
        client.player.refreshPositionAndAngles(sx - Math.sin(rad) * dist, sy + bob, sz + Math.cos(rad) * dist, yaw, pitch);
        client.player.setVelocity(0, 0, 0);
        if (i > 0) save(client, String.format("f%04d.png", i - 1));
    }
}

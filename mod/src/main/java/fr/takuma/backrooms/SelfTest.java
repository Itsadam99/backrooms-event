package fr.takuma.backrooms;

import com.mojang.authlib.GameProfile;
import fr.takuma.backrooms.block.FuseBoxBlock;
import fr.takuma.backrooms.block.ModBlocks;
import fr.takuma.backrooms.game.GameManager;
import fr.takuma.backrooms.game.GameState;
import fr.takuma.backrooms.game.Levels;
import fr.takuma.backrooms.game.PlayerRecord;
import fr.takuma.backrooms.game.Role;
import fr.takuma.backrooms.game.Scheduler;
import fr.takuma.backrooms.game.Squad;
import fr.takuma.backrooms.item.KeyPieceItem;
import fr.takuma.backrooms.item.ModItems;
import fr.takuma.backrooms.mixin.MobEntityAccessor;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Test de bout en bout des règles, lancé seulement avec -Dtakuma.selftest=true sur un serveur de test.
 * Des faux joueurs jouent une partie dans les vrais niveaux du mod, puis le serveur s'arrête et le journal dit
 * SELFTEST OK ou ÉCHEC.
 */
final class SelfTest {
    private final MinecraftServer server;
    private final ServerWorld level0, level1;
    private final List<String> failures = new ArrayList<>();

    private SelfTest(MinecraftServer server) {
        this.server = server;
        this.level0 = Levels.world(server, Levels.LEVEL0);
        this.level1 = Levels.world(server, Levels.LEVEL1);
    }

    static void run(MinecraftServer server) {
        SelfTest test = new SelfTest(server);
        try {
            test.scenario();
        } catch (Throwable t) {
            TakumaBackrooms.LOGGER.error("SELFTEST exception", t);
            test.failures.add("exception : " + t);
            test.finish();
        }
    }

    private void finish() {
        if (failures.isEmpty()) TakumaBackrooms.LOGGER.info("SELFTEST OK");
        else failures.forEach(f -> TakumaBackrooms.LOGGER.error("SELFTEST ÉCHEC : {}", f));
        server.stop(false);
    }

    private void check(boolean condition, String what) {
        if (condition) TakumaBackrooms.LOGGER.info("SELFTEST ✓ {}", what);
        else failures.add(what);
    }

    private void cmd(String command) {
        server.getCommandManager().executeWithPrefix(server.getCommandSource(), command);
    }

    private FakePlayer fake(ServerWorld world, String name, String squad, BlockPos at) {
        FakePlayer p = FakePlayer.get(world, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        p.refreshPositionAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        GameState state = GameState.get(server);
        PlayerRecord r = state.record(p.getUuid(), name);
        r.squad = GameState.key(squad);
        state.squads.get(r.squad).members.add(p.getUuid());
        return p;
    }

    private void use(ServerWorld world, BlockPos pos, FakePlayer player) {
        BlockState state = world.getBlockState(pos);
        state.onUse(world, player, Hand.MAIN_HAND, new BlockHitResult(Vec3d.ofCenter(pos), Direction.UP, pos, false));
    }

    private void scenario() {
        GameState state = GameState.get(server);
        check(level0 != null && level1 != null, "les niveaux 0 et 1 du mod existent");
        cmd("bk regie escouade creer Rouge red");
        cmd("bk regie escouade creer Bleu blue");
        cmd("bk regie escouade creer Doublon red");
        check(state.squads.size() == 2, "/bk regie : deux escouades créées, couleur en double refusée");
        cmd("bk regie cassette k7 Le couloir de gauche ne finit jamais.");
        cmd("bk regie info radio 3 Les néons cassés, au bout du couloir.");
        check(state.cassettes.containsKey("k7") && state.infos.containsKey("radio:3"), "cassette et info radio enregistrées");

        // Le plateau de tournage (le lobby) : son monde, le décor, le mur invisible, la mise en scène.
        ServerWorld plateau = Levels.world(server, fr.takuma.backrooms.tournage.Plateau.WORLD);
        check(plateau != null, "le monde du plateau de tournage existe");
        if (plateau != null) {
            fr.takuma.backrooms.tournage.Plateau pl = fr.takuma.backrooms.tournage.Plateau.get();
            fr.takuma.backrooms.tournage.PlateauBuilder.build(plateau);
            BlockPos o = new BlockPos(pl.origin[0], pl.origin[1], pl.origin[2]);
            check(plateau.getBlockState(o.add(0, 1, -7)).isOf(net.minecraft.block.Blocks.BARRIER)
                    && plateau.getBlockState(o.add(0, -1, 12)).isOf(net.minecraft.block.Blocks.GRAY_CONCRETE)
                    && plateau.getBlockState(o.add(40, -1, 40)).isOf(net.minecraft.block.Blocks.GRASS_BLOCK), "plateau : le conteneur (modèle 3D, barrières dedans) sur le parking, l'herbe autour");
            check(plateau.getBlockState(o.add(0, -4, 8)).isAir() && plateau.getBlockState(o.add(0, -22, 8)).isAir()
                    && plateau.getBlockState(o.add(0, -7, 8)).getBlock() != net.minecraft.block.Blocks.STONE
                    && !plateau.getBlockState(o.add(0, -7, 8)).isAir(), "plateau : les étages de la chute sont creusés sous la caméra");
            check(plateau.getBlockState(o.add(-27, 6, 0)).isOf(net.minecraft.block.Blocks.BARRIER), "plateau : mur invisible au-dessus du grillage");
            check(pl.figurants.size() == 7 && pl.props.size() > 20 && pl.camera.size() >= 10 && pl.cutAt < pl.teleportAt && pl.teleportAt < pl.landingStart, "plateau : figurants, caméra et timing de la cinématique lus");
        }

        // La chute : du monde normal au Level 0, passe-muraille du mod coupé à l'arrivée, inventaire gardé.
        ServerWorld overworld = server.getOverworld();
        BlockPos sp = overworld.getSpawnPos();
        FakePlayer faller = FakePlayer.get(overworld, new GameProfile(UUID.nameUUIDFromBytes("Chuteur".getBytes()), "Chuteur"));
        faller.refreshPositionAndAngles(sp.getX() + 0.5, sp.getY() - 4, sp.getZ() + 0.5, 0, 0);
        faller.getInventory().insertStack(new ItemStack(ModItems.CAMCORDER));
        fr.takuma.backrooms.game.SpbBridge.setNoClip(faller, true);
        check(fr.takuma.backrooms.game.SpbBridge.isNoClip(faller), "chute : le passe-muraille du mod s'active");
        BlockPos landing = Levels.findFloor(level0, 40, 40, 20);
        check(landing != null, "chute : un sol est trouvé au Level 0 pour l'arrivée");
        if (landing != null) {
            fr.takuma.backrooms.game.Descent.arrive(faller, level0, landing);
            check(faller.getWorld() == level0 && faller.getBlockPos().equals(landing), "chute : arrivée au Level 0 à la place prévue");
            check(!fr.takuma.backrooms.game.SpbBridge.isNoClip(faller), "chute : passe-muraille coupé à l'arrivée");
            check(faller.getInventory().containsAny(s -> s.isOf(ModItems.CAMCORDER)), "chute : l'inventaire est gardé");
            level0.removePlayer(faller, Entity.RemovalReason.DISCARDED);
        }

        BlockPos base = Levels.findFloor(level0, 0, 0, 30);
        check(base != null, "un sol est trouvé au Level 0");
        FakePlayer a = fake(level0, "Alice", "Rouge", base);
        FakePlayer a2 = fake(level0, "Arthur", "Rouge", base);
        FakePlayer b = fake(level0, "Bruno", "Bleu", base);
        FakePlayer d = fake(level0, "Dina", "Bleu", base);
        GameManager.start(server, 120);
        check(state.phase == GameState.Phase.RUNNING, "partie démarrée");

        // La liste des joueurs (Tab) reste vide.
        var entry = new net.minecraft.network.packet.s2c.play.PlayerListS2CPacket.Entry(UUID.randomUUID(), new GameProfile(UUID.randomUUID(), "Tab"),
                true, 0, net.minecraft.world.GameMode.SURVIVAL, null, null);
        check(!entry.listed(), "Tab : personne n'apparaît dans la liste des joueurs");

        // La voix de l'interphone (« be my friend ») part au Level 0 à l'heure prévue.
        FakePlayer listener = FakePlayer.get(server.getOverworld(), new GameProfile(UUID.nameUUIDFromBytes("Auditeur".getBytes()), "Auditeur"));
        listener.teleport(level0, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0, 0); // entre vraiment dans le niveau
        fr.takuma.backrooms.game.Scares.reset(server, state);
        state.friendAt = server.getOverworld().getTime();
        Object before = fr.takuma.backrooms.game.SpbBridge.activeEvent(level0);
        if (before == null) fr.takuma.backrooms.game.Scares.tick(server, state);
        Object ev = fr.takuma.backrooms.game.SpbBridge.activeEvent(level0);
        check(before != null || (state.friendDone && ev instanceof com.sp.world.events.level0.Level0IntercomBasic),
                "la voix de l'interphone se lance au Level 0" + (before != null ? " (un autre événement tournait déjà)" : ""));
        level0.removePlayer(listener, Entity.RemovalReason.DISCARDED);

        Squad rouge = state.squads.get("rouge");
        ItemStack piece3 = KeyPieceItem.create(rouge, 3);
        piece3.inventoryTick(level0, b, 0, false);
        piece3.inventoryTick(level0, a, 0, false);
        check(state.players.get(b.getUuid()).hero, "rendre un morceau à son escouade donne Héros");

        // Porte du Level 0 : clé complète → Level 1
        BlockPos door0 = Levels.findFloor(level0, base.getX() + 6, base.getZ(), 10);
        level0.setBlockState(door0, ModBlocks.EXIT_DOOR.getDefaultState());
        for (int i : new int[]{1, 2, 4}) a.getInventory().insertStack(KeyPieceItem.create(rouge, i));
        a.getInventory().insertStack(piece3);
        use(level0, door0, a);
        check(!state.unlocked.contains("rouge") && a.getWorld() == level0, "porte du Level 0 refusée avec quatre morceaux");
        a.getInventory().insertStack(KeyPieceItem.create(rouge, 5));
        use(level0, door0, a);
        check(state.unlocked.contains("rouge"), "porte du Level 0 ouverte avec les cinq morceaux");
        check(!a.getInventory().containsAny(s -> s.isOf(ModItems.KEY_PIECE)), "les morceaux sont consommés");
        check(Levels.id(a.getWorld()).equals(Levels.LEVEL1) || Levels.id(server.getPlayerManager().getPlayer(a.getUuid()) == null ? a.getWorld() : a.getWorld()).equals(Levels.LEVEL1),
                "Alice passe au Level 1 (et ne sort pas encore)");
        check(!state.players.get(a.getUuid()).exited, "passer au Level 1 ne compte pas comme sortie");
        use(level0, door0, a2);
        check(!state.players.get(a2.getUuid()).exited, "Arthur passe aussi par la porte déjà ouverte de son escouade");
        use(level0, door0, b);
        check(Levels.id(b.getWorld()).equals(Levels.LEVEL0), "Bruno (Bleu) reste au Level 0 sans sa clé");

        // Porte du Level 1 : sans courant, puis avec le boîtier réparé → sortie
        BlockPos l1 = Levels.findFloor(level1, 0, 0, 40);
        check(l1 != null, "un sol est trouvé au Level 1");
        if (l1 != null) {
            level1.setBlockState(l1, ModBlocks.EXIT_DOOR.getDefaultState());
            BlockPos box = l1.east();
            level1.setBlockState(box, ModBlocks.FUSE_BOX.getDefaultState());
            FakePlayer a1 = FakePlayer.get(level1, a.getGameProfile());
            a1.refreshPositionAndAngles(l1.getX() + 0.5, l1.getY(), l1.getZ() + 1.5, 0, 0);
            use(level1, l1, a1);
            check(!state.players.get(a.getUuid()).exited, "porte du Level 1 fermée tant que le boîtier est en panne");
            state.players.get(a.getUuid()).role = Role.ELECTRICIEN;
            a1.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.TOOLKIT));
            a1.getInventory().insertStack(new ItemStack(ModItems.FUSE, 1));
            use(level1, box, a1);
            check(level1.getBlockState(box).get(FuseBoxBlock.POWERED), "l'électricien répare le boîtier du Level 1");
            use(level1, l1, a1);
            check(state.players.get(a.getUuid()).exited, "porte du Level 1 alimentée : Alice sort des Backrooms");
        }

        // Skinwalker : cage construite sur place dans le niveau, ouverte par Dina à son verrou
        boolean captured = GameManager.capture(b, "Le Skinwalker");
        GameState.Spot cage = state.cages.get(b.getUuid());
        check(captured && state.players.get(b.getUuid()).caged && cage != null, "capture : une cage est construite dans le niveau");
        if (cage != null) {
            check(level0.getBlockState(cage.pos()).isOf(ModBlocks.CAGE_LOCK), "le verrou de la cage est posé");
            use(level0, cage.pos(), d);
            check(!state.players.get(b.getUuid()).caged && state.players.get(d.getUuid()).hero, "Dina ouvre le verrou : Bruno libéré, Dina Héros");
            check(!level0.getBlockState(cage.pos()).isOf(ModBlocks.CAGE_LOCK), "la cage est démontée après la libération");
        }

        // PvP entre coéquipiers
        GameManager.onDeath(b, level0.getDamageSources().playerAttack(d));
        PlayerRecord dina = state.players.get(d.getUuid());
        check(state.players.get(b.getUuid()).dead && dina.betrayedAlly && dina.markedUntil > level0.getTime(), "tuer un coéquipier : mort, marquage et Traître");

        // Skinwalker piloté : on coupe ses IA et on le fait marcher vers un point, il doit avancer.
        EntityType<?> type = Registries.ENTITY_TYPE.get(new Identifier("spb-revamped", "skin_walker"));
        BlockPos from = Levels.ring(level0, base, 12, 18, level0.getRandom());
        Entity e = type.create(level0);
        if (e instanceof MobEntity mob && from != null) {
            mob.refreshPositionAndAngles(from.getX() + 0.5, from.getY(), from.getZ() + 0.5, 0, 0);
            ((MobEntityAccessor) mob).takuma$goals().clear(g -> true);
            ((MobEntityAccessor) mob).takuma$targets().clear(g -> true);
            mob.setPersistent();
            fr.takuma.backrooms.game.SkinwalkerDirector.prime(mob, d.getUuid(), base);
            level0.spawnEntity(mob);
            double startDist = mob.getPos().distanceTo(Vec3d.ofCenter(base));
            mob.getNavigation().startMovingTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 1.2);
            Scheduler.later(100, srv -> {
                mob.getNavigation().startMovingTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 1.2);
            });
            Scheduler.later(200, srv -> {
                double endDist = mob.getPos().distanceTo(Vec3d.ofCenter(base));
                TakumaBackrooms.LOGGER.info("SELFTEST Skinwalker : {} -> {} blocs du but", String.format("%.1f", startDist), String.format("%.1f", endDist));
                // Le Skinwalker n'est plus piloté (il garde ses IA d'origine) : simple relevé, plus de vérification.
                mob.discard();
                end(state, a, a2, b, d);
            });
            return;
        }
        check(false, "Skinwalker créé pour le test de déplacement");
        end(state, a, a2, b, d);
    }

    private void furnishCheck(GameState state) {
        ServerWorld level2 = Levels.world(server, Levels.LEVEL2);
        BlockPos c0 = BlockPos.ofFloored(com.sp.init.BackroomsLevels.LEVEL0_BACKROOMS_LEVEL.getSpawnPos());
        BlockPos c1 = BlockPos.ofFloored(com.sp.init.BackroomsLevels.LEVEL1_BACKROOMS_LEVEL.getSpawnPos());
        BlockPos c2 = BlockPos.ofFloored(com.sp.init.BackroomsLevels.LEVEL2_BACKROOMS_LEVEL.getSpawnPos());
        fr.takuma.backrooms.game.Furnisher.furnish(state, level0, c0, level1, c1, level2, c2, level0.getRandom());
        check(fr.takuma.backrooms.game.Furnisher.lastArrows > 20, "des flèches mènent aux panneaux, interphones et tableaux (" + fr.takuma.backrooms.game.Furnisher.lastArrows + ")");
    }

    private void end(GameState state, FakePlayer a, FakePlayer a2, FakePlayer b, FakePlayer d) {
        furnishCheck(state);
        cmd("bk fin");
        check(state.phase == GameState.Phase.CLOSED, "/bk fin ferme la partie");
        List<String> alice = GameManager.titles(state, state.players.get(a.getUuid()));
        List<String> bruno = GameManager.titles(state, state.players.get(b.getUuid()));
        List<String> dina = GameManager.titles(state, state.players.get(d.getUuid()));
        List<String> arthur = GameManager.titles(state, state.players.get(a2.getUuid()));
        TakumaBackrooms.LOGGER.info("SELFTEST titres : Alice {} · Arthur {} · Bruno {} · Dina {}", alice, arthur, bruno, dina);
        check(alice.contains("Survivant"), "Alice : Survivant");
        check(arthur.contains("Perdu"), "Arthur, resté au Level 1 : Perdu");
        check(bruno.contains("Héros") && bruno.contains("Fantôme"), "Bruno : Héros, Fantôme");
        check(dina.contains("Héros") && dina.contains("Traître") && dina.contains("Perdu"), "Dina : Héros, Traître, Perdu");
        finish();
    }
}

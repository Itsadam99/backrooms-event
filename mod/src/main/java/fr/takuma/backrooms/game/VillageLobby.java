package fr.takuma.backrooms.game;

import com.mojang.datafixers.util.Pair;
import fr.takuma.backrooms.TakumaBackrooms;
import net.minecraft.block.Block;
import net.minecraft.block.FenceBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SignBlock;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.noise.NoiseConfig;
import net.minecraft.structure.StructureStart;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureKeys;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Le lobby de l'event : un vrai village Minecraft, rien de surprenant. On prend un village de plaine (maisons en
 * chêne, chemins de terre) posé sur un terrain plat et sec, le plus près possible du spawn. Les joueurs apparaissent
 * près de la cloche (le lieu de rencontre du village), en plein jour, avec un panneau de l'event.
 */
public final class VillageLobby {
    /** 2 : plus de lave autour du lobby. 3 : le village est clôturé. Un lobby plus ancien est remis à niveau au démarrage. */
    public static final int VERSION = 3;
    /** Marge entre les dernières maisons du village et la clôture. */
    private static final int MARGIN = 6;
    /** Hauteur des blocs invisibles au-dessus de la clôture. */
    private static final int WALL = 24;

    /** Le lobby posé : où l'on apparaît, et l'enclos du village. */
    public record Placed(BlockPos spot, BlockBox box) {}
    /** Rayon autour de la cloche gardé sans lave. */
    private static final int TIDY_RADIUS = 64;

    private VillageLobby() {}

    /** Trouve le village, fixe le spawn, le clôture et renvoie l'endroit où les joueurs apparaissent (null sans village). */
    public static Placed setUp(ServerWorld w) {
        BlockPos village = pickVillage(w);
        if (village == null) {
            TakumaBackrooms.LOGGER.warn("Aucun village trouvé près du spawn : lobby de secours dans le ciel");
            return null;
        }
        BlockPos bell = findBell(w, village);
        BlockPos center = bell != null ? bell : village;
        int lava = tidy(w, center);
        BlockPos spot = bell != null ? nearBell(w, bell) : surface(w, center);
        if (spot == null) spot = w.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, center);
        w.setSpawnPos(spot, 0f);
        GameRules rules = w.getGameRules();
        rules.get(GameRules.SPAWN_RADIUS).set(0, w.getServer());
        rules.get(GameRules.DO_DAYLIGHT_CYCLE).set(false, w.getServer());
        w.setTimeOfDay(1000);
        if (bell != null) board(w, bell, spot);
        BlockBox box = enclose(w, center);
        TakumaBackrooms.LOGGER.info("Lobby dans le village en {} (cloche {}, {} blocs de lave remplacés, clôture de {} à {})",
                spot, bell, lava, box.getMinX() + "," + box.getMinZ(), box.getMaxX() + "," + box.getMaxZ());
        return new Placed(spot, box);
    }

    /**
     * Une clôture en bois tout autour du village, à quelques blocs des dernières maisons, et des blocs invisibles
     * au-dessus pour qu'on ne l'enjambe pas. Dans l'eau, la clôture descend jusqu'au fond. Renvoie l'enclos.
     */
    public static BlockBox enclose(ServerWorld w, BlockPos center) {
        // Le village qui passe par ce chunk (le point de départ n'est pas forcément dans une de ses pièces).
        BlockBox village = null;
        var structures = w.getRegistryManager().get(RegistryKeys.STRUCTURE);
        for (StructureStart start : w.getStructureAccessor().getStructureStarts(new ChunkPos(center), s -> structures.getEntry(s).isIn(StructureTags.VILLAGE))) {
            BlockBox b = start.getBoundingBox();
            if (!start.hasChildren()) continue;
            if (center.getX() >= b.getMinX() - 16 && center.getX() <= b.getMaxX() + 16 && center.getZ() >= b.getMinZ() - 16 && center.getZ() <= b.getMaxZ() + 16) {
                village = b;
                break;
            }
        }
        int x0, x1, z0, z1;
        if (village != null) {
            x0 = Math.max(village.getMinX() - MARGIN, center.getX() - 96);
            x1 = Math.min(village.getMaxX() + MARGIN, center.getX() + 96);
            z0 = Math.max(village.getMinZ() - MARGIN, center.getZ() - 96);
            z1 = Math.min(village.getMaxZ() + MARGIN, center.getZ() + 96);
        } else {
            x0 = center.getX() - 48; x1 = center.getX() + 48; z0 = center.getZ() - 48; z1 = center.getZ() + 48;
        }
        List<BlockPos> fences = new ArrayList<>();
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (x != x0 && x != x1 && z != z0 && z != z1) continue;
                int top = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
                int floor = top; // premier bloc libre au-dessus du sol (sous l'eau s'il y en a)
                while (floor > w.getBottomY() && !w.getFluidState(p.set(x, floor - 1, z)).isEmpty()) floor--;
                for (int y = floor; y < top + WALL; y++) {
                    p.set(x, y, z);
                    BlockState s = w.getBlockState(p);
                    boolean water = s.getFluidState().isIn(FluidTags.WATER);
                    if (!s.isAir() && !s.isReplaceable()) continue; // arbres, maisons : on n'y touche pas
                    if (y == floor || water) {
                        w.setBlockState(p, Blocks.OAK_FENCE.getDefaultState().with(FenceBlock.WATERLOGGED, water), Block.NOTIFY_LISTENERS);
                        fences.add(p.toImmutable());
                    } else {
                        w.setBlockState(p, Blocks.BARRIER.getDefaultState(), Block.NOTIFY_LISTENERS);
                    }
                }
            }
        }
        // Les barrières se relient entre elles.
        for (BlockPos f : fences) {
            BlockState s = w.getBlockState(f);
            if (s.isOf(Blocks.OAK_FENCE)) w.setBlockState(f, Block.postProcessState(s, w, f), Block.NOTIFY_LISTENERS);
        }
        return new BlockBox(x0, w.getBottomY(), z0, x1, w.getTopY(), z1);
    }

    /**
     * Le village du lobby. D'abord le village de plaine le plus proche du spawn ; s'il est dans un creux, au bord d'une
     * falaise ou les pieds dans l'eau, on en compare d'autres tout autour. Sans village de plaine : le village le plus proche.
     */
    private static BlockPos pickVillage(ServerWorld w) {
        BlockPos spawn = w.getSpawnPos();
        var plains = w.getRegistryManager().get(RegistryKeys.STRUCTURE).getEntry(StructureKeys.VILLAGE_PLAINS);
        if (plains.isPresent()) {
            ChunkGenerator gen = w.getChunkManager().getChunkGenerator();
            NoiseConfig noise = w.getChunkManager().getNoiseConfig();
            RegistryEntryList<Structure> list = RegistryEntryList.of(plains.get());
            int[][] origins = {{0, 0}, {900, 0}, {-900, 0}, {0, 900}, {0, -900}, {650, 650}, {-650, 650}, {650, -650}, {-650, -650}};
            List<BlockPos> seen = new ArrayList<>();
            BlockPos best = null;
            double bestScore = Double.MAX_VALUE;
            for (int[] o : origins) {
                Pair<BlockPos, RegistryEntry<Structure>> found = gen.locateStructure(w, list, spawn.add(o[0], 0, o[1]), 48, false);
                if (found == null) continue;
                BlockPos v = found.getFirst();
                if (seen.stream().anyMatch(s -> s.getSquaredDistance(v) < 96 * 96)) continue;
                seen.add(v);
                double terrain = terrainScore(w, gen, noise, v.add(8, 0, 8));
                double score = terrain + Math.sqrt(v.getSquaredDistance(spawn)) / 500.0;
                TakumaBackrooms.LOGGER.info("Village de plaine en {} : terrain {}", v, String.format(java.util.Locale.ROOT, "%.2f", terrain));
                if (score < bestScore) { bestScore = score; best = v; }
                if (o == origins[0] && terrain < 1.0) return v; // le plus proche est déjà bien placé
            }
            if (best != null) return best;
        }
        return w.locateStructure(StructureTags.VILLAGE, spawn, 100, false);
    }

    /**
     * Note du terrain autour d'un village, d'après le relief naturel (sans générer de chunks). 0 : plaine plate et
     * sèche. Plus c'est haut, plus il y a de bosses, d'eau ou de falaises autour de la place.
     */
    private static double terrainScore(ServerWorld w, ChunkGenerator gen, NoiseConfig noise, BlockPos center) {
        int[] inner = new int[9];
        int k = 0;
        for (int dx = -8; dx <= 8; dx += 8) {
            for (int dz = -8; dz <= 8; dz += 8) {
                inner[k++] = gen.getHeight(center.getX() + dx, center.getZ() + dz, Heightmap.Type.OCEAN_FLOOR_WG, w, noise);
            }
        }
        Arrays.sort(inner);
        int h0 = inner[4];
        int n = 0, rough = 0, wet = 0, cliff = 0;
        for (int dx = -56; dx <= 56; dx += 8) {
            for (int dz = -56; dz <= 56; dz += 8) {
                if (dx * dx + dz * dz > 56 * 56) continue;
                int x = center.getX() + dx, z = center.getZ() + dz;
                int floor = gen.getHeight(x, z, Heightmap.Type.OCEAN_FLOOR_WG, w, noise);
                int surface = gen.getHeight(x, z, Heightmap.Type.WORLD_SURFACE_WG, w, noise);
                n++;
                if (Math.abs(floor - h0) > 5) rough++;
                if (surface > floor) wet++;
                cliff = Math.max(cliff, floor - h0);
            }
        }
        return 10.0 * rough / n + 4.0 * wet / n + Math.max(0, cliff - 8) * 0.5;
    }

    /** Pas de lave à la surface autour du lobby : les mares de lave deviennent des mares d'eau. Renvoie le nombre de blocs changés. */
    public static int tidy(ServerWorld w, BlockPos center) {
        int changed = 0;
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (int dx = -TIDY_RADIUS; dx <= TIDY_RADIUS; dx++) {
            for (int dz = -TIDY_RADIUS; dz <= TIDY_RADIUS; dz++) {
                int x = center.getX() + dx, z = center.getZ() + dz;
                int top = w.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
                for (int y = top - 1; y >= top - 8; y--) {
                    p.set(x, y, z);
                    if (w.getFluidState(p).isIn(FluidTags.LAVA)) {
                        w.setBlockState(p, Blocks.WATER.getDefaultState(), Block.NOTIFY_LISTENERS);
                        changed++;
                    }
                }
            }
        }
        return changed;
    }

    /** La cloche du village, dans un rayon de 48 blocs autour du point trouvé. */
    private static BlockPos findBell(ServerWorld w, BlockPos around) {
        BlockPos best = null;
        for (int dx = -48; dx <= 48; dx++) {
            for (int dz = -48; dz <= 48; dz++) {
                int x = around.getX() + dx, z = around.getZ() + dz;
                int top = w.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
                for (int y = top - 3; y <= top + 1; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (w.getBlockState(p).isOf(Blocks.BELL) && (best == null || p.getSquaredDistance(around) < best.getSquaredDistance(around))) {
                        best = p;
                    }
                }
            }
        }
        return best;
    }

    /**
     * Un endroit au sol près de la cloche, jamais sur un toit : à la hauteur de la place (le pied de la cloche),
     * à deux blocs près. On cherche d'abord au sud, pour que les joueurs arrivent face à la cloche.
     */
    private static BlockPos nearBell(ServerWorld w, BlockPos bell) {
        int ground = bell.getY() - 1;
        for (int r = 2; r <= 9; r++) {
            BlockPos south = surface(w, bell.south(r));
            if (south != null && Math.abs(south.getY() - ground) <= 2) return south;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    BlockPos s = surface(w, bell.add(dx, 0, dz));
                    if (s != null && Math.abs(s.getY() - ground) <= 2) return s;
                }
            }
        }
        return surface(w, bell.south(3));
    }

    /** Un endroit où tenir debout (sol plein, deux blocs d'air), à la surface de cette colonne. */
    private static BlockPos surface(ServerWorld w, BlockPos column) {
        BlockPos top = w.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, column);
        BlockState ground = w.getBlockState(top.down());
        boolean ok = ground.isSolidBlock(w, top.down()) && w.getBlockState(top).isAir() && w.getBlockState(top.up()).isAir();
        return ok ? top : null;
    }

    /** Un panneau de l'event planté face aux joueurs qui arrivent, à côté de la cloche. */
    private static void board(ServerWorld w, BlockPos bell, BlockPos spot) {
        BlockPos pos = surface(w, spot.north(2).east(2));
        if (pos == null || pos.isWithinDistance(bell, 1.5)) return;
        w.setBlockState(pos, Blocks.DARK_OAK_SIGN.getDefaultState().with(SignBlock.ROTATION, 0));
        if (w.getBlockEntity(pos) instanceof SignBlockEntity sign) {
            sign.changeText(t -> t.withMessage(0, Text.literal("TAKUMA").formatted(Formatting.BOLD))
                    .withMessage(1, Text.literal("BACKROOMS").formatted(Formatting.GOLD, Formatting.BOLD))
                    .withMessage(2, Text.literal("Le départ se fait"))
                    .withMessage(3, Text.literal("près de la cloche.")), true);
            sign.setWaxed(true);
            sign.markDirty();
        }
    }

    /** L'ancien lobby construit dans le ciel ? (pour basculer les mondes existants vers le village) */
    public static boolean isOldSkyLobby(GameState.Spot spot) {
        BlockPos p = spot.pos();
        return spot.world().equals("minecraft:overworld") && p.getY() >= 190
                && Math.abs(p.getX() - LobbyBuilder.ORIGIN.getX()) < 40 && Math.abs(p.getZ() - LobbyBuilder.ORIGIN.getZ()) < 40;
    }
}

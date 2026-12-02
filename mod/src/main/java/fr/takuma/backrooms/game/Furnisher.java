package fr.takuma.backrooms.game;

import fr.takuma.backrooms.TakumaBackrooms;
import fr.takuma.backrooms.block.FuseBoxBlock;
import fr.takuma.backrooms.block.HiddenSymbolBlock;
import fr.takuma.backrooms.block.IntercomBlock;
import fr.takuma.backrooms.block.ModBlocks;
import fr.takuma.backrooms.block.SymbolPanelBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Identifier;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;

/**
 * Pose, au /bk start, tout ce qu'il faut pour les énigmes : panneaux, interphones, symboles cachés et caisses
 * au Level 0 ; tableaux électriques et caisses au Level 1 ; caisses (avec les cassettes) au Level 2.
 * Les positions sont gardées pour que le talkie puisse guider vers l'objectif le plus proche.
 */
public final class Furnisher {
    /** Nombre de flèches posées au dernier équipement des niveaux (pour le test). */
    public static int lastArrows;

    private Furnisher() {}

    public static void furnish(GameState state, ServerWorld level0, BlockPos c0, ServerWorld level1, BlockPos c1,
                               ServerWorld level2, BlockPos c2, Random random) {
        long t = System.currentTimeMillis();
        state.doors.clear();
        state.doors.put("panneaux", wallBlocks(level0, c0, 8, 40, 240, random, ModBlocks.SYMBOL_PANEL.getDefaultState(), SymbolPanelBlock.FACING));
        state.doors.put("interphones", wallBlocks(level0, c0, 10, 20, 240, random, ModBlocks.INTERCOM.getDefaultState(), IntercomBlock.FACING));
        List<BlockPos> symbols = new ArrayList<>();
        for (int i = 0; i < 48; i++) {
            BlockPos spot = Levels.ring(level0, c0, 8, 220, random);
            if (spot == null) continue;
            BlockPos p = spot.up();
            level0.setBlockState(p, ModBlocks.HIDDEN_SYMBOL.getDefaultState().with(HiddenSymbolBlock.SYMBOL, random.nextInt(16)), Block.NOTIFY_LISTENERS);
            symbols.add(p);
        }
        state.doors.put("symboles", symbols);
        state.doors.put("caisses|" + Levels.LEVEL0, crates(level0, c0, 30, 5, 250, random));
        state.doors.put("tableaux", tableaux(level1, c1, 5, 20, 150, random));
        state.doors.put("caisses|" + Levels.LEVEL1, crates(level1, c1, 15, 5, 160, random));
        if (level2 != null) state.doors.put("caisses|" + Levels.LEVEL2, crates(level2, c2, 25, 5, 150, random));
        // Des flèches peintes sur les murs, qui mènent aux panneaux, aux interphones et aux tableaux électriques.
        List<BlockPos> targets0 = new ArrayList<>(state.doors.get("panneaux"));
        targets0.addAll(state.doors.get("interphones"));
        int arrows = arrows(level0, targets0, 6, random) + arrows(level1, state.doors.get("tableaux"), 8, random);
        lastArrows = arrows;
        state.markDirty();
        TakumaBackrooms.LOGGER.info("Niveaux équipés en {} ms : {} panneaux, {} interphones, {} symboles, {} tableaux, {} flèches",
                System.currentTimeMillis() - t, state.doors.get("panneaux").size(), state.doors.get("interphones").size(),
                symbols.size(), state.doors.get("tableaux").size(), arrows);
    }

    /**
     * Les flèches du mod (tracées au marqueur sur les murs), posées dans les couloirs autour de chaque cible et
     * tournées vers elle. Une flèche fait plus de deux blocs de large : il faut un mur plein et un couloir libre.
     */
    private static int arrows(ServerWorld w, List<BlockPos> targets, int perTarget, Random random) {
        Block right1 = Registries.BLOCK.get(new Identifier("spb-revamped", "arrow1"));
        Block right2 = Registries.BLOCK.get(new Identifier("spb-revamped", "arrow2"));
        Block left = Registries.BLOCK.get(new Identifier("spb-revamped", "arrow3"));
        if (right1 == Blocks.AIR || left == Blocks.AIR || !left.getDefaultState().contains(Properties.HORIZONTAL_FACING)) return 0;
        int placed = 0;
        for (BlockPos t : targets) {
            int done = 0;
            for (int tries = 0; tries < perTarget * 10 && done < perTarget; tries++) {
                double a = random.nextDouble() * Math.PI * 2;
                int r = 6 + random.nextInt(28);
                BlockPos floor = Levels.findFloor(w, t.getX() + (int) (Math.cos(a) * r), t.getZ() + (int) (Math.sin(a) * r), 2);
                if (floor == null) continue;
                BlockPos at = floor.up();
                if (!w.getBlockState(at).isAir()) continue;
                for (Direction wall : Direction.Type.HORIZONTAL.getShuffled(random)) {
                    Direction face = wall.getOpposite();
                    Direction side = face.rotateYCounterclockwise(); // la droite de celui qui regarde le mur
                    BlockPos wp = at.offset(wall);
                    if (!w.getBlockState(wp).isSolidBlock(w, wp)
                            || !w.getBlockState(wp.offset(side)).isSolidBlock(w, wp.offset(side))
                            || !w.getBlockState(wp.offset(side.getOpposite())).isSolidBlock(w, wp.offset(side.getOpposite()))
                            || !w.getBlockState(at.offset(side)).isAir() || !w.getBlockState(at.offset(side.getOpposite())).isAir()) continue;
                    int along = (t.getX() - at.getX()) * side.getOffsetX() + (t.getZ() - at.getZ()) * side.getOffsetZ();
                    if (Math.abs(along) < 3) break; // la cible est derrière ce mur ou droit devant : une flèche n'aiderait pas
                    Block arrow = along > 0 ? (random.nextBoolean() ? right1 : right2) : left;
                    w.setBlockState(at, arrow.getDefaultState().with(Properties.HORIZONTAL_FACING, face), Block.NOTIFY_LISTENERS);
                    done++;
                    placed++;
                    break;
                }
            }
        }
        return placed;
    }

    /** Un bloc posé contre un mur, à hauteur de main, tourné vers le couloir. */
    private static List<BlockPos> wallBlocks(ServerWorld w, BlockPos center, int count, int minR, int maxR, Random random,
                                             BlockState base, net.minecraft.state.property.DirectionProperty facing) {
        List<BlockPos> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            BlockPos spot = Levels.ring(w, center, minR, maxR, random);
            if (spot == null) continue;
            BlockPos at = spot.up();
            Direction face = Direction.NORTH;
            for (Direction d : Direction.Type.HORIZONTAL) {
                if (w.getBlockState(at.offset(d)).isSolidBlock(w, at.offset(d))) { face = d.getOpposite(); break; }
            }
            w.setBlockState(at, base.with(facing, face), Block.NOTIFY_ALL);
            out.add(at);
        }
        return out;
    }

    private static List<BlockPos> crates(ServerWorld w, BlockPos center, int count, int minR, int maxR, Random random) {
        List<BlockPos> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            BlockPos spot = Levels.ring(w, center, minR, maxR, random);
            if (spot == null) continue;
            w.setBlockState(spot, ModBlocks.LOOT_CRATE.getDefaultState(), Block.NOTIFY_ALL);
            out.add(spot);
        }
        return out;
    }

    /** Un tableau électrique : trois boîtiers numérotés I, II, III côte à côte. */
    private static List<BlockPos> tableaux(ServerWorld w, BlockPos center, int count, int minR, int maxR, Random random) {
        List<BlockPos> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            BlockPos spot = Levels.ring(w, center, minR, maxR, random);
            if (spot == null) continue;
            BlockPos at = spot.up();
            Direction along = random.nextBoolean() ? Direction.EAST : Direction.SOUTH;
            Direction face = along.rotateYClockwise();
            for (int n = 0; n < 3; n++) {
                BlockPos p = at.offset(along, n);
                w.setBlockState(p, ModBlocks.FUSE_BOX.getDefaultState().with(FuseBoxBlock.FACING, face).with(FuseBoxBlock.NUMBER, n + 1), Block.NOTIFY_ALL);
            }
            out.add(at);
        }
        return out;
    }
}

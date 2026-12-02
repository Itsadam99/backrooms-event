package fr.takuma.backrooms.game;

import fr.takuma.backrooms.block.ModBlocks;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;

/**
 * Les cages du Skinwalker, construites sur le moment, plus loin dans le niveau : une cellule de barreaux
 * autour du joueur pris, avec le verrou sur une face. Les autres doivent venir l'ouvrir.
 */
public final class Cages {
    private Cages() {}

    /** Construit une cage à 50-90 blocs de from. Renvoie {pieds du prisonnier, verrou} ou null. */
    public static BlockPos[] build(ServerWorld world, BlockPos from, Random random) {
        BlockPos cell = Levels.ring(world, from, 50, 90, random);
        if (cell == null) return null;
        Direction face = Direction.Type.HORIZONTAL.random(random);
        BlockPos lock = cell.offset(face);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                for (int dy = 0; dy <= 1; dy++) {
                    BlockPos p = cell.add(dx, dy, dz);
                    if (!world.getBlockState(p).isAir() && !world.getBlockState(p).isReplaceable()) continue;
                    world.setBlockState(p, Blocks.IRON_BARS.getDefaultState());
                }
            }
        }
        // Un plafond bas au-dessus de la cellule, au cas où le niveau est ouvert vers le haut.
        if (world.getBlockState(cell.up(2)).isAir()) world.setBlockState(cell.up(2), Blocks.IRON_BARS.getDefaultState());
        world.setBlockState(lock, ModBlocks.CAGE_LOCK.getDefaultState());
        world.setBlockState(lock.up(), Blocks.IRON_BARS.getDefaultState());
        return new BlockPos[]{cell, lock};
    }

    /** Démonte une cage (barreaux et verrou autour de la cellule). */
    public static void clear(ServerWorld world, BlockPos lock) {
        for (BlockPos p : BlockPos.iterate(lock.add(-2, -1, -2), lock.add(2, 3, 2))) {
            var b = world.getBlockState(p).getBlock();
            if (b == Blocks.IRON_BARS || b == ModBlocks.CAGE_LOCK) world.setBlockState(p, Blocks.AIR.getDefaultState());
        }
    }
}

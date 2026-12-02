package fr.takuma.backrooms.game;

import net.minecraft.block.BlockState;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/** Les niveaux des Backrooms (dimensions du mod d'origine) et la recherche d'endroits où poser quelqu'un. */
public final class Levels {
    public static final String LEVEL0 = "spb-revamped:level0";
    public static final String LEVEL1 = "spb-revamped:level1";
    public static final String LEVEL2 = "spb-revamped:level2";

    private Levels() {}

    public static ServerWorld world(MinecraftServer server, String id) {
        return server.getWorld(RegistryKey.of(RegistryKeys.WORLD, new Identifier(id)));
    }

    public static String id(World world) {
        return world.getRegistryKey().getValue().toString();
    }

    public static boolean isBackrooms(World world) {
        return world.getRegistryKey().getValue().getNamespace().equals("spb-revamped");
    }

    /** Hauteur du sol de chaque niveau (là où le mod fait apparaître les joueurs). */
    public static int floorY(String world) {
        return switch (world) {
            case LEVEL0 -> 21;
            case LEVEL1 -> 21;
            default -> 64;
        };
    }

    /** Hauteur du sol d'un niveau, d'après le point d'apparition du mod. */
    public static int floorY(net.minecraft.world.World world) {
        try {
            return com.sp.init.BackroomsLevels.getLevel(world).map(l -> (int) Math.floor(l.getSpawnPos().y)).orElse(floorY(id(world)));
        } catch (Throwable t) {
            return floorY(id(world));
        }
    }

    private static boolean standable(ServerWorld w, BlockPos feet) {
        BlockState below = w.getBlockState(feet.down());
        return below.isSolidBlock(w, feet.down())
                && w.getBlockState(feet).getCollisionShape(w, feet).isEmpty()
                && w.getBlockState(feet.up()).getCollisionShape(w, feet.up()).isEmpty();
    }

    /**
     * Cherche, autour de (x, z), un endroit où un joueur tient debout, près du sol du niveau. Charge les chunks
     * nécessaires (le niveau se génère). Renvoie null si rien dans le rayon.
     */
    public static BlockPos findFloor(ServerWorld w, int x, int z, int radius) {
        int base = floorY(w);
        for (BlockPos p : BlockPos.iterateOutwards(new BlockPos(x, base, z), radius, 0, radius)) {
            w.getChunk(p.getX() >> 4, p.getZ() >> 4);
            // Pas plus de 2 blocs au-dessus ou en dessous du sol du niveau : sinon on finirait sur le plafond.
            for (int dy = 0; dy <= 2; dy++) {
                BlockPos up = p.up(dy), down = p.down(dy);
                if (standable(w, up)) return up.toImmutable();
                if (dy > 0 && standable(w, down)) return down.toImmutable();
            }
        }
        return null;
    }

    /** Un point au hasard sur un anneau autour du centre, posé au sol. */
    public static BlockPos ring(ServerWorld w, BlockPos center, int minR, int maxR, Random random) {
        for (int attempt = 0; attempt < 12; attempt++) {
            double a = random.nextDouble() * Math.PI * 2;
            int r = minR + random.nextInt(Math.max(1, maxR - minR));
            BlockPos found = findFloor(w, center.getX() + (int) (Math.cos(a) * r), center.getZ() + (int) (Math.sin(a) * r), 10);
            if (found != null) return found;
        }
        return null;
    }

    /** « au nord-est », etc., vu depuis from vers to. */
    public static String direction(BlockPos from, BlockPos to) {
        double dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
        double deg = (Math.toDegrees(Math.atan2(dx, -dz)) + 360) % 360; // 0 = nord (-z)
        String[] names = {"au nord", "au nord-est", "à l'est", "au sud-est", "au sud", "au sud-ouest", "à l'ouest", "au nord-ouest"};
        return names[(int) Math.round(deg / 45.0) % 8];
    }

    public static String distance(double d) {
        if (d < 25) return "tout près";
        if (d < 70) return "pas loin";
        if (d < 160) return "loin";
        return "très loin";
    }
}

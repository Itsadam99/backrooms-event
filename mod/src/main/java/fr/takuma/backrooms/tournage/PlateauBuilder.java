package fr.takuma.backrooms.tournage;

import fr.takuma.backrooms.TakumaBackrooms;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PaneBlock;
import net.minecraft.block.SignBlock;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.command.argument.BlockArgumentParser;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Construit le plateau de tournage dans son monde, d'après plateau.json. */
public final class PlateauBuilder {
    /** Version du lobby (GameState.lobbyVersion) : 4 = le plateau, 5 = enrichi et la chute, 6 = le décor en modèles 3D,
     *  7 = l'enseigne, les magasins, les figurants qui ne traversent plus rien. */
    public static final int VERSION = 7;

    private PlateauBuilder() {}

    /** Construit le plateau et en fait le lobby. */
    public static void install(fr.takuma.backrooms.game.GameState state, ServerWorld w) {
        BlockBox box = build(w);
        BlockPos spawn = spawn();
        state.lobby = new fr.takuma.backrooms.game.GameState.Spot(Plateau.WORLD, spawn);
        state.lobbyMin = new BlockPos(box.getMinX(), box.getMinY(), box.getMinZ());
        state.lobbyMax = new BlockPos(box.getMaxX(), box.getMaxY(), box.getMaxZ());
        state.lobbyVersion = VERSION;
        state.markDirty();
        w.setSpawnPos(spawn, Plateau.get().spawnYaw);
        TakumaBackrooms.LOGGER.info("Lobby : plateau de tournage, apparition en {}", spawn.toShortString());
    }

    private static final Map<String, BlockState> CACHE = new HashMap<>();

    private static BlockState state(String s) {
        return CACHE.computeIfAbsent(s, k -> {
            try {
                return BlockArgumentParser.block(Registries.BLOCK.getReadOnlyWrapper(), k, false).blockState();
            } catch (Exception e) {
                TakumaBackrooms.LOGGER.warn("Bloc inconnu dans plateau.json : {}", k);
                return Blocks.AIR.getDefaultState();
            }
        });
    }

    /** Pose le décor. Renvoie l'enclos où les joueurs restent (le grillage). */
    public static BlockBox build(ServerWorld w) {
        long t = System.currentTimeMillis();
        Plateau p = Plateau.get();
        BlockPos o = new BlockPos(p.origin[0], p.origin[1], p.origin[2]);
        List<BlockPos> connect = new ArrayList<>();
        BlockPos.Mutable m = new BlockPos.Mutable();
        int count = 0, cleared = 0;
        BlockState air = Blocks.AIR.getDefaultState();
        for (int[] c : p.clear) { // l'ancien décor s'en va d'abord
            for (int x = c[0]; x <= c[3]; x++) {
                for (int z = c[2]; z <= c[5]; z++) {
                    for (int y = c[1]; y <= c[4]; y++) {
                        m.set(o.getX() + x, o.getY() + y, o.getZ() + z);
                        if (!w.getBlockState(m).isAir()) {
                            w.removeBlockEntity(m);
                            w.setBlockState(m, air, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                            cleared++;
                        }
                    }
                }
            }
        }
        for (Plateau.Box b : p.boxes) {
            BlockState s = state(b.block());
            for (int x = b.x0(); x <= b.x1(); x++) {
                for (int y = b.y0(); y <= b.y1(); y++) {
                    for (int z = b.z0(); z <= b.z1(); z++) {
                        m.set(o.getX() + x, o.getY() + y, o.getZ() + z);
                        if (s.getBlock() instanceof PaneBlock) connect.add(m.toImmutable());
                        if (w.getBlockState(m) == s) continue; // déjà en place (reconstruction)
                        w.setBlockState(m, s, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                        count++;
                    }
                }
            }
        }
        for (BlockPos q : connect) { // grillage et barreaux qui se rejoignent
            BlockState s = w.getBlockState(q);
            w.setBlockState(q, Block.postProcessState(s, w, q), Block.NOTIFY_LISTENERS);
        }
        // Mur invisible au-dessus du grillage (sauf au nord, fermé par l'entrepôt).
        int x0 = p.wallFrom[0], x1 = p.wallTo[0], z0 = p.wallFrom[2], z1 = p.wallTo[2];
        for (int y = p.wallFrom[1]; y <= p.wallTo[1]; y++) {
            for (int x = x0; x <= x1; x++) {
                barrier(w, m.set(o.getX() + x, o.getY() + y, o.getZ() + z1));
            }
            for (int z = z0; z <= z1; z++) {
                barrier(w, m.set(o.getX() + x0, o.getY() + y, o.getZ() + z));
                barrier(w, m.set(o.getX() + x1, o.getY() + y, o.getZ() + z));
            }
        }
        for (Plateau.Sign sg : p.signs) {
            BlockPos q = o.add(sg.x(), sg.y(), sg.z());
            w.setBlockState(q, Blocks.SPRUCE_SIGN.getDefaultState().with(SignBlock.ROTATION, sg.rot()), Block.NOTIFY_ALL);
            if (w.getBlockEntity(q) instanceof SignBlockEntity sign) {
                List<String> l = sg.lines();
                sign.changeText(tx -> {
                    for (int i = 0; i < Math.min(4, l.size()); i++) tx = tx.withMessage(i, Text.literal(l.get(i)).formatted(i < 2 ? Formatting.BOLD : Formatting.RESET));
                    return tx;
                }, true);
                sign.setWaxed(true);
                sign.markDirty();
            }
        }
        TakumaBackrooms.LOGGER.info("Plateau de tournage construit en {} ms ({} blocs posés, {} retirés)", System.currentTimeMillis() - t, count, cleared);
        return new BlockBox(o.getX() + x0 + 1, w.getBottomY(), o.getZ() + p.wallFrom[2], o.getX() + x1 - 1, w.getTopY(), o.getZ() + z1 - 1);
    }

    private static void barrier(ServerWorld w, BlockPos q) {
        if (w.getBlockState(q).isAir()) w.setBlockState(q, Blocks.BARRIER.getDefaultState(), Block.NOTIFY_LISTENERS);
    }

    /** Où l'on apparaît sur le plateau, et vers où l'on regarde. */
    public static BlockPos spawn() {
        Plateau p = Plateau.get();
        return new BlockPos((int) Math.floor(p.origin[0] + p.spawn[0]), p.origin[1] + (int) p.spawn[1], (int) Math.floor(p.origin[2] + p.spawn[2]));
    }
}

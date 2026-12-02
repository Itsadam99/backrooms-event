package fr.takuma.backrooms.game;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.WallSignBlock;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.enums.BlockHalf;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/**
 * Le lobby de l'event, construit par le code au premier démarrage, haut dans le ciel de l'Overworld (rien ne
 * se voit de l'extérieur) : une salle d'attente façon Backrooms, avec les vrais blocs du mod. Moquette, papier
 * peint jaune, plafond à dalles et néons, piliers, comptoir d'accueil, chaises face à un mur d'écrans, panneaux
 * de règles, et au fond un couloir qui s'enfonce dans le noir sous des lampes de secours.
 */
public final class LobbyBuilder {
    public static final BlockPos ORIGIN = new BlockPos(0, 200, 0);
    private static final int HALF = 14;      // salle de 29 x 29
    private static final int HEIGHT = 6;     // sous plafond
    private static final int CORRIDOR = 22;  // longueur du couloir au sud

    private LobbyBuilder() {}

    private static BlockState spb(String id) {
        Block b = Registries.BLOCK.get(new Identifier("spb-revamped", id));
        return b == Blocks.AIR ? Blocks.YELLOW_TERRACOTTA.getDefaultState() : b.getDefaultState();
    }

    private static void set(ServerWorld w, BlockPos p, BlockState s) {
        w.setBlockState(p, s, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
    }

    /** Construit le lobby et renvoie l'endroit où les joueurs apparaissent. */
    public static BlockPos build(ServerWorld w) {
        BlockState wall = spb("wall_block"), wallLow = spb("wallpaper_bottom_block"), carpet = spb("carpet_block"),
                ceiling = spb("ceiling_tile"), light = spb("fluorescent_light"), pillar = spb("wall_block_2"),
                emergency = spb("emergency_light"), trim = spb("bottom_trim");
        int x0 = ORIGIN.getX(), y0 = ORIGIN.getY(), z0 = ORIGIN.getZ();

        // Boîte fermée : sol, murs, plafond (le tout entouré d'une coque pour que rien ne fuie).
        for (int x = -HALF - 1; x <= HALF + 1; x++) {
            for (int z = -HALF - 1; z <= HALF + 1; z++) {
                set(w, new BlockPos(x0 + x, y0 - 1, z0 + z), Blocks.SMOOTH_STONE.getDefaultState());
                boolean edge = Math.abs(x) == HALF + 1 || Math.abs(z) == HALF + 1;
                for (int y = 0; y < HEIGHT; y++) {
                    BlockPos p = new BlockPos(x0 + x, y0 + y, z0 + z);
                    set(w, p, edge ? (y == 0 ? wallLow : wall) : Blocks.AIR.getDefaultState());
                }
                set(w, new BlockPos(x0 + x, y0, z0 + z).down(), carpet);
                BlockPos c = new BlockPos(x0 + x, y0 + HEIGHT, z0 + z);
                boolean lamp = !edge && Math.floorMod(x, 4) == 2 && Math.floorMod(z, 4) == 2;
                set(w, c, edge ? wall : lamp ? light : ceiling);
                set(w, c.up(), Blocks.SMOOTH_STONE.getDefaultState());
            }
        }

        // Piliers jaunes, comme au Level 0.
        for (int px : new int[]{-8, 0, 8}) {
            for (int pz : new int[]{-8, 8}) {
                for (int y = 0; y < HEIGHT; y++) set(w, new BlockPos(x0 + px, y0 + y, z0 + pz), y == 0 ? wallLow : pillar);
            }
        }

        // Comptoir d'accueil au nord, en bois sombre, avec une plinthe.
        for (int x = -5; x <= 5; x++) {
            set(w, new BlockPos(x0 + x, y0, z0 - 10), Blocks.DARK_OAK_PLANKS.getDefaultState());
            set(w, new BlockPos(x0 + x, y0 + 1, z0 - 10), Blocks.DARK_OAK_SLAB.getDefaultState());
        }
        set(w, new BlockPos(x0 - 2, y0 + 2, z0 - 10), Blocks.LANTERN.getDefaultState());
        set(w, new BlockPos(x0 + 3, y0 + 2, z0 - 10), Blocks.PLAYER_HEAD.getDefaultState());

        // Mur d'écrans à l'ouest : de vieux téléviseurs éteints, une seule allumée.
        for (int z = -4; z <= 4; z++) {
            for (int y = 1; y <= 3; y++) {
                BlockPos p = new BlockPos(x0 - HALF, y0 + y, z0 + z);
                set(w, p, (z == 0 && y == 2) ? Blocks.SEA_LANTERN.getDefaultState() : Blocks.BLACK_CONCRETE.getDefaultState());
            }
        }
        // Rangées de chaises tournées vers les écrans.
        for (int x = -10; x <= -6; x += 2) {
            for (int z = -3; z <= 3; z++) {
                if (z == 0) continue;
                set(w, new BlockPos(x0 + x, y0, z0 + z), Blocks.SPRUCE_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.EAST).with(StairsBlock.HALF, BlockHalf.BOTTOM));
            }
        }
        // Quelques plantes en pot et des caisses, pour que l'endroit ait l'air habité (puis abandonné).
        for (BlockPos p : new BlockPos[]{new BlockPos(12, 0, -12), new BlockPos(-12, 0, -12), new BlockPos(12, 0, 6), new BlockPos(-12, 0, 10)}) {
            set(w, ORIGIN.add(p), Blocks.POTTED_FERN.getDefaultState());
        }
        BlockState crate = spb("wooden_crate");
        set(w, ORIGIN.add(11, 0, 11), crate);
        set(w, ORIGIN.add(12, 0, 11), crate);
        set(w, ORIGIN.add(11, 1, 11), crate);

        // Le couloir au sud : de plus en plus sombre, seulement des lampes de secours.
        for (int z = HALF + 1; z <= HALF + CORRIDOR; z++) {
            for (int x = -3; x <= 3; x++) {
                for (int y = -1; y <= HEIGHT; y++) {
                    BlockPos p = new BlockPos(x0 + x, y0 + y, z0 + z);
                    boolean side = Math.abs(x) == 3;
                    if (y == -1) set(w, p, carpet);
                    else if (y == HEIGHT) set(w, p, (x == 0 && z % 5 == 0) ? emergency : ceiling);
                    else set(w, p, side ? (y == 0 ? wallLow : wall) : Blocks.AIR.getDefaultState());
                }
            }
        }
        for (int x = -3; x <= 3; x++) for (int y = -1; y <= HEIGHT; y++) set(w, new BlockPos(x0 + x, y0 + y, z0 + HALF + CORRIDOR + 1), wall);
        for (int x = -2; x <= 2; x++) for (int y = 0; y < HEIGHT; y++) set(w, new BlockPos(x0 + x, y0 + y, z0 + HALF + 1), Blocks.AIR.getDefaultState());

        // Panneaux : les règles, à lire en attendant.
        sign(w, ORIGIN.add(-3, 2, -HALF), Direction.SOUTH, "TAKUMA", "× BACKROOMS", "Sors vivant.", "");
        sign(w, ORIGIN.add(-1, 2, -HALF), Direction.SOUTH, "Escouades de 4", "tirées au sort", "au départ.", "Une seule vie.");
        sign(w, ORIGIN.add(1, 2, -HALF), Direction.SOUTH, "Votre clé est en", "5 morceaux,", "chez les autres", "escouades.");
        sign(w, ORIGIN.add(3, 2, -HALF), Direction.SOUTH, "Le Skinwalker", "enferme. Vos amis", "ont 5 minutes", "pour vous ouvrir.");
        sign(w, ORIGIN.add(HALF, 2, -1), Direction.WEST, "Tuer quelqu'un", "te marque", "dix minutes.", "");
        sign(w, ORIGIN.add(HALF, 2, 1), Direction.WEST, "Level 1 : il faut", "du courant pour", "ouvrir la sortie.", "Électricien !");

        BlockPos spawn = ORIGIN.add(0, 0, 2);
        w.setSpawnPos(spawn, 0f);
        return spawn;
    }

    /** La prison des victimes du Skinwalker : une petite salle noire et close, construite une fois. */
    public static void ensurePrison(ServerWorld w, BlockPos c) {
        if (w.getBlockState(c.down()).isOf(Blocks.BLACK_CONCRETE) && w.getBlockState(c).isAir()) return;
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = -1; y <= 4; y++) {
            boolean shell = Math.abs(x) == 3 || Math.abs(z) == 3 || y == -1 || y == 4;
            set(w, c.add(x, y, z), shell ? Blocks.BLACK_CONCRETE.getDefaultState() : Blocks.AIR.getDefaultState());
        }
        set(w, c.add(0, 3, 0), Blocks.SHROOMLIGHT.getDefaultState());
        set(w, c.add(0, 4, 0), Blocks.BLACK_CONCRETE.getDefaultState());
        sign(w, c.add(0, 1, -2), Direction.SOUTH, "PRIS PAR", "UN SKINWALKER", "Il a votre visage.", "Patientez.");
    }

    private static void sign(ServerWorld w, BlockPos pos, Direction facing, String l1, String l2, String l3, String l4) {
        set(w, pos, Blocks.DARK_OAK_WALL_SIGN.getDefaultState().with(WallSignBlock.FACING, facing));
        if (w.getBlockEntity(pos) instanceof SignBlockEntity sign) {
            sign.changeText(t -> t.withMessage(0, Text.literal(l1).formatted(Formatting.BOLD))
                    .withMessage(1, Text.literal(l2)).withMessage(2, Text.literal(l3)).withMessage(3, Text.literal(l4))
                    .withGlowing(true), true);
            sign.setWaxed(true);
        }
    }
}

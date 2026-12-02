package fr.takuma.backrooms.block;

import fr.takuma.backrooms.game.GameManager;
import fr.takuma.backrooms.game.GameState;
import fr.takuma.backrooms.game.PlayerRecord;
import fr.takuma.backrooms.game.Squad;
import fr.takuma.backrooms.item.KeyPieceItem;
import fr.takuma.backrooms.item.ModItems;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * La porte de sortie. Une escouade qui réunit ses cinq morceaux de clé l'ouvre pour de bon : ensuite chacun
 * de ses membres peut sortir en cliquant dessus.
 */
public class ExitDoorBlock extends Block {
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;

    public ExitDoorBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;
        if (hand != Hand.MAIN_HAND || !(player instanceof ServerPlayerEntity sp) || sp.getServer() == null) return ActionResult.PASS;
        GameState game = GameState.get(sp.getServer());
        PlayerRecord r = game.players.get(sp.getUuid());
        if (game.phase != GameState.Phase.RUNNING || r == null || r.squad == null || !r.inGame()) {
            sp.sendMessage(Text.literal("La porte ne bouge pas.").formatted(Formatting.GRAY), true);
            return ActionResult.SUCCESS;
        }
        Squad squad = game.squads.get(r.squad);
        String squadName = squad == null ? r.squad : squad.name;
        String level = fr.takuma.backrooms.game.Levels.id(world);

        // Level 1 : la porte ne s'ouvre que si un boîtier électrique juste à côté a été réparé.
        if (level.equals(fr.takuma.backrooms.game.Levels.LEVEL1)) {
            if (!poweredNearby(world, pos)) {
                sp.sendMessage(fr.takuma.backrooms.game.Msg.of("La porte est sans courant. Il faut que votre électricien répare le boîtier à côté.", fr.takuma.backrooms.game.Msg.YELLOW), false);
                world.playSound(null, pos, SoundEvents.BLOCK_IRON_DOOR_CLOSE, SoundCategory.BLOCKS, 0.6f, 0.6f);
                return ActionResult.SUCCESS;
            }
            world.playSound(null, pos, SoundEvents.BLOCK_IRON_DOOR_OPEN, SoundCategory.BLOCKS, 1f, 0.5f);
            GameManager.markExited(sp);
            return ActionResult.SUCCESS;
        }

        // Level 0 (ou porte posée par la régie) : il faut la clé complète de son escouade, une seule fois.
        boolean level0 = level.equals(fr.takuma.backrooms.game.Levels.LEVEL0);
        if (!game.unlocked.contains(r.squad)) {
            List<Integer> missing = missingPieces(sp.getInventory(), r.squad);
            if (!missing.isEmpty()) {
                List<String> names = new ArrayList<>();
                missing.forEach(i -> names.add(String.valueOf(i)));
                sp.sendMessage(fr.takuma.backrooms.game.Msg.of("Serrure de l'" + squadName + ". Il vous manque "
                        + (missing.size() == 1 ? "le morceau " : "les morceaux ") + String.join(", ", names) + ".", fr.takuma.backrooms.game.Msg.YELLOW), false);
                world.playSound(null, pos, SoundEvents.BLOCK_IRON_DOOR_CLOSE, SoundCategory.BLOCKS, 0.6f, 0.6f);
                return ActionResult.SUCCESS;
            }
            consumePieces(sp.getInventory(), r.squad);
            game.unlocked.add(r.squad);
            game.markDirty();
            world.playSound(null, pos, SoundEvents.BLOCK_IRON_DOOR_OPEN, SoundCategory.BLOCKS, 1f, 0.5f);
            GameManager.broadcast(sp.getServer(), GameManager.say("L'" + squadName + " a reconstitué sa clé. Sa porte est ouverte.", Formatting.GREEN));
        }
        if (level0) GameManager.toLevel1(sp);
        else GameManager.markExited(sp);
        return ActionResult.SUCCESS;
    }

    private static boolean poweredNearby(World world, BlockPos pos) {
        for (BlockPos p : BlockPos.iterate(pos.add(-3, -1, -3), pos.add(3, 2, 3))) {
            BlockState s = world.getBlockState(p);
            if (s.getBlock() instanceof fr.takuma.backrooms.block.FuseBoxBlock && s.get(fr.takuma.backrooms.block.FuseBoxBlock.POWERED)) return true;
        }
        return false;
    }

    private static List<Integer> missingPieces(PlayerInventory inventory, String squad) {
        boolean[] has = new boolean[KeyPieceItem.PIECES + 1];
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.isOf(ModItems.KEY_PIECE) && squad.equals(KeyPieceItem.squad(stack))) {
                int index = KeyPieceItem.index(stack);
                if (index >= 1 && index <= KeyPieceItem.PIECES) has[index] = true;
            }
        }
        List<Integer> missing = new ArrayList<>();
        for (int i = 1; i <= KeyPieceItem.PIECES; i++) if (!has[i]) missing.add(i);
        return missing;
    }

    private static void consumePieces(PlayerInventory inventory, String squad) {
        boolean[] taken = new boolean[KeyPieceItem.PIECES + 1];
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);
            if (!stack.isOf(ModItems.KEY_PIECE) || !squad.equals(KeyPieceItem.squad(stack))) continue;
            int index = KeyPieceItem.index(stack);
            if (index >= 1 && index <= KeyPieceItem.PIECES && !taken[index]) {
                taken[index] = true;
                stack.decrement(1);
            }
        }
    }
}

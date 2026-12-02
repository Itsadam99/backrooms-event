package fr.takuma.backrooms.block;

import fr.takuma.backrooms.game.GameManager;
import fr.takuma.backrooms.game.GameState;
import fr.takuma.backrooms.game.PlayerRecord;
import fr.takuma.backrooms.game.Role;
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
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/**
 * Boîtier électrique en panne. L'électricien, trousse en main et fusible sur lui, le répare : le boîtier envoie
 * alors du redstone (porte en fer, piston, lampe… à câbler par la régie derrière le mur).
 */
public class FuseBoxBlock extends Block {
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;
    public static final BooleanProperty POWERED = Properties.POWERED;
    /** 0 : boîtier ordinaire. 1 à 3 : boîtier numéroté d'un tableau électrique (énigme du Level 1). */
    public static final net.minecraft.state.property.IntProperty NUMBER = net.minecraft.state.property.IntProperty.of("numero", 0, 3);

    public FuseBoxBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH).with(POWERED, false).with(NUMBER, 0));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED, NUMBER);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;
        if (hand != Hand.MAIN_HAND || !(player instanceof ServerPlayerEntity sp) || sp.getServer() == null) return ActionResult.PASS;
        if (state.get(NUMBER) > 0) {
            // Tableau électrique : l'électricien, trousse en main, répare les boîtiers dans l'ordre du schéma.
            PlayerRecord pr = GameState.get(sp.getServer()).players.get(sp.getUuid());
            if (pr == null || pr.role != Role.ELECTRICIEN || !sp.getMainHandStack().isOf(ModItems.TOOLKIT)) {
                sp.sendMessage(Text.literal("Boîtier " + fr.takuma.backrooms.game.SquadPuzzle.roman(state.get(NUMBER)) + ". Il faut un électricien et son multimètre.").formatted(Formatting.GRAY), true);
                return ActionResult.SUCCESS;
            }
            fr.takuma.backrooms.game.Puzzles.pressFuse(sp, state.get(NUMBER));
            ((net.minecraft.server.world.ServerWorld) world).spawnParticles(fr.takuma.backrooms.ModParticles.SPARK, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 28, 0.25, 0.2, 0.25, 0.0);
            return ActionResult.SUCCESS;
        }
        if (state.get(POWERED)) {
            sp.sendMessage(Text.literal("Le boîtier ronronne. Il marche déjà.").formatted(Formatting.GRAY), true);
            return ActionResult.SUCCESS;
        }
        PlayerRecord r = GameState.get(sp.getServer()).players.get(sp.getUuid());
        if (r == null || r.role != Role.ELECTRICIEN || !sp.getMainHandStack().isOf(ModItems.TOOLKIT)) {
            sp.sendMessage(Text.literal("Il faut un électricien, multimètre en main, pour réparer ce boîtier.").formatted(Formatting.GRAY), true);
            return ActionResult.SUCCESS;
        }
        if (!takeFuse(sp.getInventory())) {
            sp.sendMessage(Text.literal("Il vous manque un fusible.").formatted(Formatting.YELLOW), true);
            return ActionResult.SUCCESS;
        }
        world.setBlockState(pos, state.with(POWERED, true), Block.NOTIFY_ALL);
        world.updateNeighborsAlways(pos, this);
        world.updateNeighborsAlways(pos.offset(state.get(FACING).getOpposite()), this);
        world.playSound(null, pos, SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.BLOCKS, 1f, 1.4f);
        sp.sendMessage(GameManager.say("Le courant revient.", Formatting.YELLOW), true);
        return ActionResult.SUCCESS;
    }

    private static boolean takeFuse(PlayerInventory inventory) {
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.isOf(ModItems.FUSE)) {
                stack.decrement(1);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean emitsRedstonePower(BlockState state) {
        return true;
    }

    @Override
    public int getWeakRedstonePower(BlockState state, BlockView world, BlockPos pos, Direction direction) {
        return state.get(POWERED) ? 15 : 0;
    }

    @Override
    public int getStrongRedstonePower(BlockState state, BlockView world, BlockPos pos, Direction direction) {
        return state.get(POWERED) ? 15 : 0;
    }
}

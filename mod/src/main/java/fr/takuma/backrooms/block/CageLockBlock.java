package fr.takuma.backrooms.block;

import fr.takuma.backrooms.game.GameManager;
import fr.takuma.backrooms.game.GameState;
import fr.takuma.backrooms.game.PlayerRecord;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Le verrou de la cage du Skinwalker, posé par la régie à l'extérieur de la cage. N'importe qui peut l'ouvrir. */
public class CageLockBlock extends Block {
    public CageLockBlock(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;
        if (hand != Hand.MAIN_HAND || !(player instanceof ServerPlayerEntity sp) || sp.getServer() == null) return ActionResult.PASS;
        PlayerRecord r = GameState.get(sp.getServer()).players.get(sp.getUuid());
        if (r != null && !r.inGame()) return ActionResult.PASS;
        int freed = GameManager.openCage(sp, pos);
        world.playSound(null, pos, freed > 0 ? SoundEvents.BLOCK_IRON_TRAPDOOR_OPEN : SoundEvents.BLOCK_CHAIN_HIT, SoundCategory.BLOCKS, 1f, 0.7f);
        if (freed == 0) sp.sendMessage(Text.literal("La cage est vide.").formatted(Formatting.GRAY), true);
        return ActionResult.SUCCESS;
    }
}

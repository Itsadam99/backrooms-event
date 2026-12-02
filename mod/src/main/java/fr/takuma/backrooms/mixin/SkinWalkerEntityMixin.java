package fr.takuma.backrooms.mixin;

import fr.takuma.backrooms.game.GameManager;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dans le mod d'origine, le Skinwalker est invincible. Pour l'event, on peut l'abattre : il a ses propres points
 * de vie (une dizaine de balles d'arme à feu), et seuls les coups des joueurs comptent.
 */
@Mixin(targets = "com.sp.entity.custom.SkinWalkerEntity")
public abstract class SkinWalkerEntityMixin {
    @Unique
    private static final float TAKUMA_MAX_HP = 30f; // deux balles de revolver, cinq de Glock
    @Unique
    private float takuma$hp = TAKUMA_MAX_HP;

    // Nom de production de LivingEntity#damage (le mod tourne toujours en production).
    @Inject(method = "method_5643", at = @At("HEAD"), cancellable = true, remap = false)
    private void takuma$damage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self.getWorld() instanceof ServerWorld world)) return;
        if (!(source.getAttacker() instanceof PlayerEntity player)) return;
        takuma$hp -= amount;
        world.spawnParticles(fr.takuma.backrooms.ModParticles.ASH, self.getX(), self.getBodyY(0.6), self.getZ(), 10, 0.3, 0.4, 0.3, 0.02);
        if (takuma$hp > 0) {
            world.playSound(null, self.getBlockPos(), SoundEvents.ENTITY_PLAYER_HURT, SoundCategory.HOSTILE, 0.8f, 0.4f);
            cir.setReturnValue(true);
            return;
        }
        world.spawnParticles(fr.takuma.backrooms.ModParticles.ASH, self.getX(), self.getBodyY(0.5), self.getZ(), 90, 0.45, 0.9, 0.45, 0.03);
        world.playSound(null, self.getBlockPos(), SoundEvents.ENTITY_SKELETON_DEATH, SoundCategory.HOSTILE, 1.5f, 0.5f);
        if (world.getServer() != null) {
            GameManager.broadcast(world.getServer(), GameManager.say(player.getName().getString() + " a abattu un Skinwalker.", Formatting.GOLD));
        }
        self.discard();
        cir.setReturnValue(true);
    }
}

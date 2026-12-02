package fr.takuma.backrooms.mixin;

import fr.takuma.backrooms.game.Msg;
import fr.takuma.backrooms.item.ModItems;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Le couteau dans le dos : un coup direct au couteau, porté par-derrière la cible, fait double dégâts.
 * On relance les dégâts doublés une seule fois (garde-fou contre la boucle).
 */
@Mixin(LivingEntity.class)
public abstract class KnifeBackstabMixin {
    @Unique
    private static final ThreadLocal<Boolean> TAKUMA_INNER = ThreadLocal.withInitial(() -> false);

    @Inject(method = "damage", at = @At("HEAD"), cancellable = true)
    private void takuma$backstab(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (TAKUMA_INNER.get()) return;
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.getWorld().isClient || !(source.getSource() instanceof PlayerEntity p) || source.getAttacker() != p) return;
        if (!p.getMainHandStack().isOf(ModItems.KNIFE)) return;
        Vec3d facing = Vec3d.fromPolar(0, self.getBodyYaw());
        Vec3d to = p.getPos().subtract(self.getPos());
        Vec3d flat = new Vec3d(to.x, 0, to.z);
        if (flat.lengthSquared() < 1e-4 || facing.dotProduct(flat.normalize()) > -.35) return;
        TAKUMA_INNER.set(true);
        try {
            cir.setReturnValue(self.damage(source, amount * 2));
        } finally {
            TAKUMA_INNER.set(false);
        }
        if (p instanceof ServerPlayerEntity sp) Msg.bar(sp, "§cCoup dans le dos.");
        self.getWorld().playSound(null, self.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, SoundCategory.PLAYERS, 1f, .6f);
    }
}

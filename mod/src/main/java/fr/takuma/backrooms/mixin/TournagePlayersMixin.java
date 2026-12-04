package fr.takuma.backrooms.mixin;

import fr.takuma.backrooms.client.tournage.Tournage;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pendant la cinématique, les joueurs qui attendent sur le plateau ne gâchent pas le plan. */
@Mixin(EntityRenderDispatcher.class)
public class TournagePlayersMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private <E extends Entity> void takuma$hidePlayers(E entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
        if (Tournage.hidesPlayers() && entity instanceof PlayerEntity) cir.setReturnValue(false);
    }
}

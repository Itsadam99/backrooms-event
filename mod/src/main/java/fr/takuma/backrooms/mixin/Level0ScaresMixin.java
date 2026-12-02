package fr.takuma.backrooms.mixin;

import com.sp.world.events.AbstractEvent;
import com.sp.world.events.generic.lights.LightLevelFlicker;
import com.sp.world.events.level0.Level0Music;
import com.sp.world.levels.custom.Level0BackroomsLevel;
import fr.takuma.backrooms.game.Scares;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Pendant une partie, le Level 0 fait plus peur : ses événements arrivent un tiers plus souvent, et un simple
 * grésillement des néons laisse une fois sur deux la place à l'une des musiques du mod.
 */
@Mixin(value = Level0BackroomsLevel.class, remap = false)
public abstract class Level0ScaresMixin {
    @Inject(method = "nextEventDelay", at = @At("RETURN"), cancellable = true)
    private void takuma$sooner(CallbackInfoReturnable<Integer> cir) {
        if (Scares.active()) cir.setReturnValue(Math.round(cir.getReturnValue() * 0.65f));
    }

    @Inject(method = "getRandomEvent", at = @At("RETURN"), cancellable = true)
    private void takuma$scarier(@Coerce Object world, CallbackInfoReturnable<AbstractEvent> cir) {
        if (Scares.active() && cir.getReturnValue() instanceof LightLevelFlicker && ThreadLocalRandom.current().nextBoolean()) {
            cir.setReturnValue(new Level0Music());
        }
    }
}

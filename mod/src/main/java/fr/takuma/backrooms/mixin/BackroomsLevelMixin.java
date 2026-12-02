package fr.takuma.backrooms.mixin;

import com.sp.world.levels.BackroomsLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Le mod d'origine, pensé pour jouer seul ou entre amis, téléporte TOUS les joueurs d'un niveau au suivant
 * dès que l'un d'eux trouve la sortie. Pour l'event, chacun change de niveau quand lui-même la trouve :
 * on ne garde que la transition du joueur qui l'a déclenchée.
 */
@Mixin(value = BackroomsLevel.class, remap = false)
public abstract class BackroomsLevelMixin {
    /** Le joueur d'un PlayerComponent du mod (lu sans dépendre de Cardinal Components à la compilation). */
    @org.spongepowered.asm.mixin.Unique
    private static net.minecraft.entity.player.PlayerEntity takuma$player(Object component) {
        try {
            Class<?> c = Class.forName("com.sp.cca_stuff.PlayerComponent");
            return (net.minecraft.entity.player.PlayerEntity) java.lang.invoke.MethodHandles.publicLookup()
                    .findGetter(c, "player", net.minecraft.entity.player.PlayerEntity.class).invoke(component);
        } catch (Throwable t) {
            return null;
        }
    }

    @Inject(method = "checkForTransition", at = @At("RETURN"), cancellable = true)
    private void takuma$onlyTrigger(@Coerce Object component, @Coerce Object world, CallbackInfoReturnable<List<BackroomsLevel.LevelTransition>> cir) {
        List<BackroomsLevel.LevelTransition> list = cir.getReturnValue();
        if (list == null || list.isEmpty()) return;
        List<BackroomsLevel.LevelTransition> mine = new java.util.ArrayList<>();
        for (BackroomsLevel.LevelTransition t : list) {
            Object who = t.teleport() == null ? null : (Object) t.teleport().playerComponent();
            if (who == component) mine.add(t);
        }
        // Verrous de l'event : la sortie de l'étage reste fermée tant que l'énigme de l'escouade n'est pas résolue.
        if (!mine.isEmpty()) {
            net.minecraft.entity.player.PlayerEntity player = takuma$player(component);
            if (player != null) {
                String reason = fr.takuma.backrooms.game.Puzzles.gate(player, ((BackroomsLevel) (Object) this).getLevelId());
                if (reason != null) {
                    mine.clear();
                    fr.takuma.backrooms.game.Puzzles.pushBack(player, reason);
                }
            }
        }
        cir.setReturnValue(mine);
    }
}

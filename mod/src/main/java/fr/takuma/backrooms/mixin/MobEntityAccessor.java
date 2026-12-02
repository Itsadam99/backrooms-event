package fr.takuma.backrooms.mixin;

import net.minecraft.entity.ai.goal.GoalSelector;
import net.minecraft.entity.mob.MobEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Accès aux IA d'un monstre, pour que le directeur de l'event pilote lui-même le Skinwalker. */
@Mixin(MobEntity.class)
public interface MobEntityAccessor {
    @Accessor("goalSelector")
    GoalSelector takuma$goals();

    @Accessor("targetSelector")
    GoalSelector takuma$targets();
}

package fr.takuma.backrooms.entity;

import fr.takuma.backrooms.TakumaBackrooms;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModEntities {
    public static final EntityType<FigurantEntity> FIGURANT = Registry.register(Registries.ENTITY_TYPE, TakumaBackrooms.id("figurant"),
            FabricEntityTypeBuilder.<FigurantEntity>create(SpawnGroup.MISC, FigurantEntity::new)
                    .dimensions(EntityDimensions.fixed(0.6f, 1.8f)).disableSaving().disableSummon().trackRangeBlocks(64).build());

    private ModEntities() {}

    public static void init() {
        FabricDefaultAttributeRegistry.register(FIGURANT, LivingEntity.createLivingAttributes());
    }
}

package fr.takuma.backrooms;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.particle.DefaultParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

/** Les particules de l'event : étincelles des boîtiers électriques, cendres du Skinwalker. */
public final class ModParticles {
    public static final DefaultParticleType SPARK = Registry.register(Registries.PARTICLE_TYPE, TakumaBackrooms.id("etincelle"), FabricParticleTypes.simple(true));
    public static final DefaultParticleType ASH = Registry.register(Registries.PARTICLE_TYPE, TakumaBackrooms.id("cendre"), FabricParticleTypes.simple(true));

    private ModParticles() {}

    public static void init() {
        // charge la classe (enregistrement)
    }
}

package fr.takuma.backrooms.client.fx;

import fr.takuma.backrooms.ModParticles;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleFactory;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.DefaultParticleType;

/**
 * Les particules moddées.
 * <ul>
 * <li>Étincelle : jaune-blanc, lumineuse même dans le noir, qui tombe, rebondit et s'éteint.</li>
 * <li>Cendre : flocon sombre qui tombe lentement en tournoyant.</li>
 * </ul>
 */
public final class EventParticles {
    private EventParticles() {}

    public static void init() {
        ParticleFactoryRegistry.getInstance().register(ModParticles.SPARK, Spark.Factory::new);
        ParticleFactoryRegistry.getInstance().register(ModParticles.ASH, Ash.Factory::new);
    }

    static final class Spark extends SpriteBillboardParticle {
        private final SpriteProvider sprites;

        Spark(ClientWorld world, double x, double y, double z, double vx, double vy, double vz, SpriteProvider sprites) {
            super(world, x, y, z, vx, vy, vz);
            this.sprites = sprites;
            this.velocityX = vx + (random.nextDouble() - .5) * .18;
            this.velocityY = vy + random.nextDouble() * .16;
            this.velocityZ = vz + (random.nextDouble() - .5) * .18;
            this.gravityStrength = .9f;
            this.velocityMultiplier = .92f;
            this.maxAge = 8 + random.nextInt(10);
            this.scale = .06f + random.nextFloat() * .05f;
            this.collidesWithWorld = true;
            setSpriteForAge(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            if (onGround) velocityY = -velocityY * .4;      // petit rebond au sol
            setSpriteForAge(sprites);
            float k = 1 - (float) age / maxAge;
            setColor(1f, .85f + .15f * k, .45f + .5f * k);
            scale *= .97f;
        }

        @Override
        public int getBrightness(float tint) {
            return 0xF000F0;                                 // lumineuse même dans le noir
        }

        @Override
        public ParticleTextureSheet getType() {
            return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
        }

        record Factory(SpriteProvider sprites) implements ParticleFactory<DefaultParticleType> {
            @Override
            public Particle createParticle(DefaultParticleType type, ClientWorld world, double x, double y, double z, double vx, double vy, double vz) {
                return new Spark(world, x, y, z, vx, vy, vz, sprites);
            }
        }
    }

    static final class Ash extends SpriteBillboardParticle {
        private final float spin;

        Ash(ClientWorld world, double x, double y, double z, double vx, double vy, double vz, SpriteProvider sprites) {
            super(world, x, y, z, vx, vy, vz);
            this.velocityX = vx + (random.nextDouble() - .5) * .06;
            this.velocityY = vy + random.nextDouble() * .04;
            this.velocityZ = vz + (random.nextDouble() - .5) * .06;
            this.gravityStrength = .08f;
            this.velocityMultiplier = .96f;
            this.maxAge = 40 + random.nextInt(40);
            this.scale = .08f + random.nextFloat() * .08f;
            this.spin = (random.nextFloat() - .5f) * .3f;
            float g = .12f + random.nextFloat() * .15f;
            setColor(g, g * .95f, g * .9f);
            setSprite(sprites.getSprite(random));
        }

        @Override
        public void tick() {
            super.tick();
            prevAngle = angle;
            angle += spin;
            velocityX += Math.sin(age * .2) * .002;
            setAlpha(Math.min(1f, (maxAge - age) / 15f));
        }

        @Override
        public ParticleTextureSheet getType() {
            return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
        }

        record Factory(SpriteProvider sprites) implements ParticleFactory<DefaultParticleType> {
            @Override
            public Particle createParticle(DefaultParticleType type, ClientWorld world, double x, double y, double z, double vx, double vy, double vz) {
                return new Ash(world, x, y, z, vx, vy, vz, sprites);
            }
        }
    }
}

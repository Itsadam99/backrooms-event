package fr.takuma.backrooms.client.tournage;

import fr.takuma.backrooms.TakumaBackrooms;
import fr.takuma.backrooms.entity.FigurantEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/**
 * Les figurants, dessinés comme des joueurs avec leur skin. Chaque pose est une fonction du temps (gestes, respiration,
 * marche) ; on passe de l'une à l'autre en fondu, et la tête se tourne, en douceur, vers ce que le figurant regarde.
 */
public class FigurantRenderer extends LivingEntityRenderer<FigurantEntity, FigurantRenderer.Model> {
    public FigurantRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new Model(ctx), 0.5f);
        addFeature(new HeldItemFeatureRenderer<>(this, ctx.getHeldItemRenderer()));
    }

    @Override
    public Identifier getTexture(FigurantEntity e) {
        return TakumaBackrooms.id("textures/entity/figurant/" + e.skin + ".png");
    }

    @Override
    protected boolean hasLabel(FigurantEntity e) {
        return false;
    }

    @Override
    public void render(FigurantEntity e, float yaw, float tickDelta, MatrixStack m, VertexConsumerProvider buffers, int light) {
        if (e.hidden) return;
        m.push();
        float w = fade(e);
        m.translate(0, -MathHelper.lerp(w, lower(e.prevPose), lower(e.pose)), 0);
        super.render(e, yaw, tickDelta, m, buffers, light);
        m.pop();
    }

    /** De combien le figurant descend (assis sur une chaise, par terre, accroupi). */
    static float lower(String pose) {
        return switch (pose) {
            case "sit", "sit_monitor" -> 0.22f;
            case "sit_ground", "laugh_ground" -> 0.66f;
            case "crouch" -> 0.13f;
            default -> 0f;
        };
    }

    /** Durée du fondu vers une pose : un clap claque, un sursaut est vif, le reste se fait en douceur. */
    static float fadeTime(String pose) {
        return switch (pose) {
            case "clap" -> 0.06f;
            case "recoil", "jump" -> 0.12f;
            case "arms_up", "chest_beat" -> 0.18f;
            case "sit_ground", "laugh_ground" -> 0.35f;
            default -> 0.3f;
        };
    }

    static float fade(FigurantEntity e) {
        if (e.poseSince == 0) return 1;
        float u = MathHelper.clamp((System.nanoTime() - e.poseSince) / 1e9f / fadeTime(e.pose), 0, 1);
        return u * u * (3 - 2 * u);
    }

    // Angles d'une pose (radians) ; CROUCH de 0 à 1 (le corps penché de l'accroupi).
    static final int HP = 0, HY = 1, HR = 2, BP = 3, BY = 4, RAP = 5, RAY = 6, RAR = 7, LAP = 8, LAY = 9, LAR = 10,
            RLP = 11, RLY = 12, RLR = 13, LLP = 14, LLY = 15, LLR = 16, CROUCH = 17, N = 18;

    /** Poses où les bras sont libres de balancer en marchant (les autres gardent leur geste : clap, perche, signe...). */
    static boolean free(String pose) {
        return switch (pose) {
            case "stand", "walk", "hands_hips", "laugh" -> true;
            default -> false;
        };
    }

    /** Poses où l'on ne marche pas (assis, par terre, en l'air, accroupi) : pas de pas superposés. */
    static boolean grounded(String pose) {
        return switch (pose) {
            case "sit", "sit_monitor", "sit_ground", "laugh_ground", "jump", "crouch" -> false;
            default -> true;
        };
    }

    /** La pose à l'instant t (secondes). */
    static void pose(String pose, float t, float[] v) {
        java.util.Arrays.fill(v, 0);
        float breathe = MathHelper.sin(t * 1.3f);
        v[RAR] = 0.06f + 0.03f * breathe;
        v[LAR] = -0.06f - 0.03f * breathe;
        v[RAP] = 0.04f * MathHelper.sin(t * 0.9f);
        v[LAP] = -0.04f * MathHelper.sin(t * 0.9f);
        v[HP] = 0.02f * breathe;
        switch (pose) {
            case "walk" -> v[HP] = 0.03f;
            case "crouch" -> {
                v[CROUCH] = 1;
                v[RAP] = -0.45f + 0.05f * breathe;
                v[LAP] = -0.4f;
                v[HP] = -0.15f;
            }
            case "sit", "sit_monitor" -> {
                v[RLP] = -1.41f; v[RLY] = 0.31f; v[RLR] = 0.08f;
                v[LLP] = -1.41f; v[LLY] = -0.31f; v[LLR] = -0.08f;
                v[RAP] = -0.62f; v[LAP] = -0.58f;
                if (pose.equals("sit_monitor")) {
                    v[HP] = 0.25f;
                    v[RAP] = -0.9f + 0.1f * MathHelper.sin(t * 2.1f);
                    v[RAY] = -0.3f;
                }
            }
            case "sit_ground" -> {
                v[RLP] = -1.45f; v[RLY] = 0.2f; v[LLP] = -1.35f; v[LLY] = -0.25f;
                v[BP] = -0.25f;
                v[RAP] = 0.75f; v[RAR] = 0.35f; v[LAP] = 0.75f; v[LAR] = -0.35f;
                v[HP] = -0.1f;
            }
            case "laugh_ground" -> {
                v[RLP] = -1.45f; v[RLY] = 0.2f; v[LLP] = -1.35f; v[LLY] = -0.25f;
                v[BP] = -0.3f + 0.04f * MathHelper.sin(t * 18f);
                v[RAP] = -0.6f; v[RAY] = -0.5f; v[LAP] = 0.75f; v[LAR] = -0.35f;
                v[HP] = -0.3f + 0.07f * MathHelper.sin(t * 18f);
            }
            case "arms_up" -> {
                float sh = MathHelper.sin(t * 9f) * 0.15f;
                v[RAP] = -2.8f + sh; v[LAP] = -2.8f - sh;
                v[RAR] = 0.35f; v[LAR] = -0.35f;
                v[HP] = -0.3f;
                v[RLR] = 0.1f; v[LLR] = -0.1f;
            }
            case "chest_beat" -> {
                float b = MathHelper.sin(t * 14f) * 0.38f;
                v[RAP] = -1.15f + b; v[RAY] = -0.55f;
                v[LAP] = -1.15f - b; v[LAY] = 0.55f;
                v[HP] = -0.4f + 0.06f * MathHelper.sin(t * 7f);
                v[RLR] = 0.14f; v[LLR] = -0.14f;
                v[BP] = -0.08f;
            }
            case "jump" -> {
                v[RAP] = -2.2f; v[LAP] = -2.0f; v[RAR] = 0.5f; v[LAR] = -0.5f;
                v[RLP] = -0.9f; v[LLP] = -0.5f;
                v[HP] = 0.2f;
            }
            case "recoil" -> {
                v[RAP] = -1.8f; v[LAP] = -1.6f; v[RAR] = 0.2f; v[LAR] = -0.2f;
                v[HP] = -0.35f; v[BP] = -0.12f;
            }
            case "clap_ready" -> {
                v[RAP] = -1.45f; v[RAY] = -0.2f;
                v[LAP] = -1.25f; v[LAY] = 0.15f;
            }
            case "clap" -> {
                v[RAP] = -0.95f; v[RAY] = -0.2f;
                v[LAP] = -1.25f; v[LAY] = 0.15f;
            }
            case "talk" -> {
                v[RAP] = -0.55f + 0.28f * MathHelper.sin(t * 3.1f);
                v[RAY] = -0.15f * MathHelper.sin(t * 1.7f);
                v[LAP] = -0.3f + 0.22f * MathHelper.sin(t * 2.3f + 1);
                v[LAY] = 0.1f;
                v[HP] = 0.07f * MathHelper.sin(t * 4.2f);
                v[HY] = 0.08f * MathHelper.sin(t * 1.3f);
            }
            case "wave" -> {
                v[RAP] = -1.55f + 0.38f * MathHelper.sin(t * 6f);
                v[RAR] = 0.25f;
                v[LAP] = -0.25f;
                v[HP] = 0.05f * MathHelper.sin(t * 6f);
            }
            case "push" -> {
                float p = 0.22f * MathHelper.sin(t * 5f);
                v[RAP] = -1.4f + p; v[RAY] = -0.25f;
                v[LAP] = -1.4f + p; v[LAY] = 0.25f;
                v[HP] = 0.05f;
            }
            case "point" -> {
                v[RAP] = -1.55f; v[RAY] = -0.1f;
                v[LAP] = 0.05f;
            }
            case "reach" -> {
                v[RAP] = -1.6f; v[LAP] = -1.5f;
                v[RAY] = -0.1f; v[LAY] = 0.1f;
                v[BP] = 0.12f; v[HP] = 0.2f;
            }
            case "boom" -> {
                float s = 0.03f * MathHelper.sin(t * 1.1f);
                v[RAP] = -2.7f + s; v[LAP] = -2.6f + s;
                v[RAR] = -0.1f; v[LAR] = 0.1f;
                v[HP] = -0.15f;
            }
            case "cross_arms" -> {
                v[RAP] = -0.95f; v[RAY] = -0.75f;
                v[LAP] = -0.85f; v[LAY] = 0.72f;
            }
            case "drink" -> {
                float s = MathHelper.sin(t * 0.8f);
                v[RAP] = -1.55f - 0.4f * Math.max(0, s); v[RAY] = -0.45f;
                v[HP] = -0.15f * Math.max(0, s);
                v[LAP] = -0.1f;
            }
            case "carry" -> {
                v[RAP] = -0.95f; v[RAY] = -0.25f;
                v[LAP] = -0.95f; v[LAY] = 0.25f;
            }
            case "hands_hips" -> {
                v[RAR] = 0.65f; v[LAR] = -0.65f;
                v[RAP] = -0.15f; v[LAP] = -0.15f;
            }
            case "laugh" -> {
                v[HP] = -0.28f + 0.07f * MathHelper.sin(t * 18f);
                v[RAP] = -0.65f; v[RAY] = -0.5f;
                v[LAP] = -0.65f; v[LAY] = 0.5f;
                v[BP] = -0.05f + 0.03f * MathHelper.sin(t * 18f);
            }
            case "thumbs" -> {
                v[RAP] = -1.35f; v[RAR] = 0.15f;
                v[HP] = 0.06f * MathHelper.sin(t * 5f);
            }
            case "write" -> {
                v[RAP] = -0.95f + 0.05f * MathHelper.sin(t * 9f); v[RAY] = -0.3f;
                v[LAP] = -1.05f; v[LAY] = 0.35f;
                v[HP] = 0.45f;
            }
            default -> { }
        }
    }

    /** Le modèle du joueur, posé par la pose du tournage (en fondu) et le regard du figurant. */
    public static class Model extends PlayerEntityModel<FigurantEntity> {
        private final float[] a = new float[N], b = new float[N];

        Model(EntityRendererFactory.Context ctx) {
            super(ctx.getPart(EntityModelLayers.PLAYER), false);
        }

        @Override
        public void setAngles(FigurantEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            sneaking = false;
            riding = false;
            super.setAngles(e, 0, 0, age, 0, 0);
            float t = age / 20f, w = fade(e);
            pose(e.prevPose, t, a);
            pose(e.pose, t, b);
            for (int i = 0; i < N; i++) a[i] = MathHelper.lerp(w, a[i], b[i]);
            // La marche : les pas suivent la distance parcourue, leur ampleur suit la vitesse. Ainsi un figurant qui
            // se déplace marche toujours (même en parlant ou en faisant signe), et ne glisse jamais.
            float m = grounded(e.pose) ? MathHelper.clamp(e.speed / 1.1f, 0, 1) : 0;
            if ("walk".equals(e.pose) || "carry".equals(e.pose)) m = Math.max(m, 0.15f * MathHelper.clamp(e.speed * 4, 0, 1));
            if (m > 0.01f) {
                float ph = (float) (e.walkDist * 2.7);
                float leg = 0.8f * m * MathHelper.cos(ph), arm = 0.55f * m * MathHelper.cos(ph);
                a[RLP] = MathHelper.lerp(m, a[RLP], leg);
                a[LLP] = MathHelper.lerp(m, a[LLP], -leg);
                if (free(e.pose)) {
                    a[RAP] = MathHelper.lerp(m, a[RAP], -arm);
                    a[LAP] = MathHelper.lerp(m, a[LAP], arm);
                }
                a[HP] += 0.03f * m * MathHelper.sin(2 * ph);
            }

            // Le regard : la tête se tourne vers la cible, sans dépasser ce qu'un cou permet, et sans à-coups.
            long now = System.nanoTime();
            float dt = e.lastFrame == 0 ? 1 : MathHelper.clamp((now - e.lastFrame) / 1e9f, 0, 0.2f);
            e.lastFrame = now;
            float wantYaw = 0, wantPitch = 0;
            if (e.looking) {
                double dx = e.lookX - e.getX(), dz = e.lookZ - e.getZ(), dy = e.lookY - (e.getY() + 1.55 - FigurantRenderer.lower(e.pose));
                float yawTo = (float) (MathHelper.atan2(dz, dx) * 180 / Math.PI) - 90;
                wantYaw = MathHelper.clamp(MathHelper.wrapDegrees(yawTo - e.bodyYaw), -70, 70);
                wantPitch = MathHelper.clamp((float) (-MathHelper.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180 / Math.PI), -40, 40);
            }
            float k = 1 - (float) Math.exp(-dt * 7);
            e.headYawRel += (wantYaw - e.headYawRel) * k;
            e.headPitchRel += (wantPitch - e.headPitchRel) * k;

            head.pitch = a[HP] + e.headPitchRel * MathHelper.RADIANS_PER_DEGREE;
            head.yaw = a[HY] + e.headYawRel * MathHelper.RADIANS_PER_DEGREE;
            head.roll = a[HR];
            body.pitch = a[BP];
            body.yaw = a[BY];
            rightArm.pitch = a[RAP]; rightArm.yaw = a[RAY]; rightArm.roll = a[RAR];
            leftArm.pitch = a[LAP]; leftArm.yaw = a[LAY]; leftArm.roll = a[LAR];
            rightLeg.pitch = a[RLP]; rightLeg.yaw = a[RLY]; rightLeg.roll = a[RLR];
            leftLeg.pitch = a[LLP]; leftLeg.yaw = a[LLY]; leftLeg.roll = a[LLR];
            // L'accroupi, comme un joueur qui se baisse : buste penché, pivots déplacés (en fondu aussi).
            float c = a[CROUCH];
            body.pitch += 0.5f * c;
            rightArm.pitch += 0.4f * c;
            leftArm.pitch += 0.4f * c;
            rightLeg.pivotZ = leftLeg.pivotZ = 0.1f + 3.9f * c;
            rightLeg.pivotY = leftLeg.pivotY = 12.0f + 0.2f * c;
            head.pivotY = 4.2f * c;
            body.pivotY = 3.2f * c;
            rightArm.pivotY = leftArm.pivotY = 2.0f + 3.2f * c;

            leftSleeve.copyTransform(leftArm);
            rightSleeve.copyTransform(rightArm);
            leftPants.copyTransform(leftLeg);
            rightPants.copyTransform(rightLeg);
            jacket.copyTransform(body);
            hat.copyTransform(head);
        }
    }
}

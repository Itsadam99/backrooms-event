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

/** Les figurants, dessinés comme des joueurs, avec leur skin et leur pose de la cinématique. */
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
        float lower = switch (e.pose) {
            case "sit" -> 0.5f;
            case "crouch" -> 0.3f;
            default -> 0f;
        };
        m.translate(0, -lower, 0);
        super.render(e, yaw, tickDelta, m, buffers, light);
        m.pop();
    }

    /** Le modèle du joueur, avec les poses du tournage par-dessus l'animation normale. */
    public static class Model extends PlayerEntityModel<FigurantEntity> {
        Model(EntityRendererFactory.Context ctx) {
            super(ctx.getPart(EntityModelLayers.PLAYER), false);
        }

        @Override
        public void setAngles(FigurantEntity e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
            sneaking = "crouch".equals(e.pose);
            riding = "sit".equals(e.pose);
            super.setAngles(e, limbAngle, limbDistance, age, 0, 0);
            float swing = MathHelper.cos(age * 0.62f);
            switch (e.pose) {
                case "walk" -> {
                    rightArm.pitch = swing * 0.7f;
                    leftArm.pitch = -swing * 0.7f;
                    rightLeg.pitch = -swing * 0.9f;
                    leftLeg.pitch = swing * 0.9f;
                }
                case "arms_up" -> {
                    rightArm.pitch = -2.8f + MathHelper.sin(age * 0.9f) * 0.15f;
                    leftArm.pitch = -2.8f - MathHelper.sin(age * 0.9f) * 0.15f;
                    rightArm.roll = 0.35f;
                    leftArm.roll = -0.35f;
                    head.pitch = -0.25f;
                }
                case "recoil" -> {
                    rightArm.pitch = -1.8f;
                    leftArm.pitch = -1.6f;
                    rightArm.roll = 0.2f;
                    leftArm.roll = -0.2f;
                    head.pitch = -0.35f;
                }
                case "clap_ready" -> {
                    rightArm.pitch = -1.45f;
                    leftArm.pitch = -1.25f;
                    rightArm.yaw = -0.2f;
                }
                case "clap" -> {
                    rightArm.pitch = -0.95f;
                    leftArm.pitch = -1.25f;
                }
                case "talk" -> rightArm.pitch = -0.6f + MathHelper.sin(age * 0.35f) * 0.25f;
                case "wave" -> {
                    rightArm.pitch = -1.7f + MathHelper.sin(age * 0.45f) * 0.45f;
                    rightArm.roll = 0.35f;
                }
                case "reach" -> {
                    rightArm.pitch = -1.55f;
                    leftArm.pitch = -1.45f;
                }
                case "boom" -> {
                    rightArm.pitch = -2.7f;
                    leftArm.pitch = -2.6f;
                    rightArm.roll = -0.1f;
                    leftArm.roll = 0.1f;
                }
                default -> {
                    rightArm.pitch = MathHelper.sin(age * 0.067f) * 0.05f;
                    leftArm.pitch = -MathHelper.sin(age * 0.067f) * 0.05f;
                }
            }
            leftSleeve.copyTransform(leftArm);
            rightSleeve.copyTransform(rightArm);
            leftPants.copyTransform(leftLeg);
            rightPants.copyTransform(rightLeg);
            jacket.copyTransform(body);
            hat.copyTransform(head);
        }
    }
}

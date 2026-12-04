package fr.takuma.backrooms.client.tournage;

import fr.takuma.backrooms.TakumaBackrooms;
import fr.takuma.backrooms.tournage.Plateau;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.block.BlockModelRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedModelManager;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Le décor 3D du plateau (conteneurs, voitures, camion, fauteuils, projecteurs...) : des modèles du mod, chargés au
 * démarrage et dessinés à leur place, agrandis, dans le monde du plateau. Le serveur ne les connaît pas ; il pose
 * seulement des barrières invisibles dedans pour qu'on ne les traverse pas.
 */
public final class DecoRenderer {
    private DecoRenderer() {}

    static Identifier id(String model) {
        return TakumaBackrooms.id("deco/" + model);
    }

    public static void init() {
        Set<Identifier> ids = new LinkedHashSet<>();
        for (Plateau.Prop p : Plateau.get().props) ids.add(id(p.model()));
        ModelLoadingPlugin.register(ctx -> ctx.addModels(ids));
        WorldRenderEvents.AFTER_ENTITIES.register(DecoRenderer::render);
    }

    private static void render(WorldRenderContext ctx) {
        ClientWorld w = ctx.world();
        if (w == null || !w.getRegistryKey().getValue().toString().equals(Plateau.WORLD)) return;
        VertexConsumerProvider buffers = ctx.consumers();
        if (buffers == null) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        BakedModelManager models = mc.getBakedModelManager();
        BlockModelRenderer renderer = mc.getBlockRenderManager().getModelRenderer();
        VertexConsumer vc = buffers.getBuffer(TexturedRenderLayers.getEntityCutout());
        MatrixStack m = ctx.matrixStack();
        Vec3d cam = ctx.camera().getPos();
        Plateau p = Plateau.get();
        for (Plateau.Prop d : p.props) {
            double x = p.origin[0] + d.x(), y = p.origin[1] + d.y(), z = p.origin[2] + d.z();
            float r = d.radius();
            if (ctx.frustum() != null && !ctx.frustum().isVisible(new Box(x - r, y, z - r, x + r, y + d.height(), z + r))) continue;
            BakedModel model = models.getModel(id(d.model()));
            if (model == null || model == models.getMissingModel()) continue;
            int light = d.bright() ? LightmapTextureManager.MAX_LIGHT_COORDINATE
                    : WorldRenderer.getLightmapCoordinates(w, BlockPos.ofFloored(x, y + d.height() + 0.3, z));
            m.push();
            m.translate(x - cam.x, y - cam.y, z - cam.z);
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180 - d.yaw()));
            m.scale(d.scale(), d.scale(), d.scale());
            m.translate(-0.5, 0, -0.5);
            renderer.render(m.peek(), vc, null, model, 1f, 1f, 1f, light, OverlayTexture.DEFAULT_UV);
            m.pop();
        }
    }
}

package fr.takuma.backrooms.client;

import fr.takuma.backrooms.client.hud.Hud;
import fr.takuma.backrooms.client.hud.ModsScreen;
import fr.takuma.backrooms.client.hud.Zoom;
import fr.takuma.backrooms.item.KeyPieceItem;
import fr.takuma.backrooms.item.ModItems;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class TakumaBackroomsClient implements ClientModInitializer {
    private static KeyBinding modsKey;

    @Override
    public void onInitializeClient() {
        // Le morceau de clé prend la couleur de son escouade (calque 1 du modèle).
        ColorProviderRegistry.ITEM.register((stack, tintIndex) -> tintIndex == 1 ? KeyPieceItem.color(stack).getFireworkColor() : -1, ModItems.KEY_PIECE);

        // Chaque morceau de clé a sa propre forme (anneau, tige, dents, panneton, garde).
        net.minecraft.client.item.ModelPredicateProviderRegistry.register(ModItems.KEY_PIECE, fr.takuma.backrooms.TakumaBackrooms.id("index"),
                (stack, world, entity, seed) -> KeyPieceItem.index(stack) / 10f);
        fr.takuma.backrooms.item.PhoneItem.opener = stack -> net.minecraft.client.MinecraftClient.getInstance().setScreen(new fr.takuma.backrooms.client.screen.PhoneScreen(stack));
        FilmDirector.init();
        fr.takuma.backrooms.client.fx.ToolFx.init();
        fr.takuma.backrooms.client.fx.EventParticles.init();
        fr.takuma.backrooms.item.AlmondWaterItem.onDrink = fr.takuma.backrooms.client.fx.ToolFx::almond;
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(fr.takuma.backrooms.net.Net.ROLE, (client, handler, buf, sender) -> {
            int r = buf.readVarInt();
            fr.takuma.backrooms.game.Role role = r < 0 ? null : fr.takuma.backrooms.game.Role.values()[r];
            client.execute(() -> fr.takuma.backrooms.item.RoleToolItem.clientRole = role);
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(fr.takuma.backrooms.net.Net.RADIO, (client, handler, buf, sender) -> {
            String from = buf.readString();
            net.minecraft.text.Text msg = buf.readText();
            net.minecraft.util.math.BlockPos target = buf.readBoolean() ? buf.readBlockPos() : null;
            client.execute(() -> fr.takuma.backrooms.client.fx.ToolFx.radio(from, msg, target));
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(fr.takuma.backrooms.net.Net.JOURNAL, (client, handler, buf, sender) -> {
            String title = buf.readString();
            int n = buf.readVarInt();
            java.util.List<net.minecraft.text.Text> lines = new java.util.ArrayList<>();
            for (int i = 0; i < n; i++) lines.add(buf.readText());
            client.execute(() -> client.setScreen(new fr.takuma.backrooms.client.screen.JournalScreen(title, lines)));
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(fr.takuma.backrooms.net.Net.KEY, (client, handler, buf, sender) -> {
            String color = buf.readString();
            client.execute(() -> fr.takuma.backrooms.client.fx.ToolFx.key(color));
        });
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(fr.takuma.backrooms.entity.ModEntities.FIGURANT, fr.takuma.backrooms.client.tournage.FigurantRenderer::new);
        fr.takuma.backrooms.client.tournage.DecoRenderer.init();
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(fr.takuma.backrooms.net.Net.INTRO, (client, handler, buf, sender) -> {
            boolean test = buf.readBoolean();
            client.execute(() -> fr.takuma.backrooms.client.tournage.Tournage.start(test));
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(fr.takuma.backrooms.net.Net.PANEL, (client, handler, buf, sender) -> {
            int entered = buf.readVarInt(), status = buf.readVarInt();
            client.execute(() -> {
                if (client.currentScreen instanceof fr.takuma.backrooms.client.screen.SymbolPanelScreen s) s.update(entered, status);
                else if (status == fr.takuma.backrooms.net.Net.PANEL_TYPING) client.setScreen(new fr.takuma.backrooms.client.screen.SymbolPanelScreen(entered, status));
            });
        });
        Hud.load();
        net.fabricmc.fabric.api.resource.ResourceManagerHelper.get(net.minecraft.resource.ResourceType.CLIENT_RESOURCES).registerReloadListener(
                new net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener() {
                    @Override
                    public net.minecraft.util.Identifier getFabricId() {
                        return fr.takuma.backrooms.TakumaBackrooms.id("menu_gfx");
                    }

                    @Override
                    public void reload(net.minecraft.resource.ResourceManager manager) {
                        fr.takuma.backrooms.client.screen.Gfx.onResourceReload();
                    }
                });
        HudRenderCallback.EVENT.register(Hud::render);
        modsKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.takuma-backrooms.mods", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "key.categories.takuma-backrooms"));
        Zoom.key = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.takuma-backrooms.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, "key.categories.takuma-backrooms"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            LobbyLook.tick(client);
            fr.takuma.backrooms.client.tournage.Tournage.tick(client);
            while (modsKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new ModsScreen(null));
            }
        });
    }
}

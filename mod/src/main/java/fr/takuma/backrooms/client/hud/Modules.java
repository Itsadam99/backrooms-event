package fr.takuma.backrooms.client.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.texture.Sprite;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffectUtil;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Les modules HUD proposés, ceux que Takuma utilise sur Lunar. */
final class Modules {
    private Modules() {}

    static List<HudModule> all() {
        List<HudModule> list = new ArrayList<>();
        list.add(new Fps());
        list.add(new Ping());
        list.add(new Armor());
        list.add(new Effects());
        list.add(new ItemCount());
        list.add(new Coords());
        return list;
    }

    static final class Fps extends HudModule {
        Fps() { super("fps", "FPS", "Images par seconde.", true, 0.008f, 0.012f); }

        @Override
        public void render(DrawContext c, MinecraftClient client, int x, int y, boolean preview) {
            textBox(c, client, x, y, client.getCurrentFps() + " FPS", 0xFFFFFFFF);
        }
    }

    static final class Ping extends HudModule {
        Ping() { super("ping", "Ping", "Votre latence avec le serveur.", true, 0.008f, 0.045f); }

        @Override
        public boolean available(MinecraftClient client) {
            return client.getNetworkHandler() != null && !client.isInSingleplayer();
        }

        @Override
        public void render(DrawContext c, MinecraftClient client, int x, int y, boolean preview) {
            int ms = 24;
            if (client.player != null && client.getNetworkHandler() != null) {
                PlayerListEntry e = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
                if (e != null) ms = e.getLatency();
            }
            int color = ms < 80 ? 0xFF7CFC7C : ms < 160 ? 0xFFFFD75E : 0xFFFF6B6B;
            textBox(c, client, x, y, ms + " ms", color);
        }
    }

    static final class Coords extends HudModule {
        Coords() { super("coords", "Coordonnées", "Votre position X Y Z. Bloquée pendant l'event si le serveur le décide.", false, 0.008f, 0.078f); }

        @Override
        public boolean available(MinecraftClient client) {
            // Le serveur bloque les coordonnées comme pour F3 (règle reducedDebugInfo).
            return client.player == null || !client.player.hasReducedDebugInfo();
        }

        @Override
        public void render(DrawContext c, MinecraftClient client, int x, int y, boolean preview) {
            BlockPos p = client.player == null ? new BlockPos(128, 64, -42) : client.player.getBlockPos();
            Direction d = client.player == null ? Direction.NORTH : client.player.getHorizontalFacing();
            String dir = switch (d) { case NORTH -> "N"; case SOUTH -> "S"; case EAST -> "E"; default -> "O"; };
            textBox(c, client, x, y, p.getX() + " " + p.getY() + " " + p.getZ() + "  " + dir, 0xFFFFFFFF);
        }
    }

    /** Armures portées et objet en main, avec leur durabilité. */
    static final class Armor extends HudModule {
        private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};

        Armor() { super("armor", "Armures", "Vos armures et l'objet en main, avec leur durabilité.", true, 0.008f, 0.62f); }

        @Override
        public void render(DrawContext c, MinecraftClient client, int x, int y, boolean preview) {
            List<ItemStack> stacks = new ArrayList<>();
            if (client.player != null) for (EquipmentSlot s : SLOTS) {
                ItemStack st = client.player.getEquippedStack(s);
                if (!st.isEmpty()) stacks.add(st);
            }
            if (stacks.isEmpty() && preview) {
                stacks.add(new ItemStack(Items.IRON_HELMET));
                stacks.add(new ItemStack(Items.IRON_CHESTPLATE));
                stacks.add(new ItemStack(Items.IRON_SWORD));
            }
            int w = 0, line = 0;
            for (ItemStack st : stacks) {
                int ly = y + line * 17;
                c.drawItem(st, x, ly);
                String info = st.isDamageable() ? String.valueOf(st.getMaxDamage() - st.getDamage()) : (st.getCount() > 1 ? String.valueOf(st.getCount()) : "");
                int color = 0xFFFFFFFF;
                if (st.isDamageable()) {
                    float left = 1f - st.getDamage() / (float) st.getMaxDamage();
                    color = left > 0.5f ? 0xFF9CFF9C : left > 0.2f ? 0xFFFFD75E : 0xFFFF6B6B;
                }
                c.drawText(client.textRenderer, info, x + 19, ly + 5, color, true);
                w = Math.max(w, 19 + client.textRenderer.getWidth(info));
                line++;
            }
            lastW = Math.max(w, 18);
            lastH = Math.max(line * 17, 16);
        }
    }

    /** Effets actifs : icône, nom, niveau et temps restant. */
    static final class Effects extends HudModule {
        Effects() { super("effects", "Effets", "Vos effets actifs et leur temps restant.", true, 0.80f, 0.30f); }

        @Override
        public void render(DrawContext c, MinecraftClient client, int x, int y, boolean preview) {
            Collection<StatusEffectInstance> effects = client.player == null ? List.of() : client.player.getStatusEffects();
            if (effects.isEmpty() && preview) effects = List.of(new StatusEffectInstance(StatusEffects.SPEED, 2400, 1), new StatusEffectInstance(StatusEffects.NIGHT_VISION, 600));
            int w = 0, line = 0;
            for (StatusEffectInstance e : effects) {
                if (!e.shouldShowIcon()) continue;
                int ly = y + line * 20;
                Sprite sprite = client.getStatusEffectSpriteManager().getSprite(e.getEffectType());
                c.drawSprite(x, ly, 0, 18, 18, sprite);
                String name = e.getEffectType().getName().getString() + (e.getAmplifier() > 0 ? " " + roman(e.getAmplifier() + 1) : "");
                Text time = StatusEffectUtil.getDurationText(e, 1.0f);
                c.drawText(client.textRenderer, name, x + 21, ly + 1, 0xFFFFFFFF, true);
                c.drawText(client.textRenderer, time, x + 21, ly + 10, 0xFFB8B8B8, true);
                w = Math.max(w, 21 + Math.max(client.textRenderer.getWidth(name), client.textRenderer.getWidth(time)));
                line++;
            }
            lastW = Math.max(w, 18);
            lastH = Math.max(line * 20, 18);
        }

        private static String roman(int n) {
            return switch (n) { case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; case 5 -> "V"; default -> String.valueOf(n); };
        }
    }

    /** Combien de l'objet en main il y a en tout dans l'inventaire. */
    static final class ItemCount extends HudModule {
        ItemCount() { super("itemcount", "Compteur d'items", "Le total de l'objet en main, dans tout l'inventaire.", true, 0.53f, 0.83f); }

        @Override
        public void render(DrawContext c, MinecraftClient client, int x, int y, boolean preview) {
            ItemStack held = client.player == null ? ItemStack.EMPTY : client.player.getMainHandStack();
            int total;
            if (held.isEmpty()) {
                if (!preview) { lastW = lastH = 0; return; }
                held = new ItemStack(Items.TORCH);
                total = 47;
            } else {
                total = 0;
                var inv = client.player.getInventory();
                for (int i = 0; i < inv.size(); i++) if (ItemStack.canCombine(inv.getStack(i), held) || inv.getStack(i).isOf(held.getItem())) total += inv.getStack(i).getCount();
            }
            if (total <= 1 && !preview) { lastW = lastH = 0; return; }
            String s = "×" + total;
            int w = 18 + client.textRenderer.getWidth(s) + 6;
            box(c, x, y, w, 18);
            c.drawItem(held, x + 1, y + 1);
            c.drawText(client.textRenderer, s, x + 19, y + 5, 0xFFFFFFFF, true);
            lastW = w;
            lastH = 18;
        }
    }

    static int clamp(int v, int lo, int hi) {
        return MathHelper.clamp(v, lo, Math.max(lo, hi));
    }
}

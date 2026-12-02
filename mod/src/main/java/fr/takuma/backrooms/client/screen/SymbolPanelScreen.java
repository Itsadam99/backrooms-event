package fr.takuma.backrooms.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.takuma.backrooms.TakumaBackrooms;
import fr.takuma.backrooms.block.HiddenSymbolBlock;
import fr.takuma.backrooms.net.Net;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

/**
 * Le panneau à symboles : un vieux clavier de porte en métal, seize touches gravées, et un petit écran qui compte
 * les symboles entrés. Il faut entrer les quatre symboles de l'escouade dans l'ordre.
 */
public class SymbolPanelScreen extends Screen {
    private static final Identifier GLYPHS = TakumaBackrooms.id("textures/gui/symboles.png");
    private static final int KEY = 34, GAP = 6, PAD = 14;
    private static final int W = PAD * 2 + KEY * 4 + GAP * 3, H = 58 + KEY * 4 + GAP * 3 + PAD + 16;

    private int entered;
    private int status;
    private long statusAt;
    private int pressed = -1;
    private long pressedAt;

    public SymbolPanelScreen(int entered, int status) {
        super(Text.literal("Panneau à symboles"));
        update(entered, status);
    }

    /** Nouvelles du serveur : symboles entrés, code bon ou faux. */
    public void update(int entered, int status) {
        this.entered = entered;
        this.status = status;
        this.statusAt = Util.getMeasuringTimeMs();
    }

    private int left() {
        return width / 2 - W / 2;
    }

    private int top() {
        return height / 2 - H / 2;
    }

    private int keyAt(double mx, double my) {
        int x0 = left() + PAD, y0 = top() + 58;
        for (int i = 0; i < 16; i++) {
            int kx = x0 + (i % 4) * (KEY + GAP), ky = y0 + (i / 4) * (KEY + GAP);
            if (mx >= kx && mx < kx + KEY && my >= ky && my < ky + KEY) return i;
        }
        return -1;
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        c.fill(0, 0, width, height, 0x99000000);
        long now = Util.getMeasuringTimeMs();
        int x = left(), y = top();
        // Plaque de métal, vis aux coins.
        Ui.round(c, x - 3, y - 3, W + 6, H + 6, 9f, 0xFF1C1B19);
        Ui.round(c, x, y, W, H, 7f, 0xFF3A3833);
        c.fill(x + 6, y + 2, x + W - 6, y + 3, 0xFF4C4943);
        for (int[] s : new int[][]{{x + 6, y + 6}, {x + W - 10, y + 6}, {x + 6, y + H - 10}, {x + W - 10, y + H - 10}}) {
            Ui.round(c, s[0], s[1], 4, 4, 2f, 0xFF25241F);
            c.fill(s[0] + 1, s[1] + 2, s[0] + 3, s[1] + 3, 0xFF57534B);
        }
        // Petit écran : quatre cases, allumées une à une.
        int lx = x + PAD, ly = y + 16, lw = W - PAD * 2, lh = 30;
        boolean ok = status == Net.PANEL_OK, wrong = status == Net.PANEL_WRONG && now - statusAt < 1400;
        int lcd = ok ? 0xFF7FB069 : wrong ? ((now / 120) % 2 == 0 ? 0xFFB0574E : 0xFF6E3A34) : 0xFF8F9A6E;
        Ui.round(c, lx - 2, ly - 2, lw + 4, lh + 4, 4f, 0xFF161613);
        c.fill(lx, ly, lx + lw, ly + lh, lcd);
        int slot = 18, sx0 = lx + lw / 2 - (slot * 4 + 6 * 3) / 2;
        for (int i = 0; i < 4; i++) {
            int sx = sx0 + i * (slot + 6), sy = ly + 6;
            boolean lit = ok || i < entered;
            c.fill(sx, sy, sx + slot, sy + slot, lit ? 0xFF262C1C : 0x33262C1C);
            if (!lit && i == entered && (now / 450) % 2 == 0 && !wrong) c.fill(sx + 3, sy + slot - 4, sx + slot - 3, sy + slot - 2, 0xFF262C1C);
        }
        // Les seize touches.
        int x0 = x + PAD, y0 = y + 58, hover = keyAt(mouseX, mouseY);
        for (int i = 0; i < 16; i++) {
            int kx = x0 + (i % 4) * (KEY + GAP), ky = y0 + (i / 4) * (KEY + GAP);
            boolean down = i == pressed && now - pressedAt < 160;
            int off = down ? 2 : 0;
            Ui.round(c, kx, ky + 2, KEY, KEY, 5f, 0xFF1E1D1A);
            Ui.round(c, kx, ky + off, KEY, KEY - (down ? 0 : 1), 5f, i == hover && !down ? 0xFFE9E2CF : 0xFFD6CFBC);
            c.fill(kx + 4, ky + off + 1, kx + KEY - 4, ky + off + 2, 0x66FFFFFF);
            int g = 24, gx = kx + (KEY - g) / 2, gy = ky + off + (KEY - g) / 2;
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(0.17f, 0.16f, 0.14f, 1f);
            c.drawTexture(GLYPHS, gx, gy, (i % 4) * 24, (i / 4) * 24, g, g, 96, 96);
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        }
        // Une ligne en bas : ce qu'il faut faire, ou le résultat.
        String line = ok ? "Code accepté. Le sol s'ouvre quelque part." : wrong ? "Code refusé." : hover >= 0 ? cap(HiddenSymbolBlock.SYMBOLS[hover]) : "Entrez les quatre symboles dans l'ordre.";
        int color = ok ? 0xFF9BE08A : wrong ? 0xFFFF8A7A : 0xFFCFC8B4;
        Text t = Text.literal(line);
        c.drawText(textRenderer, t, x + W / 2 - textRenderer.getWidth(t) / 2, y + H - 20, color, false);
        if (ok && now - statusAt > 1600) close();
        super.render(c, mouseX, mouseY, delta);
    }

    private static String cap(String s) {
        return s.substring(0, 1).toUpperCase() + s.substring(1);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int k = keyAt(mouseX, mouseY);
        if (k >= 0 && status != Net.PANEL_OK) {
            pressed = k;
            pressedAt = Util.getMeasuringTimeMs();
            if (status == Net.PANEL_WRONG) status = Net.PANEL_TYPING;
            client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON, 1.4f, 0.6f));
            PacketByteBuf buf = PacketByteBufs.create();
            buf.writeVarInt(k);
            ClientPlayNetworking.send(Net.PANEL_PRESS, buf);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}

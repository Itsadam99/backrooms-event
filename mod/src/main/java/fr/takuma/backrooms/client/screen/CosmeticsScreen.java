package fr.takuma.backrooms.client.screen;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

/** Cosmétiques Takuma. Les capes du compte Takuma arriveront ici (même API que Takuma UHC). */
public class CosmeticsScreen extends Screen {
    private final Screen parent;
    private long opened = -1;
    private GlassButton back;

    public CosmeticsScreen(Screen parent) {
        super(Text.literal("Cosmétiques"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        back = GlassButton.secondary(width / 2 - 50, height / 2 + 34, 100, 20, "RETOUR", null, 0, this::close);
        addDrawableChild(back);
    }

    @Override
    public void renderBackground(DrawContext context) {
        // dessiné dans render()
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        long now = Util.getMeasuringTimeMs();
        if (opened < 0) opened = now;
        float in = Gfx.out3(Gfx.seg(now, opened, opened + 260));
        VideoBackdrop.draw(c, width, height, 0, 0, 1f);
        c.fill(0, 0, width, height, Gfx.argb(.62f * in, 0x0A0803));
        float pw = 230, ph = 132, px = width / 2f - pw / 2, py = height / 2f - 70;
        Gfx.shadow(c, px, py + 3, pw, ph, 14, .55f * in);
        Gfx.round(c, px, py, pw, ph, 6, Gfx.argb(.88f * in, Brand.GLASS));
        Gfx.stroke(c, px, py, pw, ph, 6, Gfx.argb(.10f * in, Brand.PAPER));
        Gfx.image(c, Brand.icon("shirt"), width / 2f - 9, py + 16, 18, 18, Gfx.argb(in, Brand.YELLOW));
        String t = "COSMÉTIQUES";
        Gfx.text(c, t, width / 2f - Gfx.width(t, 10, Brand.TRACK) / 2, py + 44, 10, Brand.TRACK, Gfx.argb(in, Brand.PAPER));
        String d = "Vos capes Takuma arrivent bientôt ici.";
        Gfx.text(c, d, width / 2f - Gfx.width(d, 7, 0) / 2, py + 62, 7, 0, Gfx.argb(.85f * in, Brand.GREY));
        back.appearAt(opened + 100);
        back.fade = in;
        super.render(c, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}

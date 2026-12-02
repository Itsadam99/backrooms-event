package fr.takuma.backrooms.client.screen;

import fr.takuma.backrooms.TakumaBackrooms;
import fr.takuma.backrooms.game.Role;
import fr.takuma.backrooms.game.Trait;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Le téléphone : un vieux portable à touches, écran LCD vert. Quelques pages qu'on fait défiler avec les flèches
 * (ou les touches 1 à 4) : où vous êtes et quoi faire, votre rôle, votre secret, votre escouade.
 */
public class PhoneScreen extends Screen {
    private static final Identifier BODY = TakumaBackrooms.id("textures/gui/telephone.png");
    private static final int W = 150, H = 250;
    /** L'écran, dans la coque. */
    private static final int LX = 17, LY = 38, LW = 116, LH = 97;
    private static final int INK = 0xFF26301F, PALE = 0xFF7D8C63, LCD = 0xFFA3B386;

    private final ItemStack stack;
    private final List<Page> pages = new ArrayList<>();
    private int page;
    private int scroll;
    private long keyAt;

    private record Page(String title, String body) {}

    public PhoneScreen(ItemStack stack) {
        super(Text.literal("Téléphone"));
        this.stack = stack;
    }

    @Override
    protected void init() {
        pages.clear();
        String id = client.world == null ? "" : client.world.getRegistryKey().getValue().toString();
        String[] lv = switch (id) {
            case "spb-revamped:level0" -> new String[]{"LEVEL 0", "Les couloirs jaunes. Le caméraman filme les symboles cachés sur les murs, la radio écoute l'ordre près d'un interphone. Entrez le code sur un panneau à symboles, puis trouvez un trou dans le sol."};
            case "spb-revamped:level1" -> new String[]{"LEVEL 1", "L'entrepôt sans courant. Le journal du cartographe donne l'ordre des boîtiers, l'électricien répare un tableau dans cet ordre. Un mauvais ordre, et tout s'éteint."};
            case "spb-revamped:level2" -> new String[]{"LEVEL 2", "Les tuyaux. Fouillez les caisses, trois cassettes vous attendent. Écoutez-les toutes, puis laissez une déformation vous emporter plus loin."};
            case "spb-revamped:poolrooms" -> new String[]{"PISCINES", "Remontez hors des bassins. Le champ n'est plus très loin."};
            case "spb-revamped:infinite_field" -> new String[]{"LE CHAMP", "La sortie est en haut. Il faut la clé complète de votre escouade, les cinq morceaux."};
            case "spb-revamped:level324" -> new String[]{"LEVEL 324", "Un détour. Cherchez la sortie vers les piscines ou le champ."};
            default -> new String[]{"VILLAGE", "La partie va bientôt commencer. Restez près de votre escouade."};
        };
        pages.add(new Page(lv[0], lv[1]));
        NbtCompound n = stack.getNbt();
        if (n != null && n.contains("Role")) {
            Role r = Role.parse(n.getString("Role"));
            if (r != null) pages.add(new Page("RÔLE", r.label.substring(0, 1).toUpperCase() + r.label.substring(1) + ". " + r.help));
        }
        if (n != null && n.contains("Trait")) {
            Trait t = Trait.parse(n.getString("Trait"));
            if (t != null) pages.add(new Page("SECRET", t.label + ". Avantage, " + lower(t.bonus) + " Contrepartie, " + lower(t.malus)));
        }
        if (n != null && n.contains("Squad")) pages.add(new Page("ESCOUADE", n.getString("Squad") + ". Restez ensemble, le Skinwalker choisit ceux qui sont seuls."));
    }

    private static String lower(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toLowerCase() + s.substring(1);
    }

    private void beep() {
        keyAt = Util.getMeasuringTimeMs();
        client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), 1.9f, 0.35f));
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        c.fill(0, 0, width, height, 0x88000000);
        int x = width / 2 - W / 2, y = height / 2 - H / 2;
        c.drawTexture(BODY, x, y, 0, 0, W, H, 256, 256);
        int sx = x + LX, sy = y + LY;
        // Rétroéclairage qui s'allume plus fort quand on appuie sur une touche.
        if (Util.getMeasuringTimeMs() - keyAt < 2500) c.fill(sx, sy, sx + LW, sy + LH, 0x18FFFFC8);
        // Barre d'état : réseau (aucun), heure, pile.
        for (int i = 0; i < 4; i++) c.fill(sx + 3 + i * 3, sy + 9 - i * 2, sx + 5 + i * 3, sy + 10, i == 0 ? INK : PALE);
        if ((Util.getMeasuringTimeMs() / 600) % 2 == 0) c.drawText(textRenderer, Text.literal("x"), sx + 17, sy + 2, INK, false);
        Text time = Text.literal(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
        c.drawText(textRenderer, time, sx + LW / 2 - textRenderer.getWidth(time) / 2, sy + 2, INK, false);
        c.fill(sx + LW - 14, sy + 3, sx + LW - 3, sy + 9, INK);
        c.fill(sx + LW - 13, sy + 4, sx + LW - 6, sy + 8, LCD);
        c.fill(sx + LW - 3, sy + 5, sx + LW - 2, sy + 7, INK);
        if (pages.isEmpty()) return;
        Page p = pages.get(page);
        // Titre en négatif.
        c.fill(sx + 2, sy + 12, sx + LW - 2, sy + 23, INK);
        Text title = Text.literal(p.title());
        c.drawText(textRenderer, title, sx + LW / 2 - textRenderer.getWidth(title) / 2, sy + 14, LCD, false);
        // Texte de la page, qui défile.
        List<OrderedText> lines = textRenderer.wrapLines(Text.literal(p.body()), LW - 8);
        int visible = 6;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, lines.size() - visible)));
        for (int i = 0; i < visible && scroll + i < lines.size(); i++) {
            c.drawText(textRenderer, lines.get(scroll + i), sx + 4, sy + 26 + i * 9, INK, false);
        }
        if (lines.size() > visible) {
            int bar = Math.max(6, 52 * visible / lines.size());
            int at = (52 - bar) * scroll / Math.max(1, lines.size() - visible);
            c.fill(sx + LW - 3, sy + 26 + at, sx + LW - 1, sy + 26 + at + bar, INK);
        }
        // Touches de fonction en bas de l'écran.
        c.fill(sx + 2, sy + LH - 12, sx + LW - 2, sy + LH - 11, PALE);
        Text back = Text.literal("Retour"), next = Text.literal(page + 1 < pages.size() ? "Suite" : "Fermer");
        c.drawText(textRenderer, back, sx + 4, sy + LH - 9, INK, false);
        c.drawText(textRenderer, next, sx + LW - 4 - textRenderer.getWidth(next), sy + LH - 9, INK, false);
        Text num = Text.literal((page + 1) + "/" + pages.size());
        c.drawText(textRenderer, num, sx + LW / 2 - textRenderer.getWidth(num) / 2, sy + LH - 9, PALE, false);
        super.render(c, mouseX, mouseY, delta);
    }

    private void go(int to) {
        if (to < 0) return;
        if (to >= pages.size()) {
            close();
            return;
        }
        page = to;
        scroll = 0;
        beep();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int x = width / 2 - W / 2, y = height / 2 - H / 2;
        double rx = mx - x, ry = my - y;
        if (ry >= 147 && ry <= 158 && rx >= 14 && rx <= 50) { go(page - 1); return true; }
        if (ry >= 147 && ry <= 158 && rx >= W - 51 && rx <= W - 15) { go(page + 1); return true; }
        if (ry >= 143 && ry <= 154 && rx >= 58 && rx <= 92) { scroll--; beep(); return true; }
        if (ry > 154 && ry <= 165 && rx >= 58 && rx <= 92) { scroll++; beep(); return true; }
        for (int i = 0; i < 12; i++) {
            int cx = 27 + (i % 3) * 48, cy = 175 + (i / 3) * 17;
            if (rx >= cx - 19 && rx <= cx + 19 && ry >= cy - 6 && ry <= cy + 7) {
                if (i < pages.size()) go(i); else beep();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double amount) {
        scroll -= (int) Math.signum(amount);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        switch (key) {
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_ENTER -> { go(page + 1); return true; }
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_BACKSPACE -> { go(page - 1); return true; }
            case GLFW.GLFW_KEY_DOWN -> { scroll++; beep(); return true; }
            case GLFW.GLFW_KEY_UP -> { scroll--; beep(); return true; }
            default -> {
                if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_4 && key - GLFW.GLFW_KEY_1 < pages.size()) {
                    go(key - GLFW.GLFW_KEY_1);
                    return true;
                }
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}

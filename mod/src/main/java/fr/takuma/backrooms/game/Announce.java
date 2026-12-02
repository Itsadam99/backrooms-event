package fr.takuma.backrooms.game;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/**
 * L'annonce d'un rôle, sur le gabarit des modes Takuma : en-tête, félicitations et condition de victoire, puis
 * l'objet du rôle et chacune de ses capacités expliquée en phrase complète. Les rôles de l'escouade sont dans
 * le camp des survivants, donc en vert (§a).
 */
public final class Announce {
    private Announce() {}

    private static final String HEAD = "§f§m-------------§r §aBackrooms §r§f§m-------------";
    private static final String FOOT = "§f§m----------------------------------------§f";
    private static final String GAP = "§r ";

    private static String[] lines(Role role) {
        return switch (role) {
            case CAMERAMAN -> new String[]{
                    "§a§lObjet ➔ §fCaméscope",
                    GAP,
                    "  ➜ §fEn maintenant le clic droit, vous levez votre",
                    "     §fcaméscope et vous filmez. Le viseur zoome et",
                    "     §frepère les traces cachées sur les murs.",
                    "  ➜ §fChaque trace filmée à moins de §e12 blocs §fvous",
                    "     §frévèle un symbole du code de votre escouade.",
                    "  ➜ §fVous avancez lentement tant que vous filmez.",
                    "  ➜ §fLe caméscope ne marche que dans vos mains.",
            };
            case RADIO -> new String[]{
                    "§a§lObjet ➔ §fTalkie-walkie",
                    GAP,
                    "  ➜ §fVia un clic droit, vous captez la fréquence la",
                    "     §fplus proche. La transmission s'affiche sur",
                    "     §fl'écran du talkie.",
                    "  ➜ §fPrès d'un point radio, la régie vous parle.",
                    "     §fPrès d'un interphone, vous entendez l'ordre",
                    "     §fdu code de votre escouade.",
                    "  ➜ §fAilleurs, une aiguille pointe vers l'objectif",
                    "     §fle plus proche, ou vers un prisonnier du",
                    "     §fSkinwalker qui appelle à l'aide.",
                    GAP,
                    "   §f§l(Recharge de 2 secondes)",
            };
            case CARTOGRAPHE -> new String[]{
                    "§a§lObjet ➔ §fCarnet du cartographe",
                    GAP,
                    "  ➜ §fVia un clic droit, vous ouvrez votre carnet.",
                    "     §fIl tient l'état de chaque membre de",
                    "     §fl'escouade, les énigmes résolues et qui",
                    "     §fdétient chaque morceau de votre clé.",
                    "  ➜ §fPrès d'un plan affiché au mur, le carnet le",
                    "     §frecopie pour vous.",
                    GAP,
                    "   §f§l(Recharge de 2 secondes)",
            };
            case ELECTRICIEN -> new String[]{
                    "§a§lObjet ➔ §fMultimètre",
                    GAP,
                    "  ➜ §fTant que vous tenez votre multimètre en main,",
                    "     §fl'aiguille monte à l'approche d'un boîtier",
                    "     §félectrique, et les boîtiers proches",
                    "     §fs'affichent à l'écran.",
                    "  ➜ §fUn boîtier s'ouvre d'un clic droit, un fusible",
                    "     §fen main. Vous commencez avec §e2 fusibles§f.",
            };
        };
    }

    public static void role(ServerPlayerEntity p, Role role) {
        String name = role.label.substring(0, 1).toUpperCase() + role.label.substring(1);
        p.sendMessage(Text.literal(HEAD), false);
        p.sendMessage(Text.literal(GAP), false);
        p.sendMessage(Text.literal("§a§l➥ Félicitations ! §fVous êtes §a" + name + "§f."), false);
        p.sendMessage(Text.literal("§fVous gagnez avec votre §aescouade §fen sortant"), false);
        p.sendMessage(Text.literal("§fvivants des Backrooms."), false);
        p.sendMessage(Text.literal(GAP), false);
        for (String l : lines(role)) p.sendMessage(Text.literal(l), false);
        p.sendMessage(Text.literal(GAP), false);
        p.sendMessage(Text.literal(FOOT), false);
    }
}

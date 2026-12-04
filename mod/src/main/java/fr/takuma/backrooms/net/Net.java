package fr.takuma.backrooms.net;

import fr.takuma.backrooms.TakumaBackrooms;
import fr.takuma.backrooms.game.Role;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.List;

/**
 * Ce que le serveur envoie au client pour les objets moddés.
 * <ul>
 * <li>Le rôle du joueur : son outil ne s'active que chez lui.</li>
 * <li>Une transmission radio, avec la cible vers laquelle pointer.</li>
 * <li>Les pages du carnet du cartographe.</li>
 * <li>L'animation de la clé reconstituée.</li>
 * </ul>
 */
public final class Net {
    public static final Identifier ROLE = TakumaBackrooms.id("role");
    public static final Identifier RADIO = TakumaBackrooms.id("radio");
    public static final Identifier JOURNAL = TakumaBackrooms.id("journal");
    public static final Identifier KEY = TakumaBackrooms.id("key");
    /** Le panneau à symboles : ouvert, ou mis à jour (symboles entrés, état). */
    public static final Identifier PANEL = TakumaBackrooms.id("panel");
    /** Client vers serveur : un symbole pressé sur le panneau. */
    public static final Identifier PANEL_PRESS = TakumaBackrooms.id("panel_press");

    /** Le lancement de la cinématique du tournage (test : sans passage au Level 0). */
    public static final Identifier INTRO = TakumaBackrooms.id("intro");

    /** État du panneau à symboles. */
    public static final int PANEL_TYPING = 0, PANEL_OK = 1, PANEL_WRONG = 2;

    private Net() {}

    private static void send(ServerPlayerEntity p, Identifier id, PacketByteBuf buf) {
        if (ServerPlayNetworking.canSend(p, id)) ServerPlayNetworking.send(p, id, buf);
    }

    public static void role(ServerPlayerEntity p, Role role) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(role == null ? -1 : role.ordinal());
        send(p, ROLE, buf);
    }

    /** Une transmission : qui parle, le message, et éventuellement l'endroit vers lequel l'aiguille pointe. */
    public static void radio(ServerPlayerEntity p, String from, Text message, BlockPos target) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeString(from);
        buf.writeText(message);
        buf.writeBoolean(target != null);
        if (target != null) buf.writeBlockPos(target);
        send(p, RADIO, buf);
    }

    public static void journal(ServerPlayerEntity p, String title, List<Text> lines) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeString(title);
        buf.writeVarInt(lines.size());
        for (Text t : lines) buf.writeText(t);
        send(p, JOURNAL, buf);
    }

    public static void intro(ServerPlayerEntity p, boolean test) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeBoolean(test);
        send(p, INTRO, buf);
    }

    public static void panel(ServerPlayerEntity p, int entered, int status) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(entered);
        buf.writeVarInt(status);
        send(p, PANEL, buf);
    }

    /** La clé de l'escouade vient d'être reconstituée (couleur de l'escouade, nom de teinture). */
    public static void key(ServerPlayerEntity p, String colorName) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeString(colorName);
        send(p, KEY, buf);
    }
}

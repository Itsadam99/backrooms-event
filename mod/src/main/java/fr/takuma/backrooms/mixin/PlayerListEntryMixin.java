package fr.takuma.backrooms.mixin;

import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * La liste des joueurs (Tab) reste vide : personne ne peut voir qui est encore connecté, mort ou transformé.
 * Les joueurs restent connus du jeu (skins, chat vocal), ils ne sont juste plus affichés dans la liste.
 */
@Mixin(PlayerListS2CPacket.Entry.class)
public abstract class PlayerListEntryMixin {
    @Inject(method = "listed", at = @At("HEAD"), cancellable = true)
    private void takuma$unlisted(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}

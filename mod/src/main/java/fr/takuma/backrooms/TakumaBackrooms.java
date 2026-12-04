package fr.takuma.backrooms;

import fr.takuma.backrooms.block.ModBlocks;
import fr.takuma.backrooms.command.BkCommand;
import fr.takuma.backrooms.game.GameManager;
import fr.takuma.backrooms.item.ModItems;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TakumaBackrooms implements ModInitializer {
    public static final String MOD_ID = "takuma-backrooms";
    public static final Logger LOGGER = LoggerFactory.getLogger("Takuma Backrooms");

    public static Identifier id(String path) {
        return new Identifier(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModBlocks.init();
        fr.takuma.backrooms.entity.ModEntities.init();
        ModItems.init();
        ModParticles.init();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            BkCommand.register(dispatcher);
            // Le panneau à symboles : commande des joueurs, envoyée par les symboles cliquables du chat.
            dispatcher.register(net.minecraft.server.command.CommandManager.literal("bkcode")
                    .then(net.minecraft.server.command.CommandManager.argument("symbole", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 15))
                            .executes(ctx -> {
                                var p = ctx.getSource().getPlayerOrThrow();
                                boolean near = false;
                                for (var q : net.minecraft.util.math.BlockPos.iterateOutwards(p.getBlockPos(), 5, 3, 5)) {
                                    if (p.getWorld().getBlockState(q).isOf(ModBlocks.SYMBOL_PANEL)) { near = true; break; }
                                }
                                if (!near) {
                                    p.sendMessage(net.minecraft.text.Text.literal("Il faut être devant un panneau à symboles.").formatted(net.minecraft.util.Formatting.GRAY), true);
                                    return 0;
                                }
                                fr.takuma.backrooms.game.Puzzles.enter(p, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "symbole"));
                                return 1;
                            })));
        });
        net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, world, hand) -> {
            var stack = player.getStackInHand(hand);
            if (!world.isClient && player instanceof net.minecraft.server.network.ServerPlayerEntity sp && fr.takuma.backrooms.menu.Menus.use(sp, stack)) {
                return net.minecraft.util.TypedActionResult.success(stack);
            }
            return net.minecraft.util.TypedActionResult.pass(stack);
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!(entity instanceof ServerPlayerEntity sp)) return true;
            // Au lobby, pendant la chute, en pause et à la surface : invincible (sauf /kill et le vide).
            if (fr.takuma.backrooms.game.Lobby.isProtected(sp)) return source.isIn(net.minecraft.registry.tag.DamageTypeTags.BYPASSES_INVULNERABILITY);
            if (!(source.getAttacker() instanceof ServerPlayerEntity)) return true;
            return fr.takuma.backrooms.game.GameState.get(entity.getServer()).config.pvp;
        });
        // Revenir à la surface depuis le Champ infini = sortir des Backrooms.
        net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> {
            if (destination.getRegistryKey() == net.minecraft.world.World.OVERWORLD && origin.getRegistryKey() == com.sp.init.BackroomsLevels.INFINITE_FIELD_WORLD_KEY) {
                var state = fr.takuma.backrooms.game.GameState.get(player.getServer());
                var r = state.players.get(player.getUuid());
                if (state.phase == fr.takuma.backrooms.game.GameState.Phase.RUNNING && r != null && r.squad != null && r.inGame()) {
                    GameManager.markExited(player);
                }
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            fr.takuma.backrooms.game.Scheduler.tick(server);
            fr.takuma.backrooms.game.Descent.tick(server);
            fr.takuma.backrooms.game.Lobby.tick(server);
            GameManager.tick(server);
            fr.takuma.backrooms.game.SkinwalkerDirector.tick(server);
            if (server.getTicks() % 20 == 0) {
                // Combinaison complète : on respire sous l'eau (Poolrooms).
                for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                    if (fr.takuma.backrooms.item.HazmatMaterial.fullSet(p)) {
                        p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.WATER_BREATHING, 50, 0, true, false, true));
                    }
                }
            }
        });
        // Pas de monstres de Minecraft classique : seulement les entités du mod Backrooms (et les nôtres).
        // Dans le monde normal (le village du lobby), on garde les villageois, golems et animaux.
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof net.minecraft.entity.mob.MobEntity
                    && net.minecraft.registry.Registries.ENTITY_TYPE.getId(entity.getType()).getNamespace().equals("minecraft")) {
                boolean overworld = world.getRegistryKey() == net.minecraft.world.World.OVERWORLD;
                if (!overworld || entity instanceof net.minecraft.entity.mob.Monster) entity.discard();
            }
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            var state = fr.takuma.backrooms.game.GameState.get(server);
            if (Boolean.getBoolean("takuma.selftest")) return;
            if (state.phase == fr.takuma.backrooms.game.GameState.Phase.PAUSED && !state.landed) {
                // Le serveur s'est arrêté entre /bk start et l'arrivée au Level 0 : ce départ est annulé.
                state.phase = fr.takuma.backrooms.game.GameState.Phase.LOBBY;
                state.landed = true;
                state.markDirty();
                LOGGER.warn("Départ interrompu (serveur arrêté pendant la chute) : retour au lobby, relancez /bk start");
            }
            // Le lobby, c'est le plateau de tournage (le village ne sert plus qu'en secours, si le monde plateau manque).
            var plateau = fr.takuma.backrooms.game.Levels.world(server, fr.takuma.backrooms.tournage.Plateau.WORLD);
            if (plateau != null) {
                if (state.lobby == null || !fr.takuma.backrooms.tournage.Plateau.WORLD.equals(state.lobby.world())
                        || state.lobbyVersion < fr.takuma.backrooms.tournage.PlateauBuilder.VERSION) {
                    fr.takuma.backrooms.tournage.PlateauBuilder.install(state, plateau);
                }
                return;
            }
            if (state.lobby == null || fr.takuma.backrooms.game.VillageLobby.isOldSkyLobby(state.lobby)) {
                var placed = fr.takuma.backrooms.game.VillageLobby.setUp(server.getOverworld());
                var spawn = placed != null ? placed.spot() : fr.takuma.backrooms.game.LobbyBuilder.build(server.getOverworld());
                state.lobby = new fr.takuma.backrooms.game.GameState.Spot("minecraft:overworld", spawn);
                state.lobbyMin = placed == null ? null : new net.minecraft.util.math.BlockPos(placed.box().getMinX(), placed.box().getMinY(), placed.box().getMinZ());
                state.lobbyMax = placed == null ? null : new net.minecraft.util.math.BlockPos(placed.box().getMaxX(), placed.box().getMaxY(), placed.box().getMaxZ());
                state.lobbyVersion = fr.takuma.backrooms.game.VillageLobby.VERSION;
                state.markDirty();
                LOGGER.info("Lobby en {}", spawn);
            } else if (state.lobbyVersion < fr.takuma.backrooms.game.VillageLobby.VERSION && "minecraft:overworld".equals(state.lobby.world())) {
                // Lobby posé par une version précédente : on le remet à niveau, une fois.
                var ow = server.getOverworld();
                if (state.lobbyVersion < 2) LOGGER.info("Lobby remis à niveau : {} blocs de lave remplacés par de l'eau",
                        fr.takuma.backrooms.game.VillageLobby.tidy(ow, state.lobby.pos()));
                if (state.lobbyVersion < 3 && !fr.takuma.backrooms.game.VillageLobby.isOldSkyLobby(state.lobby)) {
                    var box = fr.takuma.backrooms.game.VillageLobby.enclose(ow, state.lobby.pos());
                    state.lobbyMin = new net.minecraft.util.math.BlockPos(box.getMinX(), box.getMinY(), box.getMinZ());
                    state.lobbyMax = new net.minecraft.util.math.BlockPos(box.getMaxX(), box.getMaxY(), box.getMaxZ());
                    LOGGER.info("Lobby clôturé de {} à {}", state.lobbyMin.toShortString(), state.lobbyMax.toShortString());
                }
                state.lobbyVersion = fr.takuma.backrooms.game.VillageLobby.VERSION;
                state.markDirty();
            }
        });
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) ->
                !(entity instanceof ServerPlayerEntity player) || GameManager.allowDeath(player, source));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity player) GameManager.onDeath(player, source);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> GameManager.onRespawn(newPlayer));
        // Fabric lance JOIN au milieu de la connexion, avant que le joueur soit posé dans son monde. Un téléport vers un
        // autre monde à ce moment-là l'inscrit dans deux mondes à la fois (crash au téléport suivant, et le client reçoit
        // les chunks des deux). On attend donc la fin de ce tick, quand la connexion est terminée.
        // Le panneau à symboles : un symbole pressé à l'écran (il faut être devant un panneau).
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(fr.takuma.backrooms.net.Net.PANEL_PRESS, (server, player, handler, buf, sender) -> {
            int symbol = buf.readVarInt();
            server.execute(() -> {
                if (symbol < 0 || symbol >= fr.takuma.backrooms.block.HiddenSymbolBlock.SYMBOLS.length) return;
                for (var q : net.minecraft.util.math.BlockPos.iterateOutwards(player.getBlockPos(), 5, 3, 5)) {
                    if (player.getWorld().getBlockState(q).isOf(ModBlocks.SYMBOL_PANEL)) {
                        fr.takuma.backrooms.game.Puzzles.enter(player, symbol);
                        return;
                    }
                }
            });
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity joined = handler.player;
            fr.takuma.backrooms.game.Scheduler.later(1, srv -> {
                if (!joined.isDisconnected() && srv.getPlayerManager().getPlayer(joined.getUuid()) == joined) GameManager.onJoin(joined);
            });
        });

        if (Boolean.getBoolean("takuma.selftest")) ServerLifecycleEvents.SERVER_STARTED.register(SelfTest::run);

        LOGGER.info("Addons Takuma Backrooms chargés.");
    }
}

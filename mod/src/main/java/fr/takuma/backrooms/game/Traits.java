package fr.takuma.backrooms.game;

import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.PotionUtil;
import net.minecraft.potion.Potions;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Les traits secrets : qui les reçoit au départ, et leurs effets pendant la partie. */
public final class Traits {
    private static final Map<UUID, Integer> KILLS = new HashMap<>();
    private static final int GENIUS_DEADLINE = 60 * GameManager.TICKS_PER_MINUTE;

    private Traits() {}

    /** Environ un joueur sur cinq reçoit un trait, tiré sans doublon tant que possible. */
    public static void assign(MinecraftServer server, GameState state, List<ServerPlayerEntity> players, Random random) {
        state.traits.clear();
        KILLS.clear();
        float ratio = state.config.traitRatio();
        int count = ratio <= 0 ? 0 : Math.max(players.size() >= 3 ? 1 : 0, Math.round(players.size() * ratio));
        List<ServerPlayerEntity> pool = new ArrayList<>(players);
        Collections.shuffle(pool, new java.util.Random(random.nextLong()));
        List<Trait> traits = new ArrayList<>(List.of(Trait.values()));
        Collections.shuffle(traits, new java.util.Random(random.nextLong()));
        for (int i = 0; i < count && i < pool.size(); i++) {
            ServerPlayerEntity p = pool.get(i);
            Trait t = traits.get(i % traits.size());
            state.traits.put(p.getUuid(), t);
            applyStart(p, t);
        }
    }

    private static void applyStart(ServerPlayerEntity p, Trait t) {
        var maxHealth = p.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH);
        if (maxHealth != null) maxHealth.setBaseValue(t == Trait.BLESSE ? 16.0 : 20.0);
        p.setHealth(p.getMaxHealth());
        if (t == Trait.BLESSE) p.getInventory().offerOrDrop(PotionUtil.setPotion(new ItemStack(Items.POTION), Potions.HEALING));
        if (t == Trait.TUEUR) p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, StatusEffectInstance.INFINITE, 0, false, false, true));
    }

    /** Annonce privée du trait (à l'atterrissage). */
    public static void announce(ServerPlayerEntity p, Trait t) {
        // Annonce au gabarit Takuma : un trait secret joue pour lui seul, donc en orange (§6, comme un solo).
        p.sendMessage(Text.literal("§f§m-------------§r §6Trait secret §r§f§m-------------"), false);
        p.sendMessage(Text.literal("§r "), false);
        p.sendMessage(Text.literal("§6§l➥ §fVotre trait secret est §6" + t.label + "§f."), false);
        p.sendMessage(Text.literal("§fPersonne d'autre ne le sait."), false);
        p.sendMessage(Text.literal("§r "), false);
        p.sendMessage(Text.literal("§6§lAvantage"), false);
        p.sendMessage(Text.literal("  ➜ §f" + t.bonus), false);
        p.sendMessage(Text.literal("§r "), false);
        p.sendMessage(Text.literal("§6§lContrepartie"), false);
        p.sendMessage(Text.literal("  ➜ §f" + t.malus), false);
        p.sendMessage(Text.literal("§r "), false);
        p.sendMessage(Text.literal("§f§m----------------------------------------§f"), false);
    }

    /** Remet tout le monde à la normale (fin de partie). */
    public static void reset(MinecraftServer server) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            var maxHealth = p.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH);
            if (maxHealth != null) maxHealth.setBaseValue(20.0);
        }
        KILLS.clear();
    }

    public static void onKill(ServerPlayerEntity killer) {
        KILLS.merge(killer.getUuid(), 1, Integer::sum);
    }

    private static boolean isEntity(Entity e) {
        return Registries.ENTITY_TYPE.getId(e.getType()).getNamespace().equals("spb-revamped");
    }

    /** Chaque seconde : effets des traits. */
    public static void tick(MinecraftServer server, GameState state) {
        if (state.phase != GameState.Phase.RUNNING || state.traits.isEmpty()) return;
        long played = (long) state.ticksLeftAtStart - state.ticksLeft;
        Random random = server.getOverworld().getRandom();
        for (var e : state.traits.entrySet()) {
            ServerPlayerEntity p = GameManager.online(server, e.getKey());
            PlayerRecord r = state.players.get(e.getKey());
            if (p == null || r == null || !r.inGame()) continue;
            switch (e.getValue()) {
                case GENIE -> {
                    if (played >= GENIUS_DEADLINE && KILLS.getOrDefault(p.getUuid(), 0) < 2 && !p.hasStatusEffect(StatusEffects.SLOWNESS)) {
                        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, StatusEffectInstance.INFINITE, 0, false, false, true));
                        p.sendMessage(GameManager.say("Une heure, et pas vos deux éliminations. Votre génie vous pèse, vous ralentissez.", Formatting.AQUA), false);
                    }
                }
                case PEUREUX -> {
                    boolean near = !p.getWorld().getOtherEntities(p, p.getBoundingBox().expand(12), Traits::isEntity).isEmpty();
                    if (near) p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 40, 1, false, false, false));
                    if (random.nextInt(150) == 0) {
                        p.playSound(random.nextBoolean() ? SoundEvents.AMBIENT_CAVE.value() : SoundEvents.ENTITY_ZOMBIE_AMBIENT, SoundCategory.AMBIENT, 0.8f, 0.6f);
                        p.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 80, 0, false, false, false));
                    }
                }
                case POSSEDE -> {
                    boolean walker = !p.getWorld().getOtherEntities(p, p.getBoundingBox().expand(30),
                            x -> Registries.ENTITY_TYPE.getId(x.getType()).equals(new Identifier("spb-revamped", "skin_walker"))).isEmpty();
                    if (walker) p.sendMessage(Text.literal("Il est tout près…").formatted(Formatting.DARK_PURPLE, Formatting.ITALIC), true);
                }
                default -> { }
            }
        }
    }

    /** Distance d'isolement pour le Skinwalker : le Bavard est repéré même accompagné de près. */
    public static double isolation(GameState state, UUID player) {
        return state.traits.get(player) == Trait.BAVARD ? 8.0 : 20.0;
    }
}

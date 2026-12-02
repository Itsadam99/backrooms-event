package fr.takuma.backrooms.item;

import fr.takuma.backrooms.block.HiddenSymbolBlock;
import fr.takuma.backrooms.block.InfoPointBlock;
import fr.takuma.backrooms.game.GameState;
import fr.takuma.backrooms.game.Levels;
import fr.takuma.backrooms.game.Msg;
import fr.takuma.backrooms.game.PlayerRecord;
import fr.takuma.backrooms.game.Role;
import fr.takuma.backrooms.game.Squad;
import fr.takuma.backrooms.net.Net;
import net.minecraft.block.BlockState;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * L'outil d'un rôle. Il peut être volé ou échangé, mais il ne marche que dans les mains du bon rôle.
 * <ul>
 * <li>Caméscope : on le lève (clic droit maintenu) et on filme. Le viseur repère les traces cachées sur les
 *     murs, et chaque trace filmée révèle un symbole du code.</li>
 * <li>Talkie : une transmission arrive sur l'écran du talkie, avec une aiguille qui pointe vers la source.</li>
 * <li>Carnet : il s'ouvre sur l'état de l'escouade, les plans lus et les morceaux de clé.</li>
 * <li>Multimètre : tenu en main, il mesure le courant. L'aiguille monte à l'approche d'un boîtier électrique.</li>
 * </ul>
 */
public class RoleToolItem extends Item {
    /** Le rôle du joueur côté client (reçu du serveur), pour ne lever l'outil que chez le bon rôle. */
    public static volatile Role clientRole;
    private static final SoundEvent CLICK = SoundEvent.of(new Identifier("spb-revamped", "flashlight_click"));
    private static final SoundEvent STATIC = SoundEvent.of(new Identifier("spb-revamped", "intercom_basic1"));

    public final Role role;

    public RoleToolItem(Role role, Settings settings) {
        super(settings.maxCount(1));
        this.role = role;
    }

    /** Seul le caméscope se lève (on filme, et on avance lentement). Le multimètre agit dès qu'il est en main. */
    private boolean held() {
        return role == Role.CAMERAMAN;
    }

    @Override
    public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> tooltip, TooltipContext context) {
        tooltip.add(Text.literal("Outil du " + role.label).formatted(role.color));
        tooltip.add(Text.literal(role.help).formatted(Formatting.GRAY));
    }

    @Override
    public int getMaxUseTime(ItemStack stack) {
        return held() ? 72000 : 0;
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return role == Role.CAMERAMAN ? UseAction.SPYGLASS : UseAction.NONE;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient) {
            if (clientRole != role) return TypedActionResult.pass(stack);
            if (held()) {
                user.setCurrentHand(hand);
                return TypedActionResult.consume(stack);
            }
            return TypedActionResult.success(stack, true);
        }
        if (!(user instanceof ServerPlayerEntity player) || player.getServer() == null) return TypedActionResult.pass(stack);
        GameState state = GameState.get(player.getServer());
        PlayerRecord r = state.players.get(player.getUuid());
        if (r == null || r.role != role) {
            Msg.bar(player, "§7Cet objet ne marche que dans les mains du " + role.label + ".");
            return TypedActionResult.fail(stack);
        }
        ServerWorld sw = (ServerWorld) world;
        switch (role) {
            case CAMERAMAN -> {
                user.setCurrentHand(hand);
                sw.playSound(null, player.getBlockPos(), CLICK, SoundCategory.PLAYERS, .7f, 1.2f);
                return TypedActionResult.consume(stack);
            }
            case ELECTRICIEN -> Msg.bar(player, "§eGardez le multimètre en main : l'aiguille monte près d'un boîtier.");
            case RADIO -> listen(sw, player, state);
            case CARTOGRAPHE -> read(sw, player, state, r);
        }
        player.getItemCooldownManager().set(this, 40);
        return TypedActionResult.success(stack, false);
    }

    /** Pendant qu'on filme : toutes les secondes, les traces cachées dans le champ du caméscope sont enregistrées. */
    @Override
    public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
        if (world.isClient || role != Role.CAMERAMAN || !(user instanceof ServerPlayerEntity player)) return;
        if ((72000 - remainingUseTicks) % 20 != 19) return;
        Vec3d eye = player.getEyePos(), look = player.getRotationVec(1f);
        for (BlockPos pos : BlockPos.iterateOutwards(player.getBlockPos(), 12, 6, 12)) {
            BlockState state = world.getBlockState(pos);
            if (!(state.getBlock() instanceof HiddenSymbolBlock)) continue;
            Vec3d to = Vec3d.ofCenter(pos).subtract(eye);
            if (to.length() > 12 || to.normalize().dotProduct(look) < .82) continue;   // dans le cadre, à moins de 12 m
            fr.takuma.backrooms.game.Puzzles.scan(player, (ServerWorld) world, pos.toImmutable());
        }
    }

    @Override
    public void onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
        if (!world.isClient) world.playSound(null, user.getBlockPos(), CLICK, SoundCategory.PLAYERS, .6f, role == Role.CAMERAMAN ? .9f : .6f);
    }

    /**
     * Opérateur radio : un message de la régie s'il y a un point radio tout près ; sinon les appels d'un
     * prisonnier du Skinwalker, ou la direction de l'objectif le plus proche. Tout arrive sur l'écran du talkie.
     */
    private static void listen(ServerWorld world, ServerPlayerEntity player, GameState state) {
        world.playSound(null, player.getBlockPos(), STATIC, SoundCategory.PLAYERS, .5f, 1.0f);
        BlockState point = nearest(world, player.getBlockPos(), 16, InfoPointBlock.Kind.RADIO);
        String text = point == null ? null : state.infos.get("radio:" + point.get(InfoPointBlock.CHANNEL));
        if (text != null) {
            transmit(player, "RÉGIE", "§f" + text, null);
            return;
        }
        String here = Levels.id(world);
        BlockPos me = player.getBlockPos();
        for (BlockPos q : BlockPos.iterateOutwards(me, 6, 3, 6)) {
            if (world.getBlockState(q).isOf(fr.takuma.backrooms.block.ModBlocks.INTERCOM)) {
                fr.takuma.backrooms.game.Puzzles.hearOrder(player);
                return;
            }
        }
        // Un prisonnier dans ce niveau ? On entend ses appels, c'est prioritaire.
        GameState.Spot cage = null;
        String who = null;
        for (var e : state.cages.entrySet()) {
            if (!e.getValue().world().equals(here)) continue;
            if (cage == null || e.getValue().pos().getSquaredDistance(me) < cage.pos().getSquaredDistance(me)) {
                cage = e.getValue();
                PlayerRecord r = state.players.get(e.getKey());
                who = r == null ? "Quelqu'un" : r.name;
            }
        }
        if (cage != null) {
            transmit(player, "APPEL", "§c" + who + " §fappelle à l'aide, " + Levels.direction(me, cage.pos()) + ", "
                    + Levels.distance(Math.sqrt(cage.pos().getSquaredDistance(me))) + ".", cage.pos());
            return;
        }
        // Sinon : la direction de l'objectif le plus proche de l'étage.
        String what;
        String key;
        var puzzle = state.puzzleOf(player.getUuid());
        if (here.equals(Levels.LEVEL0)) {
            boolean needOrder = puzzle != null && !puzzle.orderKnown;
            key = needOrder ? "interphones" : "panneaux";
            what = needOrder ? "Un interphone grésille" : "Un panneau à symboles bourdonne";
        } else if (here.equals(Levels.LEVEL1)) {
            key = "tableaux";
            what = "Un tableau électrique crépite";
        } else {
            key = "caisses|" + here;
            what = "Quelque chose cogne dans une caisse";
        }
        BlockPos target = null;
        for (BlockPos d : state.doors.getOrDefault(key, List.of())) {
            if (target == null || d.getSquaredDistance(me) < target.getSquaredDistance(me)) target = d;
        }
        if (target == null) {
            transmit(player, "...", "§7Que des grésillements.", null);
            return;
        }
        transmit(player, "CANAL 3", "§f" + what + " " + Levels.direction(me, target) + ", "
                + Levels.distance(Math.sqrt(target.getSquaredDistance(me))) + ".", target);
    }

    /** Sur l'écran du talkie, et une copie dans le chat pour pouvoir la relire. */
    public static void transmit(ServerPlayerEntity player, String from, String legacy, @Nullable BlockPos target) {
        Net.radio(player, from, Text.literal(legacy), target);
        player.sendMessage(Msg.of("§b[" + from + "] " + legacy), false);
    }

    /** Cartographe : le carnet s'ouvre sur l'escouade, le plan lu tout près, les énigmes et les morceaux de clé. */
    private static void read(ServerWorld world, ServerPlayerEntity player, GameState state, PlayerRecord me) {
        world.playSound(null, player.getBlockPos(), net.minecraft.sound.SoundEvents.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, .8f, 1f);
        List<Text> lines = new ArrayList<>();
        BlockState point = nearest(world, player.getBlockPos(), 4, InfoPointBlock.Kind.PLAN);
        String plan = point == null ? null : state.infos.get("plan:" + point.get(InfoPointBlock.CHANNEL));
        if (plan != null) {
            lines.add(Text.literal("§6§lPlan relevé ici"));
            lines.add(Text.literal("§0" + plan));
            lines.add(Text.empty());
        }
        Squad squad = me.squad == null ? null : state.squads.get(me.squad);
        if (squad == null) {
            lines.add(Text.literal("§8Vous n'êtes dans aucune escouade."));
            Net.journal(player, "Carnet", lines);
            return;
        }
        lines.add(Text.literal("§6§lL'escouade"));
        for (UUID id : squad.members) {
            PlayerRecord m = state.players.get(id);
            if (m == null) continue;
            String status = m.exited ? "§2sorti" : m.dead ? "§8mort" : m.caged ? "§4dans la cage" : m.lost ? "§8perdu" : "§0en vie";
            lines.add(Text.literal("§0" + m.name + " §8(" + (m.role == null ? "sans rôle" : m.role.label) + "§8), " + status));
        }
        lines.add(Text.empty());
        lines.add(Text.literal("§6§lÉnigmes"));
        for (Text t : fr.takuma.backrooms.game.Puzzles.journal(state, player, me.squad)) lines.add(Text.literal("§0" + t.getString()));
        lines.add(Text.empty());
        lines.add(Text.literal("§6§lLa clé"));
        if (state.unlocked.contains(me.squad)) {
            lines.add(Text.literal("§2Votre clé est reconstituée. Toute l'escouade peut passer une porte."));
        } else {
            for (int i = 1; i <= KeyPieceItem.PIECES; i++) {
                String holder = "§8perdu";
                for (ServerPlayerEntity o : player.getServer().getPlayerManager().getPlayerList()) {
                    var inv = o.getInventory();
                    boolean has = false;
                    for (int k = 0; k < inv.size() && !has; k++) {
                        var st = inv.getStack(k);
                        has = st.isOf(ModItems.KEY_PIECE) && me.squad.equals(KeyPieceItem.squad(st)) && KeyPieceItem.index(st) == i;
                    }
                    if (has) {
                        Squad hs = state.squadOf(o.getUuid());
                        holder = o == player ? "§2sur vous" : hs == null ? "§0chez un inconnu" : "§4chez l'" + hs.name;
                        break;
                    }
                }
                lines.add(Text.literal("§0Morceau " + i + ", " + holder));
            }
        }
        Net.journal(player, squad.name, lines);
    }

    private static BlockState nearest(ServerWorld world, BlockPos center, int radius, InfoPointBlock.Kind kind) {
        for (BlockPos pos : BlockPos.iterateOutwards(center, radius, radius, radius)) {
            BlockState state = world.getBlockState(pos);
            if (state.getBlock() instanceof InfoPointBlock && state.get(InfoPointBlock.KIND) == kind) return state;
        }
        return null;
    }
}

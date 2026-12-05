package fr.takuma.backrooms.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.world.World;

import java.util.List;

/**
 * Un figurant du plateau de tournage (le réalisateur, l'assistant au clap, le perchiste, les deux acteurs).
 * Il n'existe que dans le jeu de chaque joueur : c'est la cinématique qui le place et l'anime, le serveur n'en sait rien.
 * Invisible, il sert aussi de caméra pendant la cinématique.
 */
public class FigurantEntity extends LivingEntity {
    public String skin = "assistant";
    public String pose = "stand";
    /** La pose d'avant et le moment du changement : le rendu passe de l'une à l'autre en fondu. */
    public String prevPose = "stand";
    public long poseSince;
    /** Ce que le figurant regarde (sa tête tourne vers ce point), et l'état lissé de sa tête (degrés). */
    public boolean looking;
    public double lookX, lookY, lookZ;
    public float headYawRel, headPitchRel;
    public long lastFrame;
    /** Distance marchée (fait avancer le pas) et vitesse au sol lissée (blocs par seconde). */
    public double walkDist;
    public float speed;
    /** Ne pas dessiner (la caméra de la cinématique). */
    public boolean hidden;
    private ItemStack mainHand = ItemStack.EMPTY;

    public FigurantEntity(EntityType<? extends FigurantEntity> type, World world) {
        super(type, world);
        setNoGravity(true);
        noClip = true;
    }

    /** Change de pose (le rendu fait le fondu). */
    public void setPose(String p) {
        if (p == null || p.equals(pose)) return;
        prevPose = pose;
        pose = p;
        poseSince = System.nanoTime();
    }

    /** Regarde ce point (coordonnées du monde), ou plus rien. */
    public void lookAt(double x, double y, double z) {
        looking = true;
        lookX = x;
        lookY = y;
        lookZ = z;
    }

    public void lookAway() {
        looking = false;
    }

    public void hold(ItemStack stack) {
        mainHand = stack;
    }

    /** Place le figurant d'un coup, sans glisser depuis son ancienne place. */
    public void snap(double x, double y, double z, float yaw) {
        refreshPositionAndAngles(x, y, z, yaw, 0);
        speed = 0;
        prevX = lastRenderX = x;
        prevY = lastRenderY = y;
        prevZ = lastRenderZ = z;
        prevYaw = yaw;
        bodyYaw = prevBodyYaw = headYaw = prevHeadYaw = yaw;
    }

    /** Déplacement d'un tick à l'autre (le rendu fait le lien entre les deux). */
    public void moveTo(double x, double y, double z, float yaw, float pitch) {
        double d = Math.hypot(x - getX(), z - getZ());
        if (d < 2) { // un saut de place (retour au lobby) ne compte pas comme une marche
            walkDist += d;
            speed = speed * 0.6f + (float) (d * 20) * 0.4f;
        }
        // L'ancienne place est gardée ici, pas par le tick du monde : un mod qui saute le tick des entités cachées
        // (EntityCulling) ne fait pas sauter le figurant quand il réapparaît.
        prevX = lastRenderX = getX();
        prevY = lastRenderY = getY();
        prevZ = lastRenderZ = getZ();
        setPosition(x, y, z);
        prevYaw = getYaw();
        prevPitch = getPitch();
        setYaw(yaw);
        setPitch(pitch);
        prevBodyYaw = bodyYaw;
        prevHeadYaw = headYaw;
        bodyYaw = headYaw = yaw;
    }

    @Override
    public void tick() {
        // Pas de physique : la cinématique décide de tout (le monde avance déjà l'âge, utile aux animations).
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean shouldRender(double distance) {
        return !hidden && distance < 128 * 128;
    }

    @Override
    public Iterable<ItemStack> getArmorItems() {
        return List.of();
    }

    @Override
    public ItemStack getEquippedStack(EquipmentSlot slot) {
        return slot == EquipmentSlot.MAINHAND ? mainHand : ItemStack.EMPTY;
    }

    @Override
    public void equipStack(EquipmentSlot slot, ItemStack stack) {
        if (slot == EquipmentSlot.MAINHAND) mainHand = stack;
    }

    @Override
    public Arm getMainArm() {
        return Arm.RIGHT;
    }
}

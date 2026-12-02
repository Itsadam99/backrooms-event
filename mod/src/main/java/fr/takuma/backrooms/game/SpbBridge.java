package fr.takuma.backrooms.game;

import fr.takuma.backrooms.TakumaBackrooms;
import net.minecraft.entity.Entity;
import net.minecraft.world.GameMode;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Accès aux composants du mod Backrooms (Cardinal Components) sans en dépendre à la compilation. On passe par
 * MethodHandles, méthode par méthode, pour ne jamais charger de classe réservée au client sur le serveur.
 */
public final class SpbBridge {
    private static final MethodHandles.Lookup LOOKUP = MethodHandles.publicLookup();
    private static final Map<String, MethodHandle> CACHE = new HashMap<>();
    public static final UUID NULL_UUID = new UUID(0, 0);

    private SpbBridge() {}

    private static Class<?> cls(String name) throws ClassNotFoundException {
        return Class.forName(name);
    }

    private static Object key(String field) throws Throwable {
        MethodHandle h = CACHE.get("key:" + field);
        if (h == null) {
            h = LOOKUP.findStaticGetter(cls("com.sp.cca_stuff.InitializeComponents"), field, cls("dev.onyxstudios.cca.api.v3.component.ComponentKey"));
            CACHE.put("key:" + field, h);
        }
        return h.invoke();
    }

    private static Object component(String keyField, Object provider) {
        try {
            Object key = key(keyField);
            MethodHandle get = CACHE.get("get");
            if (get == null) {
                get = LOOKUP.findVirtual(cls("dev.onyxstudios.cca.api.v3.component.ComponentKey"), "get",
                        MethodType.methodType(cls("dev.onyxstudios.cca.api.v3.component.Component"), Object.class));
                CACHE.put("get", get);
            }
            return get.invoke(key, provider);
        } catch (Throwable t) {
            TakumaBackrooms.LOGGER.warn("Composant {} introuvable", keyField, t);
            return null;
        }
    }

    public static Object worldEvents(Object world) {
        return component("EVENTS", world);
    }

    public static Object player(Object player) {
        return component("PLAYER", player);
    }

    public static Object skinWalker(Object entity) {
        return component("SKIN_WALKER", entity);
    }

    /** Appelle une méthode publique « void name(type) » d'un composant. */
    public static void call(Object target, String className, String name, Class<?> type, Object arg) {
        if (target == null) return;
        try {
            String k = className + "#" + name + "(" + (type == null ? "" : type.getName()) + ")";
            MethodHandle h = CACHE.get(k);
            if (h == null) {
                MethodType mt = type == null ? MethodType.methodType(void.class) : MethodType.methodType(void.class, type);
                h = LOOKUP.findVirtual(cls(className), name, mt);
                CACHE.put(k, h);
            }
            if (type == null) h.invoke(target); else h.invoke(target, arg);
        } catch (Throwable t) {
            TakumaBackrooms.LOGGER.warn("Appel {}.{} impossible", className, name, t);
        }
    }

    private static final String PC = "com.sp.cca_stuff.PlayerComponent";
    private static final String WE = "com.sp.cca_stuff.WorldEvents";
    private static final String SWC = "com.sp.cca_stuff.SkinWalkerComponent";

    /** Marque un joueur comme capturé (ou libéré) à la manière du mod : il est muet, la caméra reste sur le Skinwalker. */
    public static void setCaptured(Object player, boolean being, boolean has, boolean muted, GameMode prev) {
        Object pc = player(player);
        if (pc == null) return;
        if (prev != null) call(pc, PC, "setPrevGameMode", GameMode.class, prev);
        call(pc, PC, "setBeingCaptured", boolean.class, being);
        call(pc, PC, "setHasBeenCaptured", boolean.class, has);
        call(pc, PC, "setShouldBeMuted", boolean.class, muted);
        call(pc, PC, "sync", null, null);
    }

    /** Déclare, pour ce niveau, le Skinwalker actif et le joueur qu'il imite (le mod n'en gère qu'un par niveau). */
    public static void setActive(Object world, Entity walker, UUID target) {
        Object we = worldEvents(world);
        if (we == null) return;
        call(we, WE, "setActiveSkinwalkerTarget", UUID.class, target);
        try {
            LOOKUP.findSetter(cls(WE), "activeSkinWalkerEntity", cls("com.sp.entity.custom.SkinWalkerEntity")).invoke(we, walker);
            LOOKUP.findSetter(cls(WE), "done", boolean.class).invoke(we, true);
        } catch (Throwable t) {
            TakumaBackrooms.LOGGER.warn("Impossible de déclarer le Skinwalker actif", t);
        }
        call(we, WE, "sync", null, null);
    }

    /** Le Skinwalker du niveau n'imite plus personne (il reste en vie). */
    public static void clearTarget(Object world) {
        Object we = worldEvents(world);
        call(we, WE, "setActiveSkinwalkerTarget", UUID.class, NULL_UUID);
        call(we, WE, "sync", null, null);
    }

    /** Y a-t-il déjà un Skinwalker actif dans ce niveau ? */
    public static boolean hasActive(Object world) {
        Object we = worldEvents(world);
        if (we == null) return false;
        try {
            Object e = LOOKUP.findGetter(cls(WE), "activeSkinWalkerEntity", cls("com.sp.entity.custom.SkinWalkerEntity")).invoke(we);
            return e instanceof Entity en && en.isAlive();
        } catch (Throwable t) {
            return false;
        }
    }

    /** Lance la transformation du Skinwalker (la tête déraille, puis la vraie forme). */
    public static void beginReveal(Entity walker) {
        Object c = skinWalker(walker);
        call(c, SWC, "setBeginReveal", boolean.class, true);
        call(c, SWC, "sync", null, null);
    }

    private static MethodHandle handle(String key, java.util.function.Supplier<MethodHandle> make) {
        MethodHandle h = CACHE.get(key);
        if (h == null) {
            h = make.get();
            if (h != null) CACHE.put(key, h);
        }
        return h;
    }

    private static MethodHandle noClipGetter() {
        return handle(PC + "#shouldNoClip", () -> {
            try { return LOOKUP.findVirtual(cls(PC), "shouldNoClip", MethodType.methodType(boolean.class)); } catch (Throwable t) { return null; }
        });
    }

    /** Le joueur traverse-t-il les blocs (le passe-muraille du mod) ? */
    public static boolean isNoClip(Object player) {
        Object pc = player(player);
        MethodHandle h = noClipGetter();
        if (pc == null || h == null) return false;
        try { return (boolean) h.invoke(pc); } catch (Throwable t) { return false; }
    }

    /** Active ou coupe le passe-muraille du mod (le joueur s'enfonce dans le sol). Rien n'est envoyé s'il est déjà dans cet état. */
    public static void setNoClip(Object player, boolean on) {
        Object pc = player(player);
        if (pc == null || isNoClip(player) == on) return;
        call(pc, PC, "setShouldNoClip", boolean.class, on);
        call(pc, PC, "sync", null, null);
    }

    /**
     * Le mod envoie de lui-même au Level 0 un joueur resté 40 ticks dans un mur du monde normal, et vide alors son
     * inventaire. Pendant notre chute, on garde son compteur sous ce seuil.
     */
    public static void holdSuffocation(Object player, int max) {
        Object pc = player(player);
        if (pc == null) return;
        MethodHandle get = handle(PC + "#suffocationTimer:get", () -> {
            try { return LOOKUP.findGetter(cls(PC), "suffocationTimer", int.class); } catch (Throwable t) { return null; }
        });
        MethodHandle set = handle(PC + "#suffocationTimer:set", () -> {
            try { return LOOKUP.findSetter(cls(PC), "suffocationTimer", int.class); } catch (Throwable t) { return null; }
        });
        if (get == null || set == null) return;
        try {
            if ((int) get.invoke(pc) > max) set.invoke(pc, max);
        } catch (Throwable ignored) {
            // autre version du mod : rien à retenir
        }
    }

    private static boolean getBool(Object player, String method) {
        Object pc = player(player);
        if (pc == null) return false;
        MethodHandle h = handle(PC + "#" + method, () -> {
            try { return LOOKUP.findVirtual(cls(PC), method, MethodType.methodType(boolean.class)); } catch (Throwable t) { return null; }
        });
        if (h == null) return false;
        try { return (boolean) h.invoke(pc); } catch (Throwable t) { return false; }
    }

    private static void setBool(Object player, String method, boolean value) {
        Object pc = player(player);
        if (pc == null) return;
        call(pc, PC, method, boolean.class, value);
        call(pc, PC, "sync", null, null);
    }

    /** La lampe torche du mod (touche à bascule) est-elle allumée ? */
    public static boolean isFlashLightOn(Object player) {
        return getBool(player, "isFlashLightOn");
    }

    public static void setFlashLight(Object player, boolean on) {
        if (isFlashLightOn(player) != on) setBool(player, "setFlashLightOn", on);
    }

    /** La cinématique d'arrivée du mod (chute dans le Level 0, réveil au sol). Le jeu du joueur la remet à faux à la fin. */
    public static boolean isDoingCutscene(Object player) {
        return getBool(player, "isDoingCutscene");
    }

    public static void setCutscene(Object player, boolean on) {
        setBool(player, "setDoingCutscene", on);
    }

    /** L'événement en cours dans ce niveau (coupure, grésillement, interphone, musique), ou null. */
    public static Object activeEvent(Object world) {
        Object we = worldEvents(world);
        if (we == null) return null;
        MethodHandle h = handle(WE + "#getActiveEvent", () -> {
            try { return LOOKUP.findVirtual(cls(WE), "getActiveEvent", MethodType.methodType(cls("com.sp.world.events.AbstractEvent"))); } catch (Throwable t) { return null; }
        });
        if (h == null) return null;
        try { return h.invoke(we); } catch (Throwable t) { return null; }
    }

    /** Lance tout de suite un événement du mod dans ce niveau (déjà initialisé), à la place du tirage au sort. */
    public static boolean startEvent(Object world, Object event) {
        Object we = worldEvents(world);
        if (we == null || event == null) return false;
        try {
            call(we, WE, "setActiveEvent", cls("com.sp.world.events.AbstractEvent"), event);
            LOOKUP.findSetter(cls(WE), "ticks", int.class).invoke(we, 0);
            return true;
        } catch (Throwable t) {
            TakumaBackrooms.LOGGER.warn("Impossible de lancer un événement du mod", t);
            return false;
        }
    }

    public static boolean isInTrueForm(Entity walker) {
        Object c = skinWalker(walker);
        if (c == null) return false;
        try {
            return (boolean) LOOKUP.findVirtual(cls(SWC), "isInTrueForm", MethodType.methodType(boolean.class)).invoke(c);
        } catch (Throwable t) {
            return false;
        }
    }
}

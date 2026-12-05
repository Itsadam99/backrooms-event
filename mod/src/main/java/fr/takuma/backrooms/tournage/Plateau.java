package fr.takuma.backrooms.tournage;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.takuma.backrooms.TakumaBackrooms;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Le plateau de tournage (le lobby) et la cinématique d'intro, lus dans assets/takuma-backrooms/tournage/plateau.json.
 * Ce fichier est écrit par tools/tournage/gen_plateau.py ; l'aperçu tools/tournage/animatique.html lit le même.
 * Coordonnées relatives à l'origine du plateau (y = 0 au niveau du sol). Lacet comme Minecraft (0 = sud, 180 = nord).
 */
public final class Plateau {
    public static final String WORLD = "takuma-backrooms:plateau";

    /**
     * Une clé : temps, position, lacet, tangage, roulis, champ de vision, pose (figurants). {@code lin} : le trajet
     * jusqu'à la clé suivante se fait à vitesse constante (une chute) au lieu de ralentir aux deux bouts.
     */
    public record Key(double t, double x, double y, double z, float yaw, float pitch, float roll, float fov, String pose, boolean lin, String look) {}

    /**
     * Un figurant : sa place au lobby (idle), ou sa boucle d'activité au lobby (loop, sur period secondes), et ses
     * déplacements pendant la cinématique (track). « look » : ce qu'il regarde (cam, l'id d'un figurant, ou x,y,z).
     */
    public record Figurant(String id, String skin, String item, Key idle, List<Key> track, List<Key> loop, double period) {}

    public record Line(double t, double end, String who, String text) {}

    public record Sound(double t, String id, float vol, float pitch) {}

    public record Effect(double t, double end, String fx) {}

    public record Box(int x0, int y0, int z0, int x1, int y1, int z1, String block) {}

    public record Sign(int x, int y, int z, int rot, List<String> lines) {}

    /** Un objet du décor en 3D (models/deco/<model>.json), affiché par le jeu : place, lacet, taille, allumé ou non. */
    public record Prop(String model, double x, double y, double z, float yaw, float scale, boolean bright, float radius, float height) {}

    public final int[] origin;
    public final double[] spawn;
    public final float spawnYaw;
    public final int[] wallFrom, wallTo;
    public final List<Box> boxes = new ArrayList<>();
    public final List<Sign> signs = new ArrayList<>();
    public final List<Prop> props = new ArrayList<>();
    public final List<Figurant> figurants = new ArrayList<>();
    public final List<Key> camera;
    public final List<Line> subtitles = new ArrayList<>();
    /** Les répliques de l'arrivée au Level 0 (temps comptés depuis le début de l'arrivée). */
    public final List<Line> landingLines = new ArrayList<>();
    public final List<Sound> sounds;
    public final List<Effect> effects;
    public final double teleportAt;
    public final double landingStart, landingLength;
    public final List<Key> landingCamera;
    public final List<Sound> landingSounds;
    public final List<Effect> landingEffects;
    public final String stamp;
    /** Le « REC » remplace « PLAY » à ce moment ; l'image du plateau est coupée (neige) à partir de cutAt. */
    public final double recAt, cutAt;
    /** Zones vidées avant de reconstruire le décor (x0, y0, z0, x1, y1, z1). */
    public final List<int[]> clear = new ArrayList<>();

    private static Plateau instance;

    /** Le plateau, lu une fois. */
    public static Plateau get() {
        if (instance == null) {
            try (InputStream in = Plateau.class.getResourceAsStream("/assets/takuma-backrooms/tournage/plateau.json")) {
                instance = new Plateau(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
            } catch (Exception e) {
                TakumaBackrooms.LOGGER.error("plateau.json illisible", e);
                throw new IllegalStateException(e);
            }
        }
        return instance;
    }

    private static int[] ints(JsonArray a) {
        int[] r = new int[a.size()];
        for (int i = 0; i < r.length; i++) r[i] = a.get(i).getAsInt();
        return r;
    }

    private static double[] doubles(JsonArray a) {
        double[] r = new double[a.size()];
        for (int i = 0; i < r.length; i++) r[i] = a.get(i).getAsDouble();
        return r;
    }

    private static float f(JsonObject o, String k, float def) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsFloat() : def;
    }

    private static Key key(JsonObject o) {
        double[] p = doubles(o.getAsJsonArray("pos"));
        String look = null;
        if (o.has("look") && o.get("look").isJsonArray()) {
            double[] l = doubles(o.getAsJsonArray("look"));
            look = l[0] + "," + l[1] + "," + l[2];
        } else if (o.has("look") && !o.get("look").isJsonNull()) {
            look = o.get("look").getAsString();
        }
        return new Key(o.has("t") ? o.get("t").getAsDouble() : 0, p[0], p[1], p[2], f(o, "yaw", 0), f(o, "pitch", 0), f(o, "roll", 0), f(o, "fov", 70),
                o.has("pose") ? o.get("pose").getAsString() : "stand", o.has("lin") && o.get("lin").getAsBoolean(), look);
    }

    private static List<Key> keys(JsonArray a) {
        List<Key> r = new ArrayList<>();
        for (JsonElement e : a) r.add(key(e.getAsJsonObject()));
        return r;
    }

    private static void lines(JsonArray a, List<Line> out) {
        for (JsonElement e : a) {
            JsonObject o = e.getAsJsonObject();
            out.add(new Line(o.get("t").getAsDouble(), o.get("end").getAsDouble(), o.get("who").getAsString(), o.get("text").getAsString()));
        }
    }

    private static List<Sound> sounds(JsonArray a) {
        List<Sound> r = new ArrayList<>();
        for (JsonElement e : a) {
            JsonObject o = e.getAsJsonObject();
            r.add(new Sound(o.get("t").getAsDouble(), o.get("id").getAsString(), f(o, "vol", 1), f(o, "pitch", 1)));
        }
        return r;
    }

    private static List<Effect> effects(JsonArray a) {
        List<Effect> r = new ArrayList<>();
        for (JsonElement e : a) {
            JsonObject o = e.getAsJsonObject();
            r.add(new Effect(o.get("t").getAsDouble(), o.get("end").getAsDouble(), o.get("fx").getAsString()));
        }
        return r;
    }

    private Plateau(JsonObject j) {
        origin = ints(j.getAsJsonArray("origin"));
        JsonObject sp = j.getAsJsonObject("spawn");
        spawn = doubles(sp.getAsJsonArray("pos"));
        spawnYaw = sp.get("yaw").getAsFloat();
        JsonObject w = j.getAsJsonObject("wall");
        wallFrom = ints(w.getAsJsonArray("from"));
        wallTo = ints(w.getAsJsonArray("to"));
        for (JsonElement e : j.getAsJsonArray("boxes")) {
            JsonArray b = e.getAsJsonArray();
            boxes.add(new Box(b.get(0).getAsInt(), b.get(1).getAsInt(), b.get(2).getAsInt(), b.get(3).getAsInt(), b.get(4).getAsInt(), b.get(5).getAsInt(), b.get(6).getAsString()));
        }
        for (JsonElement e : j.getAsJsonArray("signs")) {
            JsonObject o = e.getAsJsonObject();
            int[] p = ints(o.getAsJsonArray("pos"));
            List<String> lines = new ArrayList<>();
            for (JsonElement l : o.getAsJsonArray("lines")) lines.add(l.getAsString());
            signs.add(new Sign(p[0], p[1], p[2], o.get("rot").getAsInt(), lines));
        }
        for (JsonElement e : j.getAsJsonArray("figurants")) {
            JsonObject o = e.getAsJsonObject();
            figurants.add(new Figurant(o.get("id").getAsString(), o.get("skin").getAsString(),
                    o.get("item").isJsonNull() ? null : o.get("item").getAsString(), key(o.getAsJsonObject("idle")), keys(o.getAsJsonArray("track")),
                    o.has("loop") ? keys(o.getAsJsonArray("loop")) : List.of(), o.has("period") ? o.get("period").getAsDouble() : 0));
        }
        camera = keys(j.getAsJsonArray("camera"));
        lines(j.getAsJsonArray("subtitles"), subtitles);
        sounds = sounds(j.getAsJsonArray("sounds"));
        effects = effects(j.getAsJsonArray("effects"));
        teleportAt = j.get("teleport_at").getAsDouble();
        JsonObject l = j.getAsJsonObject("landing");
        landingStart = l.get("start").getAsDouble();
        landingLength = l.get("length").getAsDouble();
        landingCamera = keys(l.getAsJsonArray("camera"));
        landingSounds = sounds(l.getAsJsonArray("sounds"));
        landingEffects = effects(l.getAsJsonArray("effects"));
        if (l.has("subtitles")) lines(l.getAsJsonArray("subtitles"), landingLines);
        stamp = j.get("stamp").getAsString();
        recAt = j.has("rec_at") ? j.get("rec_at").getAsDouble() : 1.4;
        cutAt = j.has("cut_at") ? j.get("cut_at").getAsDouble() : teleportAt - 0.2;
        if (j.has("clear")) for (JsonElement e : j.getAsJsonArray("clear")) clear.add(ints(e.getAsJsonArray()));
        if (j.has("props")) for (JsonElement e : j.getAsJsonArray("props")) {
            JsonObject o = e.getAsJsonObject();
            double[] pp = doubles(o.getAsJsonArray("pos"));
            props.add(new Prop(o.get("model").getAsString(), pp[0], pp[1], pp[2], f(o, "yaw", 180), f(o, "scale", 1),
                    o.has("bright") && o.get("bright").getAsBoolean(), f(o, "radius", 2), f(o, "height", 2)));
        }
    }

    /** Durée totale (secondes) entre le début de l'intro et la fin de l'arrivée au Level 0. */
    public double total() {
        return landingStart + landingLength;
    }

    // ------------------------------------------------------------------ lecture des clés (identique à l'aperçu)

    private static double ease(double u) {
        return u * u * (3 - 2 * u);
    }

    private static float lerpAngle(float a, float b, double e) {
        float d = ((b - a) % 360 + 540) % 360 - 180;
        return (float) (a + d * e);
    }

    /** L'état à l'instant t : interpolation lissée (ou à vitesse constante) entre les deux clés qui l'encadrent. */
    public static Key sample(List<Key> keys, double t) {
        if (t <= keys.get(0).t()) return keys.get(0);
        for (int i = 0; i < keys.size() - 1; i++) {
            Key a = keys.get(i), b = keys.get(i + 1);
            if (t <= b.t()) {
                double u = (t - a.t()) / Math.max(1e-6, b.t() - a.t());
                double e = a.lin() ? u : ease(u);
                return new Key(t, a.x() + (b.x() - a.x()) * e, a.y() + (b.y() - a.y()) * e, a.z() + (b.z() - a.z()) * e,
                        lerpAngle(a.yaw(), b.yaw(), e), (float) (a.pitch() + (b.pitch() - a.pitch()) * e),
                        (float) (a.roll() + (b.roll() - a.roll()) * e), (float) (a.fov() + (b.fov() - a.fov()) * e), a.pose(), a.lin(), a.look());
            }
        }
        return keys.get(keys.size() - 1);
    }

    /** Tremblé de caméra à l'épaule : x, y, lacet, tangage. */
    public static double[] shake(double t) {
        return new double[]{0.012 * Math.sin(t * 1.7) + 0.006 * Math.sin(t * 4.3), 0.010 * Math.sin(t * 2.3 + 1),
                0.35 * Math.sin(t * 1.1) + 0.15 * Math.sin(t * 3.7), 0.25 * Math.sin(t * 1.3 + 2)};
    }
}

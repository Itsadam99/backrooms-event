package fr.takuma.backrooms.game;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Les énigmes d'une escouade. Chaque escouade a ses propres solutions : une info venue d'une autre escouade
 * peut donc être vraie, fausse ou bonne pour quelqu'un d'autre.
 */
public class SquadPuzzle {
    // Level 0 · le code de l'interphone : 4 symboles numérotés (le caméraman les trouve), un ordre (la radio l'entend).
    public int[] symbols = new int[4];     // symbole n°1..4 de l'escouade (index dans HiddenSymbolBlock.SYMBOLS)
    public int[] order = new int[4];       // ordre d'entrée, en numéros de symbole (0..3)
    public boolean[] symbolKnown = new boolean[4];
    public boolean orderKnown;
    public List<Integer> entered = new ArrayList<>();
    public boolean solved0;

    // Level 1 · le tableau électrique : 3 boîtiers (I, II, III) à réparer dans un ordre.
    public int[] fuseOrder = new int[3];   // numéros 1..3
    public List<Integer> fusePressed = new ArrayList<>();
    public boolean solved1;

    // Level 2 · le message coupé : 3 cassettes à écouter.
    public boolean[] heard = new boolean[3];
    public int found;                      // cassettes déjà sorties des caisses
    public boolean solved2;

    public static SquadPuzzle generate(Random random) {
        SquadPuzzle p = new SquadPuzzle();
        List<Integer> pool = new ArrayList<>();
        for (int i = 0; i < 16; i++) pool.add(i);
        Collections.shuffle(pool, new java.util.Random(random.nextLong()));
        for (int i = 0; i < 4; i++) p.symbols[i] = pool.get(i);
        List<Integer> ord = new ArrayList<>(List.of(0, 1, 2, 3));
        Collections.shuffle(ord, new java.util.Random(random.nextLong()));
        for (int i = 0; i < 4; i++) p.order[i] = ord.get(i);
        List<Integer> fo = new ArrayList<>(List.of(1, 2, 3));
        Collections.shuffle(fo, new java.util.Random(random.nextLong()));
        for (int i = 0; i < 3; i++) p.fuseOrder[i] = fo.get(i);
        return p;
    }

    /** Le code complet, en symboles, dans l'ordre d'entrée. */
    public int[] code() {
        int[] c = new int[4];
        for (int i = 0; i < 4; i++) c[i] = symbols[order[i]];
        return c;
    }

    public static String roman(int n) {
        return switch (n) { case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; default -> String.valueOf(n); };
    }

    NbtCompound write() {
        NbtCompound n = new NbtCompound();
        n.putIntArray("Symbols", symbols);
        n.putIntArray("Order", order);
        n.putIntArray("FuseOrder", fuseOrder);
        int known = 0;
        for (int i = 0; i < 4; i++) if (symbolKnown[i]) known |= 1 << i;
        n.putInt("Known", known);
        n.putBoolean("OrderKnown", orderKnown);
        n.putBoolean("S0", solved0);
        n.putBoolean("S1", solved1);
        n.putBoolean("S2", solved2);
        int h = 0;
        for (int i = 0; i < 3; i++) if (heard[i]) h |= 1 << i;
        n.putInt("Heard", h);
        n.putInt("Found", found);
        return n;
    }

    static SquadPuzzle read(NbtCompound n) {
        SquadPuzzle p = new SquadPuzzle();
        int[] s = n.getIntArray("Symbols"), o = n.getIntArray("Order"), f = n.getIntArray("FuseOrder");
        if (s.length == 4) p.symbols = s;
        if (o.length == 4) p.order = o;
        if (f.length == 3) p.fuseOrder = f;
        int known = n.getInt("Known");
        for (int i = 0; i < 4; i++) p.symbolKnown[i] = (known & (1 << i)) != 0;
        p.orderKnown = n.getBoolean("OrderKnown");
        p.solved0 = n.getBoolean("S0");
        p.solved1 = n.getBoolean("S1");
        p.solved2 = n.getBoolean("S2");
        int h = n.getInt("Heard");
        for (int i = 0; i < 3; i++) p.heard[i] = (h & (1 << i)) != 0;
        p.found = n.getInt("Found");
        return p;
    }
}

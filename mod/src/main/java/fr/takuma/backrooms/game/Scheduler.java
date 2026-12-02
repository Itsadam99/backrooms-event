package fr.takuma.backrooms.game;

import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

/** Petites tâches différées, exécutées sur le thread du serveur (animation de départ, etc.). */
public final class Scheduler {
    private record Task(long at, Consumer<MinecraftServer> action) {}

    private static final List<Task> TASKS = new ArrayList<>();
    private static long now;

    private Scheduler() {}

    public static void later(int ticks, Consumer<MinecraftServer> action) {
        TASKS.add(new Task(now + ticks, action));
    }

    public static void tick(MinecraftServer server) {
        now++;
        if (TASKS.isEmpty()) return;
        List<Task> due = new ArrayList<>();
        for (Iterator<Task> it = TASKS.iterator(); it.hasNext(); ) {
            Task t = it.next();
            if (t.at <= now) { due.add(t); it.remove(); }
        }
        for (Task t : due) t.action.accept(server);
    }
}

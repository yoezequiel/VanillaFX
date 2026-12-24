package dev.vanillafx.scene;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Compara lo que el jugador ya ve con lo que deberia ver. Logica pura, sin Bukkit. */
public final class SceneDiff {
    public record Result(List<Spec> spawn, List<Spec> update, List<String> remove) {
    }

    private SceneDiff() {
    }

    /** Deja como mucho {@code cap} entidades, priorizando las mas cercanas al jugador. */
    public static Map<String, Spec> limit(List<Spec> desired, int cap, double px, double py, double pz) {
        List<Spec> sorted = new ArrayList<>(desired);
        sorted.sort(Comparator.<Spec>comparingDouble(s -> s.distanceSquared(px, py, pz))
                .thenComparing(Spec::key));
        Map<String, Spec> out = new LinkedHashMap<>();
        for (Spec s : sorted) {
            if (out.size() >= cap) {
                break;
            }
            out.put(s.key(), s);
        }
        return out;
    }

    public static Result diff(Map<String, Spec> current, Map<String, Spec> wanted) {
        List<Spec> spawn = new ArrayList<>();
        List<Spec> update = new ArrayList<>();
        List<String> remove = new ArrayList<>();
        for (String key : current.keySet()) {
            if (!wanted.containsKey(key)) {
                remove.add(key);
            }
        }
        for (Spec s : wanted.values()) {
            Spec old = current.get(s.key());
            if (old == null) {
                spawn.add(s);
            } else if (old.hitbox() != s.hitbox()) {
                remove.add(s.key());
                spawn.add(s);
            } else if (!old.equals(s)) {
                update.add(s);
            }
        }
        return new Result(spawn, update, remove);
    }
}

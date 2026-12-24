package dev.vanillafx.scene;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Lo que un jugador concreto tiene ahora mismo en su cliente. */
public final class Scene {
    private final PacketRenderer renderer;
    private final Map<String, Spec> shown = new HashMap<>();
    private final Map<String, Integer> ids = new HashMap<>();
    private final Map<Integer, String> keys = new HashMap<>();

    public Scene(PacketRenderer renderer) {
        this.renderer = renderer;
    }

    public void apply(Player player, List<Spec> desired, int cap) {
        Location eye = player.getLocation();
        Map<String, Spec> wanted = SceneDiff.limit(desired, cap, eye.getX(), eye.getY(), eye.getZ());
        SceneDiff.Result diff = SceneDiff.diff(shown, wanted);

        int[] gone = new int[diff.remove().size()];
        for (int i = 0; i < gone.length; i++) {
            String key = diff.remove().get(i);
            gone[i] = ids.remove(key);
            keys.remove(gone[i]);
            shown.remove(key);
        }
        renderer.destroy(player, gone);

        for (Spec s : diff.update()) {
            renderer.update(player, ids.get(s.key()), shown.put(s.key(), s), s);
        }
        for (Spec s : diff.spawn()) {
            int id = renderer.newEntityId();
            ids.put(s.key(), id);
            keys.put(id, s.key());
            shown.put(s.key(), s);
            renderer.spawn(player, id, s);
        }
    }

    public boolean contains(String key) {
        return shown.containsKey(key);
    }

    public String keyOf(int entityId) {
        return keys.get(entityId);
    }

    public int size() {
        return shown.size();
    }

    public void clear(Player player) {
        renderer.destroy(player, ids.values().stream().mapToInt(Integer::intValue).toArray());
        forget();
    }

    /** El cliente ya descarto las entidades (cambio de mundo, respawn, desconexion). */
    public void forget() {
        shown.clear();
        ids.clear();
        keys.clear();
    }
}

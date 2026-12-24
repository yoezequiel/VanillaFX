package dev.vanillafx.module;

import dev.vanillafx.Feature;
import dev.vanillafx.VanillaFXPlugin;
import dev.vanillafx.scene.Quat;
import dev.vanillafx.scene.Scene;
import dev.vanillafx.scene.Spec;
import dev.vanillafx.scene.Vec;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Items del suelo acostados. La entidad real se oculta con hideEntity (el servidor deja de
 * enviar sus paquetes a ese jugador) y se muestra un ItemDisplay en su lugar.
 * La recogida sigue siendo 100% vanilla.
 */
public final class ItemsModule implements Module {
    private final VanillaFXPlugin plugin;
    /** viewer -> (clave del display -> item real) */
    private final Map<UUID, Map<String, Item>> candidates = new HashMap<>();
    private final Map<UUID, Map<String, Item>> hidden = new HashMap<>();

    public ItemsModule(VanillaFXPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public Feature feature() {
        return Feature.ITEMS;
    }

    @Override
    public void collect(Player viewer, List<Spec> out) {
        double r = plugin.radius();
        Map<String, Item> found = new HashMap<>();
        for (Entity entity : viewer.getNearbyEntities(r, r, r)) {
            // Lanzados o en agua se ven como en vanilla hasta que se posan.
            if (entity instanceof Item item && item.isOnGround() && !item.isDead()) {
                String key = "item:" + item.getUniqueId();
                found.put(key, item);
                out.add(spec(key, item));
            }
        }
        candidates.put(viewer.getUniqueId(), found);
    }

    /** Se llama tras aplicar la escena: solo se ocultan los items que entraron en el limite. */
    public void sync(Player viewer, Scene scene) {
        Map<String, Item> found = candidates.getOrDefault(viewer.getUniqueId(), Map.of());
        Map<String, Item> current = hidden.computeIfAbsent(viewer.getUniqueId(), k -> new HashMap<>());
        for (Iterator<Map.Entry<String, Item>> it = current.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Item> entry = it.next();
            if (!scene.contains(entry.getKey())) {
                show(viewer, entry.getValue());
                it.remove();
            }
        }
        found.forEach((key, item) -> {
            if (scene.contains(key) && current.putIfAbsent(key, item) == null) {
                viewer.hideEntity(plugin, item);
            }
        });
    }

    @Override
    public void release(Player viewer) {
        candidates.remove(viewer.getUniqueId());
        Map<String, Item> current = hidden.remove(viewer.getUniqueId());
        if (current != null) {
            current.values().forEach(item -> show(viewer, item));
        }
    }

    private void show(Player viewer, Item item) {
        // Siempre se revierte, aunque el item ya no exista, para no dejar el registro en Bukkit.
        viewer.showEntity(plugin, item);
    }

    private Spec spec(String key, Item item) {
        ItemStack stack = item.getItemStack().clone();
        stack.setAmount(1);
        Material type = stack.getType();
        Location at = item.getLocation();
        double yaw = Math.floorMod(item.getUniqueId().hashCode(), 360);
        // Un poco de altura distinta por item evita el z-fighting entre items apilados.
        double jitter = Math.floorMod(item.getUniqueId().getLeastSignificantBits(), 8L) * 0.001;
        if (type.isBlock() && type.isSolid()) {
            float s = 0.5f;
            return Spec.display(key, stack, at.getX(), at.getY() + 0.125 + jitter, at.getZ(),
                    Vec.all(s), Quat.rotY(yaw), 4);
        }
        return Spec.display(key, stack, at.getX(), at.getY() + 0.02 + jitter, at.getZ(),
                Vec.all(0.45f), Quat.rotY(yaw).mul(Quat.rotX(90)), 4);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        plugin.refreshSoon();
    }
}

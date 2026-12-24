package dev.vanillafx.module;

import dev.vanillafx.VanillaFXPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Luz dinamica: un bloque LIGHT que solo existe en el cliente del jugador.
 * Corre en el hilo principal (leer bloques desde otro hilo no es seguro) y es O(jugadores).
 */
public final class LightModule {
    private record Light(Block block, int level, int sentAt) {
    }

    private final VanillaFXPlugin plugin;
    private final Map<Material, Integer> levels = new EnumMap<>(Material.class);
    private final Map<UUID, Light> lights = new HashMap<>();

    public LightModule(VanillaFXPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        levels.clear();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("luces");
        if (section == null) {
            return;
        }
        for (String name : section.getKeys(false)) {
            Material material = Material.matchMaterial(name);
            if (material != null) {
                levels.put(material, Math.max(1, Math.min(15, section.getInt(name))));
            }
        }
    }

    public void update(Player player) {
        int level = Math.max(
                levels.getOrDefault(player.getInventory().getItemInMainHand().getType(), 0),
                levels.getOrDefault(player.getInventory().getItemInOffHand().getType(), 0));
        Block block = player.getEyeLocation().getBlock();
        Material type = block.getType();
        boolean water = type == Material.WATER && block.getBlockData() instanceof Levelled w && w.getLevel() == 0;
        if (level == 0 || !(type.isAir() || water)) {
            clear(player);
            return;
        }
        Light old = lights.get(player.getUniqueId());
        // Se reenvia cada 2 s por si el servidor mando el bloque real encima.
        if (old != null && old.block.equals(block) && old.level == level && plugin.tick() - old.sentAt < 40) {
            return;
        }
        if (old != null && !old.block.equals(block)) {
            restore(player, old.block);
        }
        BlockData data = Bukkit.createBlockData(Material.LIGHT);
        ((Levelled) data).setLevel(level);
        ((Waterlogged) data).setWaterlogged(water);
        player.sendBlockChange(block.getLocation(), data);
        lights.put(player.getUniqueId(), new Light(block, level, plugin.tick()));
    }

    public void clear(Player player) {
        Light old = lights.remove(player.getUniqueId());
        if (old != null) {
            restore(player, old.block);
        }
    }

    public void forget(Player player) {
        lights.remove(player.getUniqueId());
    }

    public boolean has(UUID id) {
        return lights.containsKey(id);
    }

    private void restore(Player player, Block block) {
        Location at = block.getLocation();
        if (block.getWorld() == player.getWorld()
                && block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
            player.sendBlockChange(at, block.getBlockData());
        }
    }
}

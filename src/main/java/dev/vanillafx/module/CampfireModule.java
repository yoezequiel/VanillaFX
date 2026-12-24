package dev.vanillafx.module;

import dev.vanillafx.Feature;
import dev.vanillafx.PackModels;
import dev.vanillafx.VanillaFXPlugin;
import dev.vanillafx.scene.Quat;
import dev.vanillafx.scene.Spec;
import dev.vanillafx.scene.Vec;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Campfire;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Asador sobre las fogatas encendidas con la comida real girando. */
public final class CampfireModule implements Module {
    private record Key(World world, int x, int z) {
    }

    private record Cached(int tick, List<Block> campfires) {
    }

    private final VanillaFXPlugin plugin;
    /** Posiciones de fogatas por chunk, para no recorrer los tile entities en cada refresco. */
    private final Map<Key, Cached> cache = new HashMap<>();

    public CampfireModule(VanillaFXPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public Feature feature() {
        return Feature.FOGATAS;
    }

    @Override
    public void collect(Player viewer, List<Spec> out) {
        double radius = plugin.radius();
        Location at = viewer.getLocation();
        World world = viewer.getWorld();
        int reach = (int) Math.ceil(radius / 16);
        int cx = at.getBlockX() >> 4, cz = at.getBlockZ() >> 4;
        for (int x = cx - reach; x <= cx + reach; x++) {
            for (int z = cz - reach; z <= cz + reach; z++) {
                if (!world.isChunkLoaded(x, z)) {
                    continue;
                }
                for (Block block : campfires(world, x, z)) {
                    if (block.getLocation().distanceSquared(at) <= radius * radius) {
                        render(viewer, block, out);
                    }
                }
            }
        }
    }

    private List<Block> campfires(World world, int x, int z) {
        int now = plugin.tick();
        Key key = new Key(world, x, z);
        Cached cached = cache.get(key);
        if (cached != null && now - cached.tick < 40) {
            return cached.campfires;
        }
        Chunk chunk = world.getChunkAt(x, z);
        List<Block> found = new ArrayList<>();
        for (BlockState state : chunk.getTileEntities(
                b -> b.getType().name().endsWith("CAMPFIRE"), false)) {
            found.add(state.getBlock());
        }
        cache.put(key, new Cached(now, found));
        return found;
    }

    private void render(Player viewer, Block block, List<Spec> out) {
        if (!(block.getBlockData() instanceof org.bukkit.block.data.type.Campfire data) || !data.isLit()
                || !(block.getState() instanceof Campfire campfire)) {
            return;
        }
        List<ItemStack> food = new ArrayList<>();
        for (int i = 0; i < campfire.getSize(); i++) {
            ItemStack item = campfire.getItem(i);
            if (item != null && !item.getType().isAir()) {
                food.add(item);
            }
        }
        if (food.isEmpty()) {
            return;
        }
        String base = "fire:" + block.getX() + "," + block.getY() + "," + block.getZ();
        double x = block.getX() + 0.5, y = block.getY() + 0.85, z = block.getZ() + 0.5;
        if (plugin.packs().isLoaded(viewer.getUniqueId())) {
            out.add(Spec.display(base + ":spit", PackModels.of(PackModels.SPIT), x, y - 0.1, z,
                    Vec.all(1f), Quat.IDENTITY, 0));
        }
        // Un fotograma clave por segundo; el cliente interpola los 20 ticks intermedios.
        double angle = plugin.tick() / 20 % 4 * 90;
        for (int i = 0; i < food.size(); i++) {
            double offset = (i - (food.size() - 1) / 2.0) * 0.2;
            out.add(Spec.display(base + ":" + i, food.get(i), x + offset, y, z,
                    Vec.all(0.3f), Quat.rotX(angle).mul(Quat.rotY(90)), 20));
        }
    }

    public void prune() {
        int now = plugin.tick();
        cache.values().removeIf(c -> now - c.tick > 200);
    }
}

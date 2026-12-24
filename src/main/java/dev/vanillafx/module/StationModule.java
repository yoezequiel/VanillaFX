package dev.vanillafx.module;

import dev.vanillafx.Feature;
import dev.vanillafx.PackModels;
import dev.vanillafx.VanillaFXPlugin;
import dev.vanillafx.scene.Quat;
import dev.vanillafx.scene.Spec;
import dev.vanillafx.scene.Vec;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Muestra sobre yunques y mesas de crafteo lo que hay en su GUI, y anima un martillo al
 * fabricar. Los items nunca salen del inventario vanilla.
 */
public final class StationModule implements Module {
    private record Station(Block block, Inventory inventory) {
    }

    private static final class Strike {
        boolean down;
    }

    private final VanillaFXPlugin plugin;
    private final Map<UUID, Station> stations = new HashMap<>();
    private final Map<Block, Strike> strikes = new HashMap<>();

    public StationModule(VanillaFXPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public Feature feature() {
        return Feature.ESTACIONES;
    }

    @Override
    public void collect(Player viewer, List<Spec> out) {
        double r2 = plugin.radius() * plugin.radius();
        for (Iterator<Map.Entry<UUID, Station>> it = stations.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Station> entry = it.next();
            Player user = Bukkit.getPlayer(entry.getKey());
            if (user == null) {
                it.remove();
                continue;
            }
            Station station = entry.getValue();
            if (near(viewer, station.block, r2)) {
                contents(entry.getKey(), station, out);
            }
        }
        strikes.forEach((block, strike) -> {
            if (near(viewer, block, r2)) {
                ItemStack hammer = plugin.packs().isLoaded(viewer.getUniqueId())
                        ? PackModels.of(PackModels.HAMMER) : new ItemStack(Material.IRON_PICKAXE);
                out.add(Spec.display("hammer:" + block.getX() + "," + block.getY() + "," + block.getZ(),
                        hammer, block.getX() + 0.5, block.getY() + 1.35, block.getZ() + 0.5,
                        Vec.all(0.55f), Quat.rotZ(strike.down ? 80 : -35), 3));
            }
        });
    }

    private static boolean near(Player viewer, Block block, double r2) {
        return block.getWorld() == viewer.getWorld()
                && block.getLocation().distanceSquared(viewer.getLocation()) <= r2;
    }

    private void contents(UUID user, Station station, List<Spec> out) {
        boolean anvil = station.inventory.getType() == InventoryType.ANVIL;
        // Mesa: huecos 1..9 (0 es el resultado). Yunque: huecos 0 y 1.
        int first = anvil ? 0 : 1;
        int count = anvil ? 2 : 9;
        Block b = station.block;
        for (int i = 0; i < count; i++) {
            ItemStack item = station.inventory.getItem(first + i);
            if (item == null || item.getType().isAir()) {
                continue;
            }
            ItemStack icon = item.clone();
            icon.setAmount(1);
            double x = b.getX() + 0.5 + (anvil ? (i - 0.5) * 0.35 : (i % 3 - 1) * 0.26);
            double z = b.getZ() + 0.5 + (anvil ? 0 : (i / 3 - 1) * 0.26);
            boolean solid = icon.getType().isBlock() && icon.getType().isSolid();
            out.add(Spec.display("station:" + user + ":" + i, icon, x,
                    b.getY() + (solid ? 1.06 : 1.02), z,
                    Vec.all(solid ? 0.22f : anvil ? 0.4f : 0.22f),
                    solid ? Quat.IDENTITY : Quat.rotX(90), 4));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        Inventory inv = event.getInventory();
        InventoryType type = inv.getType();
        if (type != InventoryType.ANVIL && type != InventoryType.WORKBENCH) {
            return;
        }
        Location at = inv.getLocation();
        if (at == null || at.getWorld() == null) {
            return;
        }
        Block block = at.getBlock();
        boolean real = type == InventoryType.ANVIL
                ? block.getType().name().endsWith("ANVIL") : block.getType() == Material.CRAFTING_TABLE;
        if (real) {
            stations.put(event.getPlayer().getUniqueId(), new Station(block, inv));
            plugin.refreshSoon();
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (stations.remove(event.getPlayer().getUniqueId()) != null) {
            plugin.refreshSoon();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        Station station = stations.get(event.getWhoClicked().getUniqueId());
        if (station == null) {
            return;
        }
        plugin.refreshSoon();
        int result = station.inventory.getType() == InventoryType.ANVIL ? 2 : 0;
        ItemStack output = station.inventory.getItem(result);
        if (event.getRawSlot() != result || output == null || output.getType().isAir()) {
            return;
        }
        ItemStack[] before = snapshot(station.inventory, result);
        // Un tick despues: si los ingredientes bajaron, el crafteo/reparacion se completo.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (consumed(before, snapshot(station.inventory, result))) {
                strike(station.block);
            }
        });
    }

    private static ItemStack[] snapshot(Inventory inv, int result) {
        ItemStack[] contents = inv.getContents();
        ItemStack[] copy = new ItemStack[contents.length];
        for (int i = 0; i < contents.length; i++) {
            copy[i] = i == result || contents[i] == null ? null : contents[i].clone();
        }
        return copy;
    }

    private static boolean consumed(ItemStack[] before, ItemStack[] after) {
        for (int i = 0; i < before.length; i++) {
            if (before[i] != null && !before[i].getType().isAir()
                    && (after[i] == null || after[i].getAmount() < before[i].getAmount())) {
                return true;
            }
        }
        return false;
    }

    /** Tres fotogramas clave; el cliente interpola entre ellos. */
    private void strike(Block block) {
        if (strikes.containsKey(block)) {
            return;
        }
        Strike strike = new Strike();
        strikes.put(block, strike);
        plugin.refreshSoon();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            strike.down = true;
            plugin.refreshSoon();
        }, 3);
        Bukkit.getScheduler().runTaskLater(plugin, () -> impact(block), 7);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            strikes.remove(block);
            plugin.refreshSoon();
        }, 14);
    }

    private void impact(Block block) {
        Location at = block.getLocation().add(0.5, 1.1, 0.5);
        for (Player viewer : block.getWorld().getPlayers()) {
            if (plugin.active(viewer, Feature.ESTACIONES) && viewer.getLocation().distanceSquared(at) <= 256) {
                viewer.spawnParticle(Particle.CRIT, at, 12, 0.2, 0.05, 0.2, 0.15);
                viewer.playSound(at, "minecraft:block.anvil.land", 0.25f, 1.7f);
            }
        }
    }

    @Override
    public void release(Player viewer) {
        // Las estaciones abiertas siguen existiendo para los demas; se limpian al cerrar la GUI.
    }
}

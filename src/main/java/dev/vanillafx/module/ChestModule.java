package dev.vanillafx.module;

import dev.vanillafx.Access;
import dev.vanillafx.Feature;
import dev.vanillafx.VanillaFXPlugin;
import dev.vanillafx.scene.Quat;
import dev.vanillafx.scene.Spec;
import dev.vanillafx.scene.Vec;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.DoubleChestInventory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Contenido 3D de cofres abiertos y modo "sin GUI".
 * Los displays son proyecciones: el unico inventario es el del bloque real.
 */
public final class ChestModule implements Module {
    private static final class Session {
        final List<Block> blocks;
        final long expiresAt;

        Session(List<Block> blocks, long expiresAt) {
            this.blocks = blocks;
            this.expiresAt = expiresAt;
        }
    }

    private final VanillaFXPlugin plugin;
    private final Access access;
    /** Cofres abiertos con la GUI normal -> quienes la tienen abierta. */
    private final Map<Block, Set<UUID>> open = new HashMap<>();
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Map<UUID, Long> lastClick = new HashMap<>();

    public ChestModule(VanillaFXPlugin plugin, Access access) {
        this.plugin = plugin;
        this.access = access;
    }

    @Override
    public Feature feature() {
        return Feature.COFRES;
    }

    // ---- render ----

    @Override
    public void collect(Player viewer, List<Spec> out) {
        double r2 = plugin.radius() * plugin.radius();
        Set<Block> done = new HashSet<>();
        Session own = session(viewer);
        if (own != null) {
            for (Block block : own.blocks) {
                if (done.add(block)) {
                    render(block, true, out);
                }
            }
        }
        for (Block block : open.keySet()) {
            if (block.getWorld() == viewer.getWorld()
                    && block.getLocation().distanceSquared(viewer.getLocation()) <= r2 && done.add(block)) {
                render(block, false, out);
            }
        }
    }

    private void render(Block block, boolean clickable, List<Spec> out) {
        Inventory inv = inventory(block);
        if (inv == null) {
            return;
        }
        int fx = 0, fz = 1;
        if (block.getBlockData() instanceof Directional d) {
            fx = d.getFacing().getModX();
            fz = d.getFacing().getModZ();
        }
        double yaw = Math.toDegrees(Math.atan2(fx, fz));
        for (int slot = 0; slot < Math.min(27, inv.getSize()); slot++) {
            ItemStack item = inv.getItem(slot);
            if (item == null || item.getType().isAir()) {
                continue;
            }
            ItemStack icon = item.clone();
            icon.setAmount(1);
            double[] o = ChestLayout.offset(slot, fx, fz);
            double x = block.getX() + 0.5 + o[0], y = block.getY() + 0.66, z = block.getZ() + 0.5 + o[1];
            String base = "chest:" + block.getX() + "," + block.getY() + "," + block.getZ() + ":" + slot;
            boolean solid = icon.getType().isBlock() && icon.getType().isSolid();
            Quat rotation = solid ? Quat.rotY(yaw) : Quat.rotY(yaw).mul(Quat.rotX(90));
            out.add(Spec.display(base, icon, x, y, z, Vec.all(solid ? 0.14f : 0.12f), rotation, 4));
            if (clickable) {
                out.add(Spec.hitbox(base + ":hit", x, y - 0.04, z, 0.08f, 0.12f));
            }
        }
    }

    /** Inventario de ESTA mitad del cofre; null si no es un cofre legible. */
    private static Inventory inventory(Block block) {
        if (!block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)
                || !(block.getState() instanceof Chest chest)) {
            return null;
        }
        // Leer un cofre con loot pendiente lo generaria antes de tiempo.
        if (chest.getLootTable() != null) {
            return null;
        }
        return chest.getBlockInventory();
    }

    private static List<Block> halves(Block block) {
        List<Block> blocks = new ArrayList<>();
        BlockState state = block.getState();
        if (state instanceof Chest chest && chest.getInventory() instanceof DoubleChestInventory both) {
            Location left = both.getLeftSide().getLocation();
            Location right = both.getRightSide().getLocation();
            if (left != null && right != null) {
                blocks.add(left.getBlock());
                blocks.add(right.getBlock());
                return blocks;
            }
        }
        blocks.add(block);
        return blocks;
    }

    // ---- GUI vanilla ----

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player player) {
            end(player);
        }
        for (Block block : blocksOf(event.getInventory())) {
            open.computeIfAbsent(block, k -> new HashSet<>()).add(event.getPlayer().getUniqueId());
        }
        plugin.refreshSoon();
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        forgetViewer(event.getPlayer());
    }

    private void forgetViewer(HumanEntity who) {
        if (open.values().removeIf(viewers -> viewers.remove(who.getUniqueId()) && viewers.isEmpty())) {
            plugin.refreshSoon();
        }
    }

    private static List<Block> blocksOf(Inventory inventory) {
        InventoryHolder holder = inventory.getHolder();
        if (holder instanceof org.bukkit.block.DoubleChest both) {
            List<Block> blocks = new ArrayList<>();
            if (both.getLeftSide() instanceof Chest left) {
                blocks.add(left.getBlock());
            }
            if (both.getRightSide() instanceof Chest right) {
                blocks.add(right.getBlock());
            }
            return blocks;
        }
        return holder instanceof Chest chest ? List.of(chest.getBlock()) : List.of();
    }

    // ---- modo sin GUI ----

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        Block block = event.getClickedBlock();
        if (access.probing() || event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.getHand() != EquipmentSlot.HAND || block == null
                || event.useInteractedBlock() == Event.Result.DENY
                || !plugin.getConfig().getBoolean("cofres.direct-take", true)
                || !plugin.active(player, Feature.COFRES) || !player.isSneaking()
                || !player.getInventory().getItemInMainHand().getType().isAir()
                || !(block.getState() instanceof Chest chest)) {
            return;
        }
        Session current = sessions.get(player.getUniqueId());
        if (current != null && current.blocks.contains(block)) {
            event.setCancelled(true);
            end(player);
            return;
        }
        // Cofres bloqueados, con loot sin generar o tapados: que actue vanilla.
        if (chest.isLocked() || inventory(block) == null) {
            return;
        }
        List<Block> blocks = halves(block);
        for (Block half : blocks) {
            if (half.getRelative(0, 1, 0).getType().isOccluding() || inventory(half) == null) {
                return;
            }
        }
        event.setCancelled(true);
        end(player);
        long seconds = plugin.getConfig().getLong("cofres.session-seconds", 30);
        sessions.put(player.getUniqueId(), new Session(blocks, System.currentTimeMillis() + seconds * 1000));
        chest.open();
        plugin.refreshSoon();
    }

    /** Sesion vigente, cerrandola si ya no tiene sentido. */
    private Session session(Player player) {
        Session s = sessions.get(player.getUniqueId());
        if (s == null) {
            return null;
        }
        Block first = s.blocks.get(0);
        if (System.currentTimeMillis() > s.expiresAt || first.getWorld() != player.getWorld()
                || first.getLocation().add(0.5, 0.5, 0.5).distanceSquared(player.getLocation()) > 36
                || !(first.getState() instanceof Chest)) {
            end(player);
            return null;
        }
        return s;
    }

    private void end(Player player) {
        Session s = sessions.remove(player.getUniqueId());
        if (s == null) {
            return;
        }
        Block first = s.blocks.get(0);
        boolean shared = sessions.values().stream().anyMatch(o -> o.blocks.contains(first));
        if (!shared && first.getWorld().isChunkLoaded(first.getX() >> 4, first.getZ() >> 4)
                && first.getState() instanceof Chest chest) {
            chest.close();
        }
        plugin.refreshSoon();
    }

    @Override
    public void release(Player viewer) {
        end(viewer);
        lastClick.remove(viewer.getUniqueId());
    }

    /** Click sobre la hitbox de un hueco. Corre en el hilo principal. */
    public void click(Player player, String key) {
        if (!key.startsWith("chest:") || !key.endsWith(":hit")) {
            return;
        }
        long now = System.currentTimeMillis();
        Long last = lastClick.put(player.getUniqueId(), now);
        if (last != null && now - last < 200) {
            return;
        }
        Session s = session(player);
        if (s == null) {
            return;
        }
        String[] parts = key.split(":");
        String[] xyz = parts[1].split(",");
        Block block = player.getWorld().getBlockAt(Integer.parseInt(xyz[0]),
                Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]));
        int slot = Integer.parseInt(parts[2]);
        if (!s.blocks.contains(block) || !(block.getState() instanceof Chest chest) || chest.isLocked()) {
            return;
        }
        int fx = 0, fz = 1;
        if (block.getBlockData() instanceof Directional d) {
            fx = d.getFacing().getModX();
            fz = d.getFacing().getModZ();
        }
        double[] o = ChestLayout.offset(slot, fx, fz);
        Location target = block.getLocation().add(0.5 + o[0], 0.66, 0.5 + o[1]);
        if (!access.canUse(player, block, s.blocks, target)) {
            player.sendMessage(ChatColor.RED + "No puedes usar ese cofre.");
            end(player);
            return;
        }
        // Se vuelve a leer el inventario real despues de las comprobaciones.
        Inventory inv = inventory(block);
        if (inv == null) {
            return;
        }
        ItemStack item = inv.getItem(slot);
        if (item == null || item.getType().isAir()) {
            plugin.refreshSoon();
            return;
        }
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(item.clone());
        ItemStack rest = leftover.isEmpty() ? null : leftover.values().iterator().next();
        inv.setItem(slot, rest);
        if (rest == null || rest.getAmount() < item.getAmount()) {
            player.playSound(target, Sound.ENTITY_ITEM_PICKUP, 0.6f, 1.2f);
        }
        plugin.refreshSoon();
    }
}

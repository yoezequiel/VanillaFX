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
 * Contenido 3D de cofres abiertos. Con el modo activo, click derecho abre el cofre sin GUI:
 * click en un hueco saca, coloca o intercambia; click en el cofre guarda lo de la mano o lo cierra.
 * Los displays son proyecciones: el unico inventario es el del bloque real.
 */
public final class ChestModule implements Module {
    private static final class Session {
        final List<Block> blocks;
        long expiresAt;

        Session(List<Block> blocks) {
            this.blocks = blocks;
        }
    }

    private final VanillaFXPlugin plugin;
    private final Access access;
    /** Cofres abiertos con la GUI normal -> quienes la tienen abierta. */
    private final Map<Block, Set<UUID>> open = new HashMap<>();
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Map<UUID, Long> lastClick = new HashMap<>();
    /** Con el boton mantenido el cliente repite el click: evita abrir y cerrar en bucle. */
    private final Map<UUID, Long> lastBlockClick = new HashMap<>();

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
        Set<Block> others = new HashSet<>(open.keySet());
        sessions.values().forEach(s -> others.addAll(s.blocks));
        for (Block block : others) {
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
            double[] o = ChestLayout.offset(slot, fx, fz);
            double x = block.getX() + 0.5 + o[0], z = block.getZ() + 0.5 + o[1];
            double y = block.getY() + ChestLayout.ITEM_Y;
            String base = "chest:" + block.getX() + "," + block.getY() + "," + block.getZ() + ":" + slot;
            // Los huecos vacios tambien son clicables, para poder colocar.
            if (clickable) {
                out.add(Spec.hitbox(base + ":hit", x, block.getY() + ChestLayout.HITBOX_Y, z,
                        ChestLayout.HITBOX_WIDTH, ChestLayout.HITBOX_HEIGHT));
            }
            ItemStack item = inv.getItem(slot);
            if (empty(item)) {
                continue;
            }
            ItemStack icon = item.clone();
            icon.setAmount(1);
            boolean solid = icon.getType().isBlock() && icon.getType().isSolid();
            Quat rotation = solid ? Quat.rotY(yaw) : Quat.rotY(yaw).mul(Quat.rotX(90));
            out.add(Spec.display(base, icon, x, y, z, Vec.all(solid ? 0.14f : 0.12f), rotation, 4));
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
        if (access.probing() || event.getAction() != Action.RIGHT_CLICK_BLOCK || block == null
                || event.useInteractedBlock() == Event.Result.DENY
                || !plugin.getConfig().getBoolean("cofres.sin-gui", true)
                || !plugin.active(player, Feature.COFRES)
                || !(block.getState() instanceof Chest chest)) {
            return;
        }
        ItemStack held = player.getInventory().getItemInMainHand();
        // Igual que en vanilla: agachado con algo en la mano no se abre, se coloca (tolvas, carteles).
        if (player.isSneaking()
                && !(empty(held) && empty(player.getInventory().getItemInOffHand()))) {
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
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        long now = System.currentTimeMillis();
        Long last = lastBlockClick.put(player.getUniqueId(), now);
        if (last != null && now - last < 300) {
            return;
        }
        Session current = session(player);
        if (current != null && current.blocks.contains(block)) {
            if (empty(held)) {
                end(player);
            } else {
                store(player, current, block);
            }
            return;
        }
        end(player);
        Session opened = new Session(blocks);
        keepAlive(opened);
        sessions.put(player.getUniqueId(), opened);
        chest.open();
        plugin.refreshSoon();
    }

    /** Guarda lo de la mano donde quepa, empezando por la mitad clicada. */
    private void store(Player player, Session session, Block clicked) {
        List<Block> order = new ArrayList<>(session.blocks);
        order.remove(clicked);
        order.add(0, clicked);
        ItemStack rest = player.getInventory().getItemInMainHand().clone();
        int before = rest.getAmount();
        for (Block half : order) {
            Inventory inv = inventory(half);
            if (rest == null || inv == null) {
                continue;
            }
            Map<Integer, ItemStack> leftover = inv.addItem(rest.clone());
            rest = leftover.isEmpty() ? null : leftover.values().iterator().next();
        }
        player.getInventory().setItemInMainHand(rest);
        if (rest == null || rest.getAmount() < before) {
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.6f, 0.8f);
        }
        keepAlive(session);
        plugin.refreshSoon();
    }

    private void keepAlive(Session session) {
        long seconds = plugin.getConfig().getLong("cofres.session-seconds", 30);
        session.expiresAt = System.currentTimeMillis() + seconds * 1000;
    }

    private static boolean empty(ItemStack item) {
        return item == null || item.getType().isAir();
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
        lastBlockClick.remove(viewer.getUniqueId());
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
        Location target = block.getLocation().add(0.5 + o[0], ChestLayout.ITEM_Y, 0.5 + o[1]);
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
        keepAlive(s);
        transfer(player, inv, slot, target);
        plugin.refreshSoon();
    }

    /** Como un click en la GUI: sacar, colocar, apilar o intercambiar con la mano principal. */
    private void transfer(Player player, Inventory inv, int slot, Location at) {
        ItemStack item = inv.getItem(slot);
        ItemStack held = player.getInventory().getItemInMainHand();
        if (empty(held)) {
            if (empty(item)) {
                return;
            }
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(item.clone());
            ItemStack rest = leftover.isEmpty() ? null : leftover.values().iterator().next();
            inv.setItem(slot, rest);
        } else if (empty(item)) {
            inv.setItem(slot, held.clone());
            player.getInventory().setItemInMainHand(null);
        } else if (item.isSimilar(held)) {
            int moved = Math.min(held.getAmount(), item.getMaxStackSize() - item.getAmount());
            if (moved <= 0) {
                return;
            }
            ItemStack merged = item.clone();
            merged.setAmount(item.getAmount() + moved);
            ItemStack rest = held.clone();
            rest.setAmount(held.getAmount() - moved);
            inv.setItem(slot, merged);
            player.getInventory().setItemInMainHand(rest.getAmount() == 0 ? null : rest);
        } else {
            ItemStack out = item.clone();
            inv.setItem(slot, held.clone());
            player.getInventory().setItemInMainHand(out);
        }
        player.playSound(at, Sound.ENTITY_ITEM_PICKUP, 0.6f, 1.2f);
    }
}

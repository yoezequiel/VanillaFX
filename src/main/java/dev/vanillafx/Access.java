package dev.vanillafx;

import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.Collection;

/** Validaciones antes de dejar que un click virtual toque un inventario real. */
public final class Access {
    private static final double REACH = 4.5;

    private boolean probing;

    /** True mientras se lanza nuestro evento de prueba (para no reaccionar a el). */
    public boolean probing() {
        return probing;
    }

    /** @param container bloques del propio contenedor (las dos mitades de un cofre doble) */
    public boolean canUse(Player player, Block block, Collection<Block> container, Location target) {
        if (player.isDead() || player.getGameMode() == GameMode.SPECTATOR
                || player.getWorld() != block.getWorld()) {
            return false;
        }
        Location eye = player.getEyeLocation();
        Vector direction = target.toVector().subtract(eye.toVector());
        double distance = direction.length();
        if (distance > REACH) {
            return false;
        }
        if (distance > 0.1) {
            RayTraceResult hit = eye.getWorld().rayTraceBlocks(eye, direction.normalize(), distance,
                    FluidCollisionMode.NEVER, true);
            if (hit != null && !container.contains(hit.getHitBlock())) {
                return false; // hay una pared en medio
            }
        }
        // WorldGuard, RedProtect, GriefPrevention, etc. cancelan este evento si no hay permiso.
        PlayerInteractEvent probe = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK,
                player.getInventory().getItemInMainHand(), block, BlockFace.UP, EquipmentSlot.HAND);
        probing = true;
        try {
            Bukkit.getPluginManager().callEvent(probe);
        } finally {
            probing = false;
        }
        return probe.useInteractedBlock() != Event.Result.DENY;
    }
}

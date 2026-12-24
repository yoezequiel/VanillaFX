package dev.vanillafx;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientAttack;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Clicks sobre Interaction virtuales (derecho o, desde 26.1, el paquete de ataque aparte). */
final class ClickListener extends PacketListenerAbstract {
    private final VanillaFXPlugin plugin;

    ClickListener(VanillaFXPlugin plugin) {
        super(PacketListenerPriority.NORMAL);
        this.plugin = plugin;
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        final int id;
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            id = new WrapperPlayClientInteractEntity(event).getEntityId();
        } else if (event.getPacketType() == PacketType.Play.Client.ATTACK) {
            id = new WrapperPlayClientAttack(event).getEntityId();
        } else {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        // El paquete llega en el hilo de red: la comprobacion y la accion van al principal.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                plugin.click(player, id);
            }
        });
    }
}

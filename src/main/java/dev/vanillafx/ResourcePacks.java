package dev.vanillafx;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;

/**
 * Envio y retirada del pack. Desde 1.20.3 el cliente admite varios packs, asi que se usa
 * add/removeResourcePack para no pisar el pack propio del servidor.
 */
public final class ResourcePacks implements Listener {
    private static final UUID PACK_ID = UUID.nameUUIDFromBytes("vanillafx".getBytes(StandardCharsets.UTF_8));

    private final Plugin plugin;
    private final Set<UUID> loaded = new HashSet<>();
    private final Set<UUID> sent = new HashSet<>();
    private final Method add = method("addResourcePack",
            UUID.class, String.class, byte[].class, String.class, boolean.class);
    private final Method remove = method("removeResourcePack", UUID.class);
    private final Method eventId = eventIdMethod();

    public ResourcePacks(Plugin plugin) {
        this.plugin = plugin;
    }

    public void send(Player player) {
        String url = plugin.getConfig().getString("resource-pack.url", "").trim();
        if (url.isEmpty()) {
            return;
        }
        byte[] hash = hash();
        try {
            if (add != null) {
                add.invoke(player, PACK_ID, url, hash, null, false);
            } else if (hash != null) {
                player.setResourcePack(url, hash);
            } else {
                player.setResourcePack(url);
            }
            sent.add(player.getUniqueId());
        } catch (ReflectiveOperationException e) {
            plugin.getLogger().warning("No se pudo enviar el resource pack: " + e);
        }
    }

    /** Antes de 1.20.3 el protocolo no permite descargar un pack: queda inerte hasta reconectar. */
    public void remove(Player player) {
        if (remove != null && sent.remove(player.getUniqueId())) {
            loaded.remove(player.getUniqueId());
            try {
                remove.invoke(player, PACK_ID);
            } catch (ReflectiveOperationException e) {
                plugin.getLogger().warning("No se pudo retirar el resource pack: " + e);
            }
        }
    }

    public boolean isLoaded(UUID id) {
        return loaded.contains(id);
    }

    private byte[] hash() {
        String sha1 = plugin.getConfig().getString("resource-pack.sha1", "").trim();
        if (sha1.isEmpty()) {
            return null;
        }
        if (!sha1.matches("[0-9a-fA-F]{40}")) {
            plugin.getLogger().warning("resource-pack.sha1 debe tener 40 caracteres hexadecimales; se ignora.");
            return null;
        }
        return HexFormat.of().parseHex(sha1);
    }

    @EventHandler
    public void onStatus(PlayerResourcePackStatusEvent event) {
        UUID player = event.getPlayer().getUniqueId();
        if (!sent.contains(player)) {
            return;
        }
        try {
            if (eventId != null && !PACK_ID.equals(eventId.invoke(event))) {
                return;
            }
        } catch (ReflectiveOperationException e) {
            return;
        }
        String status = event.getStatus().name();
        if (status.equals("SUCCESSFULLY_LOADED")) {
            loaded.add(player);
        } else if (status.startsWith("FAILED") || status.equals("DECLINED")) {
            loaded.remove(player);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        loaded.remove(event.getPlayer().getUniqueId());
        sent.remove(event.getPlayer().getUniqueId());
    }

    private static Method method(String name, Class<?>... args) {
        try {
            return Player.class.getMethod(name, args);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    private static Method eventIdMethod() {
        try {
            return PlayerResourcePackStatusEvent.class.getMethod("getID");
        } catch (NoSuchMethodException e) {
            return null;
        }
    }
}

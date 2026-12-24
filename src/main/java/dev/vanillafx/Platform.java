package dev.vanillafx;

import org.bukkit.Bukkit;

import java.lang.reflect.Method;
import java.util.UUID;

/** Deteccion de Bedrock via Floodgate (por reflexion, es dependencia opcional). */
public final class Platform {
    private Object api;
    private Method isFloodgatePlayer;

    public Platform() {
        if (!Bukkit.getPluginManager().isPluginEnabled("floodgate")) {
            return;
        }
        try {
            Class<?> type = Class.forName("org.geysermc.floodgate.api.FloodgateApi");
            api = type.getMethod("getInstance").invoke(null);
            isFloodgatePlayer = type.getMethod("isFloodgatePlayer", UUID.class);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Floodgate esta instalado pero su API no responde", e);
        }
    }

    public boolean floodgatePresent() {
        return api != null;
    }

    public boolean isBedrock(UUID id) {
        if (api == null) {
            return false;
        }
        try {
            return (boolean) isFloodgatePlayer.invoke(api, id);
        } catch (ReflectiveOperationException e) {
            // Ante la duda no se envian paquetes que podrian romper el cliente.
            return true;
        }
    }
}

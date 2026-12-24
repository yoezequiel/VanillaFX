package dev.vanillafx.module;

import dev.vanillafx.Feature;
import dev.vanillafx.scene.Spec;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

import java.util.List;

/** Un modulo describe que deberia ver un jugador; el motor se encarga de enviar solo los cambios. */
public interface Module extends Listener {
    Feature feature();

    void collect(Player viewer, List<Spec> out);

    /** El jugador deja de ver este modulo (desconexion, comando, cambio de mundo). */
    default void release(Player viewer) {
    }
}

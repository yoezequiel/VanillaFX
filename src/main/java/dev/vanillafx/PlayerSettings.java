package dev.vanillafx;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.UUID;
import java.util.logging.Level;

/** Opt-in persistente en players.yml. Solo se accede desde el hilo principal. */
public final class PlayerSettings {
    private final Plugin plugin;
    private final File file;
    private final YamlConfiguration data;

    public PlayerSettings(Plugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "players.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    public boolean enabled(UUID id) {
        return data.getBoolean(id + ".enabled", false);
    }

    public void setEnabled(UUID id, boolean value) {
        data.set(id + ".enabled", value);
        save();
    }

    /** Preferencia del jugador (no tiene en cuenta si el admin desactivo el modulo). */
    public boolean wants(UUID id, Feature feature) {
        return data.getBoolean(id + "." + feature.id(), true);
    }

    public void toggle(UUID id, Feature feature) {
        data.set(id + "." + feature.id(), !wants(id, feature));
        save();
    }

    private void save() {
        try {
            data.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "No se pudo guardar players.yml", e);
        }
    }
}

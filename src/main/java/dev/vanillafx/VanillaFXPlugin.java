package dev.vanillafx;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import dev.vanillafx.module.CampfireModule;
import dev.vanillafx.module.ChestModule;
import dev.vanillafx.module.ItemsModule;
import dev.vanillafx.module.LightModule;
import dev.vanillafx.module.Module;
import dev.vanillafx.module.StationModule;
import dev.vanillafx.scene.PacketRenderer;
import dev.vanillafx.scene.Scene;
import dev.vanillafx.scene.Spec;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class VanillaFXPlugin extends JavaPlugin implements Listener {
    private final Map<UUID, Scene> scenes = new HashMap<>();
    private PlayerSettings settings;
    private Platform platform;
    private ResourcePacks packs;
    private PacketRenderer renderer;
    private ItemsModule items;
    private ChestModule chests;
    private CampfireModule campfires;
    private LightModule lights;
    private List<Module> modules;
    private PacketListenerCommon clicks;
    private int tick;
    private boolean refreshRequested;
    private double lastEngineMillis;

    @Override
    public void onEnable() {
        if (!PacketEvents.getAPI().getServerManager().getVersion().isNewerThanOrEquals(ServerVersion.V_1_19_4)) {
            getLogger().severe("VanillaFX necesita Minecraft 1.19.4 o superior (entidades Display).");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        saveDefaultConfig();
        settings = new PlayerSettings(this);
        platform = new Platform();
        packs = new ResourcePacks(this);
        renderer = new PacketRenderer();
        Access access = new Access();
        items = new ItemsModule(this);
        chests = new ChestModule(this, access);
        campfires = new CampfireModule(this);
        lights = new LightModule(this);
        modules = List.of(items, chests, new StationModule(this), campfires);

        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(packs, this);
        modules.forEach(m -> getServer().getPluginManager().registerEvents(m, this));
        clicks = PacketEvents.getAPI().getEventManager().registerListener(new ClickListener(this));

        InmersivoCommand command = new InmersivoCommand(this);
        getCommand("inmersivo").setExecutor(command);
        getCommand("inmersivo").setTabCompleter(command);

        Bukkit.getScheduler().runTaskTimer(this, this::onTick, 1, 1);
        if (!platform.floodgatePresent()) {
            getLogger().info("Floodgate no detectado: todos los jugadores se tratan como Java.");
        }
    }

    @Override
    public void onDisable() {
        if (modules == null) {
            return;
        }
        PacketEvents.getAPI().getEventManager().unregisterListener(clicks);
        for (Player player : Bukkit.getOnlinePlayers()) {
            hide(player);
        }
    }

    // ---- motor ----

    private void onTick() {
        tick++;
        int interval = Math.max(1, getConfig().getInt("update-interval-ticks", 4));
        if (!refreshRequested && tick % interval != 0) {
            return;
        }
        refreshRequested = false;
        long start = System.nanoTime();
        for (Player player : Bukkit.getOnlinePlayers()) {
            refresh(player);
        }
        if (tick % 200 < interval) {
            campfires.prune();
        }
        lastEngineMillis = (System.nanoTime() - start) / 1_000_000.0;
    }

    private void refresh(Player player) {
        if (!enabledFor(player)) {
            if (scenes.containsKey(player.getUniqueId())) {
                hide(player); // perdio el permiso
                packs.remove(player);
            }
            return;
        }
        List<Spec> desired = new ArrayList<>();
        for (Module module : modules) {
            if (active(player, module.feature())) {
                module.collect(player, desired);
            }
        }
        Scene scene = scenes.computeIfAbsent(player.getUniqueId(), k -> new Scene(renderer));
        scene.apply(player, desired, getConfig().getInt("max-entities-per-player", 150));
        if (active(player, Feature.ITEMS)) {
            items.sync(player, scene);
        }
        if (active(player, Feature.LUCES)) {
            lights.update(player);
        }
    }

    /** Pide refrescar en el proximo tick (algo cambio). */
    public void refreshSoon() {
        refreshRequested = true;
    }

    void click(Player player, int entityId) {
        Scene scene = scenes.get(player.getUniqueId());
        String key = scene == null ? null : scene.keyOf(entityId);
        if (key != null && active(player, Feature.COFRES)) {
            chests.click(player, key);
        }
    }

    // ---- estado ----

    public boolean enabledFor(Player player) {
        return settings.enabled(player.getUniqueId()) && !platform.isBedrock(player.getUniqueId())
                && player.hasPermission("vanillafx.use");
    }

    public boolean active(Player player, Feature feature) {
        return enabledFor(player) && getConfig().getBoolean("modules." + feature.id(), true)
                && settings.wants(player.getUniqueId(), feature);
    }

    void enable(Player player) {
        settings.setEnabled(player.getUniqueId(), true);
        packs.send(player);
        refreshSoon();
    }

    void disable(Player player) {
        settings.setEnabled(player.getUniqueId(), false);
        hide(player);
        packs.remove(player);
    }

    void toggle(Player player, Feature feature) {
        settings.toggle(player.getUniqueId(), feature);
        // Se limpia todo y el siguiente tick reconstruye solo lo que siga activo.
        hide(player);
        refreshSoon();
    }

    /** Quita de la vista del jugador todo lo que se le haya enviado. */
    private void hide(Player player) {
        modules.forEach(m -> m.release(player));
        lights.clear(player);
        Scene scene = scenes.remove(player.getUniqueId());
        if (scene != null) {
            scene.clear(player);
        }
    }

    void reload() {
        reloadConfig();
        lights.reload();
        for (Player player : Bukkit.getOnlinePlayers()) {
            hide(player);
        }
        refreshSoon();
    }

    public double radius() {
        return Math.max(8, Math.min(64, getConfig().getDouble("radius", 28)));
    }

    public int tick() {
        return tick;
    }

    public ResourcePacks packs() {
        return packs;
    }

    PlayerSettings settings() {
        return settings;
    }

    Platform platform() {
        return platform;
    }

    List<String> debugReport() {
        List<String> lines = new ArrayList<>();
        int total = 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            Scene scene = scenes.get(player.getUniqueId());
            int count = scene == null ? 0 : scene.size();
            total += count;
            if (scene != null) {
                lines.add(" " + player.getName() + ": " + count + " entidades"
                        + (lights.has(player.getUniqueId()) ? " + 1 luz" : ""));
            }
        }
        double mspt = Bukkit.getServer().getAverageTickTime();
        lines.add(0, String.format("VanillaFX: %d entidades virtuales, motor %.2f ms, MSPT %.1f, %d paquetes enviados",
                total, lastEngineMillis, mspt, renderer.packetsSent()));
        lines.add("Para perfilar usa /spark tps y /spark profiler.");
        return lines;
    }

    // ---- eventos de ciclo de vida ----

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (player.isOnline() && enabledFor(player)) {
                packs.send(player);
            }
        }, 20);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        modules.forEach(m -> m.release(player));
        lights.forget(player);
        scenes.remove(player.getUniqueId());
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        reset(event.getPlayer());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        reset(event.getPlayer());
    }

    /** El cliente tira sus entidades al cambiar de mundo o reaparecer. */
    private void reset(Player player) {
        modules.forEach(m -> m.release(player));
        lights.forget(player);
        Scene scene = scenes.remove(player.getUniqueId());
        if (scene != null) {
            scene.clear(player);
        }
        refreshSoon();
    }
}

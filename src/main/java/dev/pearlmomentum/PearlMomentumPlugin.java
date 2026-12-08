package dev.pearlmomentum;

import io.papermc.paper.entity.TeleportFlag;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Minecraft 26.3 resetea el momentum del jugador al teletransportarse con una perla.
 * 1.21.11 lo conservaba.
 *
 * Modo NATIVE (por defecto): se cancela el teletransporte de la perla y se repite el
 * mismo teletransporte con las flags relativas de velocidad (VELOCITY_X/Y/Z), que es
 * como lo hacia vanilla en 1.21.11 (el cliente conserva su velocidad, nunca se resetea).
 * El dano de la perla y el reseteo de fall distance se aplican a mano.
 *
 * Modo REAPPLY (respaldo): deja pasar el teletransporte vanilla y reaplica la velocidad
 * un tick despues con setVelocity.
 */
public final class PearlMomentumPlugin extends JavaPlugin implements Listener {

    private enum Mode { NATIVE, REAPPLY }

    private record Sample(Vector velocity, int tick) {}

    private final Map<UUID, Sample> samples = new HashMap<>();
    private final Set<UUID> reentry = new HashSet<>();

    private Mode mode;
    private double pearlDamage;
    private double maxHorizontal;
    private double maxVertical;
    private int maxSampleAge;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("PearlMomentum activo en modo " + mode);
    }

    private void loadSettings() {
        reloadConfig();
        try {
            mode = Mode.valueOf(getConfig().getString("mode", "native").toUpperCase());
        } catch (IllegalArgumentException ex) {
            getLogger().warning("Valor invalido en 'mode', usando native");
            mode = Mode.NATIVE;
        }
        pearlDamage = Math.max(0.0, getConfig().getDouble("pearl-damage", 5.0));
        maxHorizontal = Math.max(0.0, getConfig().getDouble("max-horizontal-speed", 4.0));
        maxVertical = Math.max(0.0, getConfig().getDouble("max-vertical-speed", 4.0));
        maxSampleAge = Math.max(0, getConfig().getInt("max-sample-age-ticks", 2));
    }

    /** Solo se usa en modo REAPPLY. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (mode != Mode.REAPPLY) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null || from.getWorld() != to.getWorld()) {
            return;
        }
        Vector velocity = to.toVector().subtract(from.toVector());
        samples.put(event.getPlayer().getUniqueId(), new Sample(velocity, Bukkit.getCurrentTick()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPearlTeleport(PlayerTeleportEvent event) {
        if (event.getCause() != PlayerTeleportEvent.TeleportCause.ENDER_PEARL) {
            return;
        }
        Player player = event.getPlayer();
        if (!player.hasPermission("pearlmomentum.use")) {
            return;
        }
        if (reentry.contains(player.getUniqueId())) {
            return; // es nuestro propio teletransporte, dejarlo pasar
        }

        if (mode == Mode.NATIVE) {
            nativeTeleport(event, player);
        } else {
            reapplyVelocity(player);
        }
    }

    private void nativeTeleport(PlayerTeleportEvent event, Player player) {
        Location to = event.getTo();
        if (to == null) {
            return;
        }
        to = to.clone();
        Location current = player.getLocation();
        to.setYaw(current.getYaw());
        to.setPitch(current.getPitch());

        event.setCancelled(true);

        UUID id = player.getUniqueId();
        reentry.add(id);
        try {
            boolean teleported = player.teleport(
                    to,
                    PlayerTeleportEvent.TeleportCause.ENDER_PEARL,
                    TeleportFlag.Relative.VELOCITY_X,
                    TeleportFlag.Relative.VELOCITY_Y,
                    TeleportFlag.Relative.VELOCITY_Z);
            if (teleported) {
                // Igual que vanilla: resetear fall distance y luego danar.
                player.setFallDistance(0.0f);
                if (pearlDamage > 0.0) {
                    player.damage(pearlDamage, DamageSource.builder(DamageType.ENDER_PEARL).build());
                }
            }
        } finally {
            reentry.remove(id);
        }
    }

    private void reapplyVelocity(Player player) {
        Sample sample = samples.get(player.getUniqueId());
        if (sample == null || Bukkit.getCurrentTick() - sample.tick() > maxSampleAge) {
            return;
        }
        Vector velocity = clamp(sample.velocity().clone());
        if (velocity.lengthSquared() < 1.0E-6) {
            return;
        }
        Bukkit.getScheduler().runTask(this, () -> {
            if (player.isOnline() && !player.isDead()) {
                player.setVelocity(velocity);
            }
        });
    }

    private Vector clamp(Vector v) {
        double horizontal = Math.hypot(v.getX(), v.getZ());
        if (horizontal > maxHorizontal && horizontal > 0.0) {
            double scale = maxHorizontal / horizontal;
            v.setX(v.getX() * scale);
            v.setZ(v.getZ() * scale);
        }
        v.setY(Math.max(-maxVertical, Math.min(maxVertical, v.getY())));
        return v;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        samples.remove(event.getPlayer().getUniqueId());
        reentry.remove(event.getPlayer().getUniqueId());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            loadSettings();
            sender.sendMessage("PearlMomentum: configuracion recargada (modo " + mode + ").");
            return true;
        }
        sender.sendMessage("Uso: /" + label + " reload");
        return true;
    }
}

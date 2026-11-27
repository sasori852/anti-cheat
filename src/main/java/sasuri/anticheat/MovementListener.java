package sasuri.anticheat;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import sasuri.anticheat.AntiCheat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class MovementListener implements Listener {

    private final AntiCheat plugin;
    private final CheckManager checkManager;
    private final Map<UUID, Integer> airTicks = new HashMap<>();
    private final Map<UUID, Long> velocityGrace = new HashMap<>();
    private final Map<UUID, Double> trackedFall = new HashMap<>();

    public MovementListener(AntiCheat plugin, CheckManager checkManager) {
        this.plugin = plugin;
        this.checkManager = checkManager;
    }

    @EventHandler
    public void onVelocity(PlayerVelocityEvent e) {
        velocityGrace.put(e.getPlayer().getUniqueId(), System.currentTimeMillis() + 2000L);
    }

    @EventHandler
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p) {
            velocityGrace.put(p.getUniqueId(), System.currentTimeMillis() + 1500L);
            if (e.getCause() == EntityDamageEvent.DamageCause.FALL) {
                trackedFall.remove(p.getUniqueId());
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        if (plugin.canBypass(p) || p.getAllowFlight() || p.isGliding() || p.isInsideVehicle() || p.isRiptiding()) {
            airTicks.remove(p.getUniqueId());
            trackedFall.remove(p.getUniqueId());
            return;
        }
        if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) return;

        Location from = e.getFrom();
        Location to = e.getTo();
        if (to == null || (from.getX() == to.getX() && from.getY() == to.getY() && from.getZ() == to.getZ())) return;

        UUID id = p.getUniqueId();
        boolean hasGrace = velocityGrace.getOrDefault(id, 0L) > System.currentTimeMillis();
        double dy = to.getY() - from.getY();
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double horiz = Math.hypot(dx, dz);

        if (!hasGrace) {
            double maxHoriz = plugin.getConfig().getDouble("checks.speed.max-horizontal", 0.78);
            PotionEffect speed = p.getPotionEffect(PotionEffectType.SPEED);
            if (speed != null) {
                maxHoriz += (speed.getAmplifier() + 1) * 0.14;
            }
            if (p.isSwimming() || p.isInWater()) {
                maxHoriz += 0.25;
            }
            if (horiz > maxHoriz) {
                if (checkManager.flag(p, "speed", "Speed", String.format("%.2f", horiz))) {
                    e.setTo(from);
                    return;
                }
            }
        }

        boolean onGround = isGrounded(p);
        if (!onGround && !p.isInWater() && !p.isClimbing()) {
            if (dy < 0) {
                trackedFall.put(id, trackedFall.getOrDefault(id, 0.0) + Math.abs(dy));
            }
            if (dy >= -0.05 && !hasGrace) {
                int ticks = airTicks.getOrDefault(id, 0) + 1;
                airTicks.put(id, ticks);

                int maxAir = plugin.getConfig().getInt("checks.fly.max-air-ticks", 14);
                if (ticks > maxAir) {
                    if (checkManager.flag(p, "fly", "Fly", ticks + " ticks")) {
                        e.setTo(from);
                    }
                }
            } else {
                airTicks.put(id, 0);
            }
        } else {
            airTicks.remove(id);

            double fallen = trackedFall.getOrDefault(id, 0.0);
            double minFall = plugin.getConfig().getDouble("checks.nofall.min-fall-distance", 4.5);
            if (onGround && !p.isInWater() && fallen >= minFall && p.getFallDistance() == 0f) {
                checkManager.flag(p, "nofall", "NoFall", String.format("%.1fb", fallen));
            }
            trackedFall.remove(id);
        }
    }

    private boolean isGrounded(Player p) {
        Location loc = p.getLocation();
        for (double x = -0.3; x <= 0.3; x += 0.3) {
            for (double z = -0.3; z <= 0.3; z += 0.3) {
                Material below = loc.clone().add(x, -0.15, z).getBlock().getType();
                if (below.isSolid()) {
                    return true;
                }
            }
        }
        return false;
    }
}
package sasuri.anticheat;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CombatListener implements Listener {

    private final AntiCheat plugin;
    private final CheckManager checkManager;
    private final Map<UUID, Deque<Long>> clicks = new HashMap<>();

    public CombatListener(AntiCheat plugin, CheckManager checkManager) {
        this.plugin = plugin;
        this.checkManager = checkManager;
    }

    @EventHandler
    public void onClick(PlayerInteractEvent e) {
        if (e.getAction() != Action.LEFT_CLICK_AIR && e.getAction() != Action.LEFT_CLICK_BLOCK) return;

        Player p = e.getPlayer();
        if (plugin.canBypass(p)) return;

        long now = System.currentTimeMillis();
        Deque<Long> history = clicks.computeIfAbsent(p.getUniqueId(), k -> new ArrayDeque<>());
        history.addLast(now);

        while (!history.isEmpty() && now - history.peekFirst() > 1000L) {
            history.pollFirst();
        }

        int cps = history.size();
        int maxCps = plugin.getConfig().getInt("checks.autoclicker.max-cps", 18);
        if (cps > maxCps) {
            if (checkManager.flag(p, "autoclicker", "AutoClicker", cps + " CPS")) {
                e.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player attacker)) return;
        if (plugin.canBypass(attacker) || attacker.getGameMode() == GameMode.CREATIVE) return;

        double dist = attacker.getEyeLocation().toVector().distance(e.getEntity().getBoundingBox().getCenter());
        double pingBonus = Math.min(0.6, attacker.getPing() * 0.002);
        double maxDist = plugin.getConfig().getDouble("checks.reach.max-distance", 3.45) + pingBonus;

        if (dist > maxDist) {
            String info = String.format("%.2fb", dist);
            if (checkManager.flag(attacker, "reach", "Reach", info)) {
                e.setCancelled(true);
            }
        }
    }
}
package sasuri.anticheat;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CheckManager {

    private final AntiCheat plugin;
    private final Map<String, Integer> violations = new HashMap<>();
    private final Map<UUID, Long> lastAlert = new HashMap<>();

    public CheckManager(AntiCheat plugin) {
        this.plugin = plugin;
    }

    public boolean flag(Player player, String checkKey, String checkName, String info) {
        if (!plugin.getConfig().getBoolean("checks." + checkKey + ".enabled", true)) {
            return false;
        }

        String key = player.getUniqueId() + ":" + checkKey;
        int vl = violations.getOrDefault(key, 0) + 1;
        violations.put(key, vl);

        long now = System.currentTimeMillis();
        if (now - lastAlert.getOrDefault(player.getUniqueId(), 0L) >= 1200L) {
            lastAlert.put(player.getUniqueId(), now);

            String prefix = plugin.getConfig().getString("prefix", "&8[&cAC&8] &r");
            String raw = plugin.getConfig().getString("alert-message", "")
                    .replace("%player%", player.getName())
                    .replace("%check%", checkName)
                    .replace("%vl%", String.valueOf(vl))
                    .replace("%info%", info);

            String msg = plugin.color(prefix + raw);
            for (Player staff : Bukkit.getOnlinePlayers()) {
                if (staff.hasPermission("anticheat.alerts") && !plugin.getMutedStaff().contains(staff.getUniqueId())) {
                    staff.sendMessage(msg);
                }
            }
        }

        int maxVl = plugin.getConfig().getInt("checks." + checkKey + ".max-vl", 10);
        if (vl >= maxVl) {
            violations.remove(key);
            String kickCmd = plugin.getConfig().getString("kick-command", "")
                    .replace("%player%", player.getName())
                    .replace("%check%", checkName);
            if (!kickCmd.isBlank()) {
                Bukkit.getScheduler().runTask(plugin, () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), kickCmd));
            }
        }

        return plugin.getConfig().getBoolean("checks." + checkKey + ".cancel", true);
    }

    public void clear(UUID uuid) {
        String prefix = uuid.toString() + ":";
        violations.keySet().removeIf(k -> k.startsWith(prefix));
        lastAlert.remove(uuid);
    }
}
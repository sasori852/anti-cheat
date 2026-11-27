package sasuri.anticheat;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class AntiCheat extends JavaPlugin implements Listener {

    private CheckManager checkManager;
    private final Set<UUID> mutedStaff = new HashSet<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.checkManager = new CheckManager(this);

        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getPluginManager().registerEvents(new CombatListener(this, checkManager), this);
        Bukkit.getPluginManager().registerEvents(new MovementListener(this, checkManager), this);
    }

    public boolean canBypass(Player player) {
        return player.hasPermission("anticheat.bypass") || player.isOp();
    }

    public String color(String msg) {
        return ChatColor.translateAlternateColorCodes('&', msg);
    }

    public Set<UUID> getMutedStaff() {
        return mutedStaff;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        checkManager.clear(id);
        mutedStaff.remove(id);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        String prefix = getConfig().getString("prefix", "&8[&cAC&8] &r");

        if (args.length == 1 && args[0].equalsIgnoreCase("alerts")) {
            if (!(sender instanceof Player p) || !p.hasPermission("anticheat.alerts")) {
                sender.sendMessage(color(prefix + "&cNo permission."));
                return true;
            }
            if (mutedStaff.remove(p.getUniqueId())) {
                p.sendMessage(color(prefix + "&aAlerts enabled."));
            } else {
                mutedStaff.add(p.getUniqueId());
                p.sendMessage(color(prefix + "&cAlerts disabled."));
            }
            return true;
        }

        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("anticheat.admin")) {
                sender.sendMessage(color(prefix + "&cNo permission."));
                return true;
            }
            reloadConfig();
            sender.sendMessage(color(prefix + "&aConfig reloaded."));
            return true;
        }

        sender.sendMessage(color(prefix + "&7Usage: &e/ac <alerts|reload>"));
        return true;
    }
}
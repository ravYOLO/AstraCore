package com.astra.core.module.audit;

import com.astra.core.AstraCorePlugin;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.UUID;

public class AuditCommand implements CommandExecutor {

    private final AstraCorePlugin plugin;

    public AuditCommand(AstraCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("astra.admin")) {
            plugin.getMessageManager().send(sender, "no-permission");
            return true;
        }
        if (args.length < 1) {
            plugin.getMessageManager().send(sender, "audit-usage");
            return true;
        }
        OfflinePlayer target = resolvePlayer(args[0]);
        if (target.getName() == null) {
            plugin.getMessageManager().send(sender, "admin-unknown-player", "player", args[0]);
            return true;
        }
        String module = args.length >= 2 ? args[1] : null;
        final UUID uuid = target.getUniqueId();
        final String playerName = target.getName();
        List<Object[]> rows = manager().query(uuid, module, 20);
        plugin.getMessageManager().send(sender, "audit-header", "player", playerName);
        if (rows.isEmpty()) {
            plugin.getMessageManager().send(sender, "audit-empty");
            return true;
        }
        SimpleDateFormat format = new SimpleDateFormat("dd.MM HH:mm:ss");
        for (Object[] row : rows) {
            plugin.getMessageManager().send(sender, "audit-entry",
                    "time", format.format(new Date((Long) row[0])),
                    "module", String.valueOf(row[1]),
                    "action", String.valueOf(row[2]));
        }
        return true;
    }

    private OfflinePlayer resolvePlayer(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online;
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(name);
        return plugin.getServer().getOfflinePlayer(offline.getUniqueId());
    }

    private AuditManager manager() {
        return ((AuditModule) plugin.getModuleManager().get("audit")).getManager();
    }
}

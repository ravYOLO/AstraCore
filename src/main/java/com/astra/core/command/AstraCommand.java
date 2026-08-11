package com.astra.core.command;

import com.astra.core.AstraCorePlugin;
import com.astra.core.core.module.CoreModule;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

public class AstraCommand implements CommandExecutor {

    private final AstraCorePlugin plugin;

    public AstraCommand(AstraCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("astra.admin")) {
            plugin.getMessageManager().send(sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(command.getUsage());
            return true;
        }
        String sub = args[0].toLowerCase();
        if ("version".equals(sub)) {
            plugin.getMessageManager().send(sender, "version-line", "version", plugin.getDescription().getVersion());
        } else if ("modules".equals(sub)) {
            showModules(sender);
        } else if ("reload".equals(sub)) {
            reload(sender);
        } else {
            sender.sendMessage(command.getUsage());
        }
        return true;
    }

    private void showModules(CommandSender sender) {
        int count = plugin.getModuleManager().getModules().size();
        plugin.getMessageManager().send(sender, "modules-header", "count", String.valueOf(count));
        for (CoreModule module : plugin.getModuleManager().getModules()) {
            plugin.getMessageManager().send(sender, "modules-entry",
                    "id", module.getId(),
                    "name", module.getDisplayName(),
                    "status", module.isEnabled() ? "enabled" : "disabled");
        }
    }

    private void reload(CommandSender sender) {
        try {
            plugin.getConfigManager().reloadAll();
            plugin.getModuleManager().reloadAll();
            plugin.getMessageManager().send(sender, "reload-success");
        } catch (Exception e) {
            plugin.getMessageManager().send(sender, "reload-failed", "error", e.getMessage());
        }
    }
}

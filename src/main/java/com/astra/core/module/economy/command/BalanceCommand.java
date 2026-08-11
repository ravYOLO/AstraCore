package com.astra.core.module.economy.command;

import com.astra.core.AstraCorePlugin;
import com.astra.core.core.config.ConfigFile;
import com.astra.core.module.economy.Currency;
import com.astra.core.module.economy.EconomyService;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.text.DecimalFormat;

public class BalanceCommand implements CommandExecutor {

    private static final DecimalFormat DECIMAL_FORMAT = new DecimalFormat("#,##0.##");

    private final AstraCorePlugin plugin;

    public BalanceCommand(AstraCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        ConfigFile config = plugin.getConfigManager().get("economy");
        EconomyService service = getEconomy();
        if ("bal".equalsIgnoreCase(label)) {
            return handleBal(sender, command, args, config, service);
        }
        return handleBalance(sender, args, config, service);
    }

    private boolean handleBalance(CommandSender sender, String[] args, ConfigFile config, EconomyService service) {
        if (args.length == 0) {
            if (!(sender instanceof Player)) {
                return true;
            }
            showAll(sender, (Player) sender, config, service);
            return true;
        }
        if (!sender.hasPermission("astra.economy.admin")) {
            plugin.getMessageManager().send(sender, "no-permission");
            return true;
        }
        OfflinePlayer target = resolvePlayer(args[0]);
        if (target.getName() == null) {
            plugin.getMessageManager().send(sender, "balance-unknown-player", "player", args[0]);
            return true;
        }
        showAll(sender, target, config, service);
        return true;
    }

    private boolean handleBal(CommandSender sender, Command command, String[] args, ConfigFile config, EconomyService service) {
        if (args.length == 0) {
            sender.sendMessage(command.getUsage());
            return true;
        }
        Currency currency = getCurrencies().getCurrency(args[0]);
        if (currency == null) {
            plugin.getMessageManager().send(sender, "unknown-currency", "currency", args[0]);
            return true;
        }
        if (!canUse(sender, currency)) {
            plugin.getMessageManager().send(sender, "no-permission");
            return true;
        }
        if (args.length >= 2) {
            if (!sender.hasPermission("astra.economy.admin")) {
                plugin.getMessageManager().send(sender, "no-permission");
                return true;
            }
            OfflinePlayer target = resolvePlayer(args[1]);
            if (target.getName() == null) {
                plugin.getMessageManager().send(sender, "balance-unknown-player", "player", args[1]);
                return true;
            }
            showSingle(sender, target, currency, config, service);
            return true;
        }
        if (!(sender instanceof Player)) {
            sender.sendMessage(command.getUsage());
            return true;
        }
        showSingle(sender, (Player) sender, currency, config, service);
        return true;
    }

    private void showAll(CommandSender sender, OfflinePlayer target, ConfigFile config, EconomyService service) {
        plugin.getMessageManager().send(sender, "balance-currency-header", "player", target.getName());
        for (Currency currency : getCurrencies().getAll()) {
            double amount = service.getBalance(target.getUniqueId(), currency.getId());
            sender.sendMessage(color(currency.getSymbol()) + " " + color(currency.getDisplayName()) + ": " + DECIMAL_FORMAT.format(amount));
        }
    }

    private void showSingle(CommandSender sender, OfflinePlayer target, Currency currency, ConfigFile config, EconomyService service) {
        double amount = service.getBalance(target.getUniqueId(), currency.getId());
        String key = target.getName().equalsIgnoreCase(sender.getName()) ? "balance-self" : "balance-other";
        plugin.getMessageManager().send(sender, key,
                "player", target.getName(),
                "amount", DECIMAL_FORMAT.format(amount),
                "currency", color(currency.getDisplayName()));
    }

    private boolean canUse(CommandSender sender, Currency currency) {
        String permission = currency.getPermission();
        return "none".equals(permission)
                || sender.hasPermission(permission)
                || sender.hasPermission("astra.economy.admin");
    }

    private OfflinePlayer resolvePlayer(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online;
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(name);
        return plugin.getServer().getOfflinePlayer(offline.getUniqueId());
    }

    private EconomyService getEconomy() {
        return ((com.astra.core.module.economy.EconomyModule) plugin.getModuleManager().get("economy")).getService();
    }

    private com.astra.core.module.economy.CurrencyManager getCurrencies() {
        return getEconomy().getCurrencies();
    }

    private String color(String s) {
        return org.bukkit.ChatColor.translateAlternateColorCodes('&', s);
    }
}

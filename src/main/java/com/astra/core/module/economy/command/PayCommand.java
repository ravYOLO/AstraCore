package com.astra.core.module.economy.command;

import com.astra.core.AstraCorePlugin;
import com.astra.core.module.economy.Currency;
import com.astra.core.module.economy.EconomyService;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.text.DecimalFormat;

public class PayCommand implements CommandExecutor {

    private static final DecimalFormat DECIMAL_FORMAT = new DecimalFormat("#,##0.##");

    private final AstraCorePlugin plugin;

    public PayCommand(AstraCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(command.getUsage());
            return true;
        }
        Player from = (Player) sender;
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            plugin.getMessageManager().send(sender, "pay-unknown-player", "player", args[0]);
            return true;
        }
        Double amount = parseAmount(sender, args[1]);
        if (amount == null) {
            return true;
        }
        Currency currency = resolveCurrency(sender, args);
        if (currency == null) {
            return true;
        }
        pay(from, target, currency, amount);
        return true;
    }

    private Double parseAmount(CommandSender sender, String raw) {
        try {
            double amount = Double.parseDouble(raw);
            if (amount > 0 && Double.isFinite(amount)) {
                return amount;
            }
        } catch (NumberFormatException ignored) {
        }
        plugin.getMessageManager().send(sender, "pay-amount-invalid", "amount", raw);
        return null;
    }

    private Currency resolveCurrency(CommandSender sender, String[] args) {
        com.astra.core.module.economy.CurrencyManager currencies = getEconomy().getCurrencies();
        Currency currency = args.length >= 3
                ? currencies.getCurrency(args[2])
                : currencies.getDefault();
        if (currency == null) {
            String name = args.length >= 3 ? args[2] : "";
            plugin.getMessageManager().send(sender, "unknown-currency", "currency", name);
            return null;
        }
        String permission = currency.getPermission();
        boolean allowed = "none".equals(permission)
                || sender.hasPermission(permission)
                || sender.hasPermission("astra.economy.admin");
        if (!allowed) {
            plugin.getMessageManager().send(sender, "no-permission");
            return null;
        }
        return currency;
    }

    private void pay(Player from, Player target, Currency currency, double amount) {
        if (from.getUniqueId().equals(target.getUniqueId())) {
            plugin.getMessageManager().send(from, "pay-self");
            return;
        }
        boolean success = getEconomy().transfer(from.getUniqueId(), target.getUniqueId(), currency.getId(), amount, true);
        if (!success) {
            plugin.getMessageManager().send(from, "pay-insufficient", "currency", color(currency.getDisplayName()));
            return;
        }
        com.astra.core.module.audit.AuditModule auditModule =
                (com.astra.core.module.audit.AuditModule) plugin.getModuleManager().get("audit");
        if (auditModule != null) {
            auditModule.getManager().log("economy", from.getUniqueId(), target.getUniqueId(), "pay",
                    DECIMAL_FORMAT.format(amount) + " " + currency.getId());
        }
        String display = color(currency.getDisplayName());
        plugin.getMessageManager().send(from, "pay-success",
                "player", target.getName(),
                "amount", DECIMAL_FORMAT.format(amount),
                "currency", display);
        plugin.getMessageManager().send(target, "pay-received",
                "player", from.getName(),
                "amount", DECIMAL_FORMAT.format(amount),
                "currency", display);
    }

    private EconomyService getEconomy() {
        return ((com.astra.core.module.economy.EconomyModule) plugin.getModuleManager().get("economy")).getService();
    }

    private String color(String s) {
        return org.bukkit.ChatColor.translateAlternateColorCodes('&', s);
    }
}

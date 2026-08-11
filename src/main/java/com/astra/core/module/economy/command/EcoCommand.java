package com.astra.core.module.economy.command;

import com.astra.core.AstraCorePlugin;
import com.astra.core.module.economy.Currency;
import com.astra.core.module.economy.EconomyService;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.UUID;

public class EcoCommand implements CommandExecutor {

    private static final DecimalFormat DECIMAL_FORMAT = new DecimalFormat("#,##0.##");

    private final AstraCorePlugin plugin;

    public EcoCommand(AstraCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("astra.economy.admin")) {
            plugin.getMessageManager().send(sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            plugin.getMessageManager().send(sender, "admin-usage");
            return true;
        }
        String sub = args[0].toLowerCase();
        if ("give".equals(sub) || "take".equals(sub) || "set".equals(sub)) {
            handleAmount(sender, sub, args);
        } else if ("reset".equals(sub)) {
            handleReset(sender, args);
        } else if ("reload".equals(sub)) {
            plugin.getConfigManager().get("economy").reload();
            getCurrencies().reload();
            plugin.getMessageManager().send(sender, "reload-ok");
        } else if ("log".equals(sub)) {
            handleLog(sender, args);
        } else {
            plugin.getMessageManager().send(sender, "admin-usage");
        }
        return true;
    }

    private void handleAmount(CommandSender sender, String sub, String[] args) {
        if (args.length < 4) {
            plugin.getMessageManager().send(sender, "admin-usage");
            return;
        }
        OfflinePlayer target = resolvePlayer(args[1]);
        if (target.getName() == null) {
            plugin.getMessageManager().send(sender, "admin-unknown-player", "player", args[1]);
            return;
        }
        Currency currency = getCurrencies().getCurrency(args[2]);
        if (currency == null) {
            plugin.getMessageManager().send(sender, "unknown-currency", "currency", args[2]);
            return;
        }
        Double amount = parseAmount(sender, args[3]);
        if (amount != null) {
            apply(sender, sub, target, currency, amount);
        }
    }

    private Double parseAmount(CommandSender sender, String raw) {
        try {
            double amount = Double.parseDouble(raw);
            if (Double.isFinite(amount)) {
                return amount;
            }
        } catch (NumberFormatException e) {
        }
        plugin.getMessageManager().send(sender, "admin-amount-invalid", "amount", raw);
        return null;
    }

    private void apply(CommandSender sender, String sub, OfflinePlayer target, Currency currency, double amount) {
        EconomyService service = getEconomy();
        String key;
        boolean success;
        if ("give".equals(sub)) {
            success = amount > 0 && service.deposit(target.getUniqueId(), currency.getId(), amount, true);
            key = "admin-give";
        } else if ("take".equals(sub)) {
            success = amount > 0 && service.withdraw(target.getUniqueId(), currency.getId(), amount, true);
            key = "admin-take";
        } else {
            success = amount >= 0 && service.setBalance(target.getUniqueId(), currency.getId(), amount, true);
            key = "admin-set";
        }
        if (!success) {
            plugin.getMessageManager().send(sender, "admin-amount-invalid", "amount", DECIMAL_FORMAT.format(amount));
            return;
        }
        audit(sender, target, sub, DECIMAL_FORMAT.format(amount) + " " + currency.getId());
        plugin.getMessageManager().send(sender, key,
                "player", target.getName(),
                "amount", DECIMAL_FORMAT.format(amount),
                "currency", color(currency.getDisplayName()));
    }

    private void audit(CommandSender sender, OfflinePlayer target, String action, String data) {
        com.astra.core.module.audit.AuditManager audit = auditManager();
        if (audit != null) {
            UUID actor = sender instanceof Player ? ((Player) sender).getUniqueId() : null;
            audit.log("economy", actor, target.getUniqueId(), action, data);
        }
    }

    private com.astra.core.module.audit.AuditManager auditManager() {
        com.astra.core.module.audit.AuditModule module =
                (com.astra.core.module.audit.AuditModule) plugin.getModuleManager().get("audit");
        return module == null ? null : module.getManager();
    }

    private void handleReset(CommandSender sender, String[] args) {
        if (args.length < 3) {
            plugin.getMessageManager().send(sender, "admin-usage");
            return;
        }
        OfflinePlayer target = resolvePlayer(args[1]);
        if (target.getName() == null) {
            plugin.getMessageManager().send(sender, "admin-unknown-player", "player", args[1]);
            return;
        }
        Currency currency = getCurrencies().getCurrency(args[2]);
        if (currency == null) {
            plugin.getMessageManager().send(sender, "unknown-currency", "currency", args[2]);
            return;
        }
        boolean success = getEconomy().resetBalance(target.getUniqueId(), currency.getId(), true);
        if (!success) {
            plugin.getMessageManager().send(sender, "admin-amount-invalid", "amount", "0");
            return;
        }
        plugin.getMessageManager().send(sender, "admin-reset", "player", target.getName());
    }

    private void handleLog(CommandSender sender, String[] args) {
        if (args.length < 2) {
            plugin.getMessageManager().send(sender, "admin-usage");
            return;
        }
        OfflinePlayer target = resolvePlayer(args[1]);
        if (target.getName() == null) {
            plugin.getMessageManager().send(sender, "admin-unknown-player", "player", args[1]);
            return;
        }
        final UUID uuid = target.getUniqueId();
        final String playerName = target.getName();
        plugin.getDatabase().runAsync(new Runnable() {
            @Override
            public void run() {
                final List<Object[]> rows = queryLog(uuid, 10);
                Bukkit.getScheduler().runTask(plugin, new Runnable() {
                    @Override
                    public void run() {
                        showLog(sender, playerName, rows);
                    }
                });
            }
        });
    }

    private List<Object[]> queryLog(UUID uuid, int limit) {
        List<Object[]> rows = new java.util.ArrayList<Object[]>();
        try (java.sql.Connection conn = plugin.getDatabase().getConnection();
             java.sql.PreparedStatement statement = conn.prepareStatement(
                     "SELECT type, currency, amount, time FROM transactions WHERE uuid = ? ORDER BY id DESC LIMIT ?")) {
            statement.setString(1, uuid.toString());
            statement.setInt(2, limit);
            try (java.sql.ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    rows.add(new Object[]{rs.getString(1), rs.getString(2), rs.getDouble(3), rs.getLong(4)});
                }
            }
        } catch (java.sql.SQLException e) {
            plugin.getLogger().severe("Failed to load transactions: " + e.getMessage());
        }
        return rows;
    }

    private void showLog(CommandSender sender, String playerName, List<Object[]> rows) {
        plugin.getMessageManager().send(sender, "log-header");
        SimpleDateFormat format = new SimpleDateFormat("HH:mm:ss");
        for (Object[] row : rows) {
            String time = format.format(new Date((Long) row[3]));
            plugin.getMessageManager().send(sender, "log-entry",
                    "time", time,
                    "player", playerName,
                    "amount", DECIMAL_FORMAT.format((Double) row[2]),
                    "currency", String.valueOf(row[1]));
        }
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

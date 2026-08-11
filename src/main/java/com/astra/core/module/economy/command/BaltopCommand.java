package com.astra.core.module.economy.command;

import com.astra.core.AstraCorePlugin;
import com.astra.core.module.economy.Currency;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class BaltopCommand implements CommandExecutor {

    private static final int PAGE_SIZE = 10;
    private static final DecimalFormat DECIMAL_FORMAT = new DecimalFormat("#,##0.##");

    private final AstraCorePlugin plugin;

    public BaltopCommand(AstraCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        int page = parsePage(args);
        Currency currency = getCurrencies().getDefault();
        if (currency == null) {
            plugin.getMessageManager().send(sender, "baltop-empty");
            return true;
        }
        topAsync(currency.getId(), page * PAGE_SIZE, new java.util.function.Consumer<List<Object[]>>() {
            @Override
            public void accept(List<Object[]> rows) {
                showPage(sender, currency, page, rows);
            }
        });
        return true;
    }

    private int parsePage(String[] args) {
        if (args.length == 0) {
            return 1;
        }
        try {
            int page = Integer.parseInt(args[0]);
            if (page < 1) {
                return 1;
            }
            return Math.min(page, 1000);
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    private void showPage(CommandSender sender, Currency currency, int page, List<Object[]> rows) {
        plugin.getMessageManager().send(sender, "baltop-header",
                "currency", color(currency.getDisplayName()),
                "page", String.valueOf(page));
        int start = (page - 1) * PAGE_SIZE;
        int shown = 0;
        for (int i = start; i < rows.size() && shown < PAGE_SIZE; i++) {
            if (displayEntry(sender, i, rows.get(i))) {
                shown++;
            }
        }
        if (shown == 0) {
            plugin.getMessageManager().send(sender, "baltop-empty");
        }
    }

    private boolean displayEntry(CommandSender sender, int position, Object[] row) {
        String name = resolveName(row);
        if (name == null) {
            return false;
        }
        plugin.getMessageManager().send(sender, "baltop-entry",
                "position", String.valueOf(position + 1),
                "player", name,
                "amount", DECIMAL_FORMAT.format((Double) row[1]));
        return true;
    }

    private String resolveName(Object[] row) {
        String uuidRaw = row[0] == null ? null : row[0].toString();
        if (uuidRaw == null || uuidRaw.isEmpty()) {
            return null;
        }
        try {
            String name = Bukkit.getOfflinePlayer(UUID.fromString(uuidRaw)).getName();
            return name == null ? "?" : name;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private void topAsync(String currency, int limit, java.util.function.Consumer<List<Object[]>> callback) {
        plugin.getDatabase().runAsync(new Runnable() {
            @Override
            public void run() {
                List<Object[]> rows = new ArrayList<Object[]>();
                try (java.sql.Connection conn = plugin.getDatabase().getConnection();
                     java.sql.PreparedStatement statement = conn.prepareStatement(
                             "SELECT player_uuid, balance FROM balances WHERE currency = ? ORDER BY balance DESC LIMIT ?")) {
                    statement.setString(1, currency);
                    statement.setInt(2, limit);
                    try (java.sql.ResultSet rs = statement.executeQuery()) {
                        while (rs.next()) {
                            rows.add(new Object[]{rs.getString(1), rs.getDouble(2)});
                        }
                    }
                } catch (java.sql.SQLException e) {
                    plugin.getLogger().severe("Failed to load top balances: " + e.getMessage());
                }
                Bukkit.getScheduler().runTask(plugin, new Runnable() {
                    @Override
                    public void run() {
                        callback.accept(rows);
                    }
                });
            }
        });
    }

    private com.astra.core.module.economy.CurrencyManager getCurrencies() {
        return ((com.astra.core.module.economy.EconomyModule) plugin.getModuleManager().get("economy")).getService().getCurrencies();
    }

    private String color(String s) {
        return org.bukkit.ChatColor.translateAlternateColorCodes('&', s);
    }
}

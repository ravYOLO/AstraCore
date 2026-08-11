package com.astra.core.module.economy;

import com.astra.core.AstraCorePlugin;
import com.astra.core.core.cache.CacheManager;
import com.astra.core.core.db.Database;
import com.astra.core.core.event.EventBus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class EconomyService {

    private final AstraCorePlugin plugin;
    private final CurrencyManager currencies;
    private final Database database;
    private final EventBus eventBus;
    private final CacheManager.Cache<UUID, ConcurrentHashMap<String, Double>> cache;

    public EconomyService(AstraCorePlugin plugin, CurrencyManager currencies, Database database, EventBus eventBus, CacheManager.Cache<UUID, ConcurrentHashMap<String, Double>> cache) {
        this.plugin = plugin;
        this.currencies = currencies;
        this.database = database;
        this.eventBus = eventBus;
        this.cache = cache;
    }

    public void loadPlayer(UUID uuid) {
        if (cache.contains(uuid)) {
            return;
        }
        plugin.getLogger().info("DEBUG loadPlayer " + uuid);
        ConcurrentHashMap<String, Double> balances = new ConcurrentHashMap<String, Double>();
        try (Connection conn = database.getConnection();
             PreparedStatement statement = conn.prepareStatement("SELECT currency, balance FROM balances WHERE player_uuid = ?")) {
            statement.setString(1, uuid.toString());
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    balances.put(rs.getString(1), rs.getDouble(2));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to load balances for " + uuid + ": " + e.getMessage());
        }
        cache.put(uuid, balances);
        seedDefaults(uuid, balances);
    }

    private void seedDefaults(UUID uuid, ConcurrentHashMap<String, Double> balances) {
        for (String id : currencies.getIds()) {
            if (!balances.containsKey(id)) {
                balances.put(id, currencies.getCurrency(id).getDefaultBalance());
            }
        }
    }

    public double getBalance(UUID uuid, String currency) {
        loadPlayer(uuid);
        ConcurrentHashMap<String, Double> balances = cache.get(uuid);
        if (balances == null) {
            return 0.0;
        }
        Double value = balances.get(currency);
        return value == null ? 0.0 : value;
    }

    public boolean setBalance(UUID uuid, String currency, double amount, boolean fireEvent) {
        if (amount < 0 || !Double.isFinite(amount)) {
            return false;
        }
        loadPlayer(uuid);
        ConcurrentHashMap<String, Double> balances = cache.get(uuid);
        Double previous = balances.put(currency, amount);
        if (fireEvent && !fire(uuid, currency, amount, EconomyTransactionEvent.Type.SET, null)) {
            revert(uuid, currency, previous);
            return false;
        }
        if (fireEvent) {
            log(uuid, "set", currency, amount);
        }
        saveAsync(uuid, balances);
        return true;
    }

    private void revert(UUID uuid, String currency, Double previous) {
        ConcurrentHashMap<String, Double> balances = cache.get(uuid);
        if (previous == null) {
            balances.remove(currency);
        } else {
            balances.put(currency, previous);
        }
    }

    public boolean deposit(UUID uuid, String currency, double amount, boolean fireEvent) {
        if (amount <= 0 || !Double.isFinite(amount)) {
            return false;
        }
        loadPlayer(uuid);
        ConcurrentHashMap<String, Double> balances = cache.get(uuid);
        double previous = getBalance(uuid, currency);
        balances.put(currency, previous + amount);
        if (fireEvent && !fire(uuid, currency, amount, EconomyTransactionEvent.Type.DEPOSIT, null)) {
            balances.put(currency, previous);
            return false;
        }
        if (fireEvent) {
            log(uuid, "deposit", currency, amount);
        }
        saveAsync(uuid, balances);
        return true;
    }

    public boolean withdraw(UUID uuid, String currency, double amount, boolean fireEvent) {
        if (amount <= 0 || !Double.isFinite(amount)) {
            return false;
        }
        loadPlayer(uuid);
        ConcurrentHashMap<String, Double> balances = cache.get(uuid);
        double previous = getBalance(uuid, currency);
        if (previous < amount) {
            return false;
        }
        balances.put(currency, previous - amount);
        if (fireEvent && !fire(uuid, currency, amount, EconomyTransactionEvent.Type.WITHDRAW, null)) {
            balances.put(currency, previous);
            return false;
        }
        if (fireEvent) {
            log(uuid, "withdraw", currency, amount);
        }
        saveAsync(uuid, balances);
        return true;
    }

    public boolean resetBalance(UUID uuid, String currency, boolean fireEvent) {
        Currency currencyDef = currencies.getCurrency(currency);
        if (currencyDef == null || !Double.isFinite(currencyDef.getDefaultBalance()) || currencyDef.getDefaultBalance() < 0) {
            return false;
        }
        double amount = currencyDef.getDefaultBalance();
        loadPlayer(uuid);
        ConcurrentHashMap<String, Double> balances = cache.get(uuid);
        Double previous = balances.put(currency, amount);
        if (fireEvent && !fire(uuid, currency, amount, EconomyTransactionEvent.Type.RESET, null)) {
            revert(uuid, currency, previous);
            return false;
        }
        if (fireEvent) {
            log(uuid, "reset", currency, amount);
        }
        saveAsync(uuid, balances);
        return true;
    }

    public boolean transfer(UUID from, UUID to, String currency, double amount, boolean fireEvent) {
        if (from.equals(to) || amount <= 0 || !Double.isFinite(amount)) {
            return false;
        }
        if (getBalance(from, currency) < amount) {
            return false;
        }
        if (!applyWithdraw(from, currency, amount)) {
            return false;
        }
        applyDeposit(to, currency, amount);
        if (fireEvent && !fire(from, currency, amount, EconomyTransactionEvent.Type.PAY, "transfer-to:" + to)) {
            applyDeposit(from, currency, amount);
            applyWithdraw(to, currency, amount);
            return false;
        }
        if (fireEvent) {
            log(from, "pay", currency, amount);
            log(to, "received", currency, amount);
        }
        saveAsync(from, cache.get(from));
        saveAsync(to, cache.get(to));
        return true;
    }

    private void applyDeposit(UUID uuid, String currency, double amount) {
        loadPlayer(uuid);
        ConcurrentHashMap<String, Double> balances = cache.get(uuid);
        balances.put(currency, getBalance(uuid, currency) + amount);
    }

    private boolean applyWithdraw(UUID uuid, String currency, double amount) {
        loadPlayer(uuid);
        ConcurrentHashMap<String, Double> balances = cache.get(uuid);
        double previous = getBalance(uuid, currency);
        if (previous < amount) {
            return false;
        }
        balances.put(currency, previous - amount);
        return true;
    }

    private boolean fire(UUID player, String currency, double amount, EconomyTransactionEvent.Type type, String cause) {
        return !eventBus.fire(new EconomyTransactionEvent(player, currency, amount, type, cause)).isCancelled();
    }

    private void log(UUID uuid, String type, String currency, double amount) {
        final int logSize = plugin.getConfigManager().get("economy").getConfig().getInt("transaction-log-size", 50);
        database.runAsync(new Runnable() {
            @Override
            public void run() {
                try (Connection conn = database.getConnection();
                     PreparedStatement statement = conn.prepareStatement(
                             "INSERT INTO transactions (uuid, type, currency, amount, time, module) VALUES (?, ?, ?, ?, ?, 'economy')")) {
                    statement.setString(1, uuid.toString());
                    statement.setString(2, type);
                    statement.setString(3, currency);
                    statement.setDouble(4, amount);
                    statement.setLong(5, System.currentTimeMillis());
                    statement.executeUpdate();
                    pruneTransactions(conn, logSize);
                } catch (SQLException e) {
                    plugin.getLogger().severe("Failed to log transaction for " + uuid + ": " + e.getMessage());
                }
            }
        });
    }

    private void pruneTransactions(Connection conn, int logSize) throws SQLException {
        if (logSize <= 0) {
            return;
        }
        try (PreparedStatement statement = conn.prepareStatement(
                "DELETE FROM transactions WHERE id NOT IN (SELECT id FROM transactions ORDER BY id DESC LIMIT ?)")) {
            statement.setInt(1, logSize);
            statement.executeUpdate();
        }
    }

    public void saveAsync(UUID uuid, ConcurrentHashMap<String, Double> balances) {
        database.runAsync(new Runnable() {
            @Override
            public void run() {
                writeBalances(uuid, balances);
            }
        });
    }

    public void savePlayer(UUID uuid) {
        ConcurrentHashMap<String, Double> balances = cache.remove(uuid);
        if (balances == null) {
            return;
        }
        writeBalances(uuid, balances);
    }

    public void saveAll() {
        plugin.getLogger().info("DEBUG saveAll cache size=" + cache.size());
        for (Map.Entry<UUID, ConcurrentHashMap<String, Double>> entry : cache.snapshot().entrySet()) {
            plugin.getLogger().info("DEBUG saveAll writing " + entry.getKey() + " entries=" + entry.getValue().size());
            writeBalances(entry.getKey(), entry.getValue());
        }
        plugin.getLogger().info("DEBUG saveAll done");
    }

    private void writeBalances(UUID uuid, ConcurrentHashMap<String, Double> balances) {
        plugin.getLogger().info("DEBUG writeBalances " + uuid + " entries=" + balances.size());
        try (Connection conn = database.getConnection();
             PreparedStatement statement = conn.prepareStatement(
                     "INSERT OR REPLACE INTO balances (player_uuid, currency, balance) VALUES (?, ?, ?)")) {
            for (Map.Entry<String, Double> entry : balances.entrySet()) {
                statement.setString(1, uuid.toString());
                statement.setString(2, entry.getKey());
                statement.setDouble(3, entry.getValue());
                statement.addBatch();
            }
            statement.executeBatch();
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to save balances for " + uuid + ": " + e.getMessage());
        }
    }

    public CurrencyManager getCurrencies() {
        return currencies;
    }
}

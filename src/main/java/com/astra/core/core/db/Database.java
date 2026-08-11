package com.astra.core.core.db;

import com.astra.core.AstraCorePlugin;
import org.bukkit.configuration.ConfigurationSection;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class Database {

    private final AstraCorePlugin plugin;
    private final String url;
    private final String user;
    private final String password;
    private final boolean sqlite;
    private final ExecutorService writer = Executors.newSingleThreadExecutor();

    public Database(AstraCorePlugin plugin, ConfigurationSection cfg) {
        this.plugin = plugin;
        String type = cfg.getString("type", "sqlite").toLowerCase();
        if ("mysql".equals(type)) {
            String host = cfg.getString("host", "localhost");
            int port = cfg.getInt("port", 3306);
            String name = cfg.getString("name", "astracore");
            url = "jdbc:mysql://" + host + ":" + port + "/" + name;
            user = cfg.getString("user", "root");
            password = cfg.getString("password", "");
            sqlite = false;
        } else {
            File dbFile = new File(plugin.getDataFolder(), cfg.getString("file", "data.db"));
            url = "jdbc:sqlite:" + dbFile.getAbsolutePath();
            user = null;
            password = null;
            sqlite = true;
        }
    }

    public Connection getConnection() throws SQLException {
        Connection conn = user == null
                ? DriverManager.getConnection(url)
                : DriverManager.getConnection(url, user, password);
        if (sqlite) {
            try (Statement statement = conn.createStatement()) {
                statement.executeUpdate("PRAGMA busy_timeout = 3000");
            }
        }
        return conn;
    }

    public void runAsync(Runnable r) {
        if (!writer.isShutdown()) {
            writer.execute(r);
        }
    }

    public void shutdown() {
        writer.shutdown();
        try {
            writer.awaitTermination(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

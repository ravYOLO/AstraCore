package com.astra.core.core.db;

import com.astra.core.AstraCorePlugin;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SchemaMigrator {

    private final AstraCorePlugin plugin;
    private final Database database;
    private final Map<String, List<String>> migrations = new LinkedHashMap<String, List<String>>();

    public SchemaMigrator(AstraCorePlugin plugin, Database database) {
        this.plugin = plugin;
        this.database = database;
    }

    public void register(String module, String... ddl) {
        migrations.put(module, Arrays.asList(ddl));
    }

    public void run() {
        try (Connection conn = database.getConnection(); Statement statement = conn.createStatement()) {
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS schema_version(module TEXT PRIMARY KEY, version INT)");
            for (Map.Entry<String, List<String>> entry : migrations.entrySet()) {
                applyModule(conn, entry.getKey(), entry.getValue());
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Schema migration failed: " + e.getMessage());
        }
    }

    private void applyModule(Connection conn, String module, List<String> ddl) throws SQLException {
        int applied = version(conn, module);
        if (applied >= ddl.size()) {
            return;
        }
        for (int i = applied; i < ddl.size(); i++) {
            try (Statement statement = conn.createStatement()) {
                statement.executeUpdate(ddl.get(i));
            }
            setVersion(conn, module, i + 1);
            plugin.getLogger().info("Schema migrated " + module + " -> v" + (i + 1));
        }
    }

    private int version(Connection conn, String module) {
        try (PreparedStatement statement = conn.prepareStatement("SELECT version FROM schema_version WHERE module = ?")) {
            statement.setString(1, module);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            return 0;
        }
    }

    private void setVersion(Connection conn, String module, int version) throws SQLException {
        try (PreparedStatement statement = conn.prepareStatement(
                "INSERT OR REPLACE INTO schema_version (module, version) VALUES (?, ?)")) {
            statement.setString(1, module);
            statement.setInt(2, version);
            statement.executeUpdate();
        }
    }
}

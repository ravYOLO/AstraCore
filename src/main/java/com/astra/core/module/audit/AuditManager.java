package com.astra.core.module.audit;

import com.astra.core.AstraCorePlugin;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class AuditManager {

    private final AstraCorePlugin plugin;

    public AuditManager(AstraCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void log(final String module, final UUID actor, final UUID target, final String action, final String data) {
        plugin.getDatabase().runAsync(new Runnable() {
            @Override
            public void run() {
                try (Connection conn = plugin.getDatabase().getConnection();
                     PreparedStatement statement = conn.prepareStatement(
                             "INSERT INTO audit (time, module, actor_uuid, target_uuid, action, data) VALUES (?, ?, ?, ?, ?, ?)")) {
                    statement.setLong(1, System.currentTimeMillis());
                    statement.setString(2, module);
                    statement.setString(3, actor == null ? null : actor.toString());
                    statement.setString(4, target == null ? null : target.toString());
                    statement.setString(5, action);
                    statement.setString(6, data);
                    statement.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().severe("Failed to write audit record: " + e.getMessage());
                }
            }
        });
    }

    public List<Object[]> query(UUID target, String module, int limit) {
        List<Object[]> rows = new ArrayList<Object[]>();
        StringBuilder sql = new StringBuilder("SELECT time, module, action FROM audit WHERE target_uuid = ?");
        if (module != null && !module.isEmpty()) {
            sql.append(" AND module = ?");
        }
        sql.append(" ORDER BY id DESC LIMIT ?");
        try (Connection conn = plugin.getDatabase().getConnection();
             PreparedStatement statement = conn.prepareStatement(sql.toString())) {
            statement.setString(1, target.toString());
            int index = 2;
            if (module != null && !module.isEmpty()) {
                statement.setString(index++, module);
            }
            statement.setInt(index, limit);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    rows.add(new Object[]{rs.getLong(1), rs.getString(2), rs.getString(3)});
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to query audit log: " + e.getMessage());
        }
        return rows;
    }

    public void purgeOld() {
        final long cutoff = System.currentTimeMillis()
                - plugin.getConfigManager().get("audit").getConfig().getLong("retention-days", 30) * 86400000L;
        plugin.getDatabase().runAsync(new Runnable() {
            @Override
            public void run() {
                try (Connection conn = plugin.getDatabase().getConnection();
                     PreparedStatement statement = conn.prepareStatement("DELETE FROM audit WHERE time < ?")) {
                    statement.setLong(1, cutoff);
                    statement.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().severe("Failed to purge audit log: " + e.getMessage());
                }
            }
        });
    }
}

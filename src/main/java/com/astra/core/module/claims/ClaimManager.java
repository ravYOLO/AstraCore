package com.astra.core.module.claims;

import com.astra.core.AstraCorePlugin;
import com.astra.core.core.cache.CacheManager;
import com.astra.core.module.clans.Clan;
import org.bukkit.Chunk;
import org.bukkit.configuration.ConfigurationSection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

public class ClaimManager {

    private final AstraCorePlugin plugin;
    private final CacheManager.Cache<String, ChunkClaim> claims;

    public ClaimManager(AstraCorePlugin plugin) {
        this.plugin = plugin;
        this.claims = plugin.getCacheManager().create("claims");
    }

    public void loadAll() {
        try (Connection conn = plugin.getDatabase().getConnection();
             Statement statement = conn.createStatement();
             ResultSet rs = statement.executeQuery("SELECT world, chunk_x, chunk_z, owner_clan_id, price, expires_at, flags, trusted FROM claims")) {
            while (rs.next()) {
                ChunkClaim claim = new ChunkClaim(rs.getString(1), rs.getInt(2), rs.getInt(3), rs.getInt(4), rs.getDouble(5), rs.getLong(6));
                deserializeFlags(claim, rs.getString(7));
                deserializeTrusted(claim, rs.getString(8));
                claims.put(claim.getKey(), claim);
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to load claims: " + e.getMessage());
        }
    }

    private void deserializeFlags(ChunkClaim claim, String raw) {
        if (raw == null || raw.isEmpty()) {
            return;
        }
        for (String part : raw.split(",")) {
            String[] pair = part.split("=");
            if (pair.length == 2) {
                claim.setFlag(pair[0], Boolean.parseBoolean(pair[1]));
            }
        }
    }

    private void deserializeTrusted(ChunkClaim claim, String raw) {
        if (raw == null || raw.isEmpty()) {
            return;
        }
        for (String part : raw.split(",")) {
            if (!part.isEmpty()) {
                claim.addTrusted(UUID.fromString(part));
            }
        }
    }

    public ChunkClaim getClaim(Chunk chunk) {
        return claims.get(key(chunk));
    }

    public ChunkClaim claimChunk(Chunk chunk, Clan clan, double price, long expiresAt) {
        ChunkClaim claim = new ChunkClaim(chunk.getWorld().getName(), chunk.getX(), chunk.getZ(), clan.getId(), price, expiresAt);
        ConfigurationSection defaults = plugin.getConfigManager().get("claims").getConfig().getConfigurationSection("default-flags");
        if (defaults != null) {
            for (String flag : defaults.getKeys(false)) {
                claim.setFlag(flag, defaults.getBoolean(flag, true));
            }
        }
        claims.put(claim.getKey(), claim);
        save(claim);
        return claim;
    }

    public void unclaim(ChunkClaim claim) {
        claims.remove(claim.getKey());
        plugin.getDatabase().runAsync(new Runnable() {
            @Override
            public void run() {
                try (Connection conn = plugin.getDatabase().getConnection();
                     PreparedStatement statement = conn.prepareStatement("DELETE FROM claims WHERE world = ? AND chunk_x = ? AND chunk_z = ?")) {
                    statement.setString(1, claim.getWorld());
                    statement.setInt(2, claim.getChunkX());
                    statement.setInt(3, claim.getChunkZ());
                    statement.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().severe("Failed to unclaim chunk: " + e.getMessage());
                }
            }
        });
    }

    public void save(ChunkClaim claim) {
        plugin.getDatabase().runAsync(new Runnable() {
            @Override
            public void run() {
                try (Connection conn = plugin.getDatabase().getConnection();
                     PreparedStatement statement = conn.prepareStatement(
                             "INSERT OR REPLACE INTO claims (world, chunk_x, chunk_z, owner_clan_id, price, expires_at, flags, trusted) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
                    statement.setString(1, claim.getWorld());
                    statement.setInt(2, claim.getChunkX());
                    statement.setInt(3, claim.getChunkZ());
                    statement.setInt(4, claim.getClanId());
                    statement.setDouble(5, claim.getPrice());
                    statement.setLong(6, claim.getExpiresAt());
                    statement.setString(7, serializeFlags(claim));
                    statement.setString(8, claim.serializeTrusted());
                    statement.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().severe("Failed to save claim: " + e.getMessage());
                }
            }
        });
    }

    private String serializeFlags(ChunkClaim claim) {
        StringBuilder sb = new StringBuilder();
        for (String flag : claim.getFlags().keySet()) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(flag).append('=').append(claim.getFlags().get(flag));
        }
        return sb.toString();
    }

    public Iterable<ChunkClaim> getAll() {
        return claims.snapshot().values();
    }

    private String key(Chunk chunk) {
        return chunk.getWorld().getName() + ";" + chunk.getX() + ";" + chunk.getZ();
    }
}

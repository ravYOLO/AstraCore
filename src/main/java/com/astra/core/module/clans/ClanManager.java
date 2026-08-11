package com.astra.core.module.clans;

import com.astra.core.AstraCorePlugin;
import com.astra.core.core.cache.CacheManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ClanManager {

    private final AstraCorePlugin plugin;
    private final CacheManager.Cache<Integer, Clan> clans;
    private final Map<UUID, Integer> membership = new ConcurrentHashMap<UUID, Integer>();
    private final Map<String, Integer> invites = new ConcurrentHashMap<String, Integer>();

    public ClanManager(AstraCorePlugin plugin) {
        this.plugin = plugin;
        this.clans = plugin.getCacheManager().create("clans");
    }

    public void loadAll() {
        try (Connection conn = plugin.getDatabase().getConnection();
             Statement statement = conn.createStatement();
             ResultSet rs = statement.executeQuery("SELECT id, name, tag, leader_uuid, bank, created_at FROM clans")) {
            while (rs.next()) {
                Clan clan = new Clan(rs.getInt(1), rs.getString(2), rs.getString(3), UUID.fromString(rs.getString(4)), rs.getDouble(5), rs.getLong(6));
                clans.put(clan.getId(), clan);
                membership.put(clan.getLeaderUuid(), clan.getId());
                loadMembers(clan);
                loadAlliances(clan);
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to load clans: " + e.getMessage());
        }
    }

    private void loadMembers(Clan clan) {
        try (Connection conn = plugin.getDatabase().getConnection();
             PreparedStatement statement = conn.prepareStatement("SELECT uuid, role FROM clan_members WHERE clan_id = ?")) {
            statement.setInt(1, clan.getId());
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    UUID uuid = UUID.fromString(rs.getString(1));
                    clan.addMember(uuid, Clan.Role.valueOf(rs.getString(2)));
                    membership.put(uuid, clan.getId());
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to load clan members: " + e.getMessage());
        }
    }

    private void loadAlliances(Clan clan) {
        try (Connection conn = plugin.getDatabase().getConnection();
             PreparedStatement statement = conn.prepareStatement("SELECT clan_b FROM clan_alliances WHERE clan_a = ?")) {
            statement.setInt(1, clan.getId());
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    clan.addAlliance(rs.getInt(1));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to load clan alliances: " + e.getMessage());
        }
    }

    public Clan createClan(String name, String tag, UUID leader) {
        try (Connection conn = plugin.getDatabase().getConnection();
             PreparedStatement statement = conn.prepareStatement(
                     "INSERT INTO clans (name, tag, leader_uuid, bank, created_at) VALUES (?, ?, ?, 0, ?)",
                     Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setString(2, tag);
            statement.setString(3, leader.toString());
            statement.setLong(4, System.currentTimeMillis());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    Clan clan = new Clan(keys.getInt(1), name, tag, leader, 0, System.currentTimeMillis());
                    clans.put(clan.getId(), clan);
                    membership.put(leader, clan.getId());
                    return clan;
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to create clan: " + e.getMessage());
        }
        return null;
    }

    public void disbandClan(Clan clan) {
        try (Connection conn = plugin.getDatabase().getConnection();
             PreparedStatement st1 = conn.prepareStatement("DELETE FROM clan_members WHERE clan_id = ?");
             PreparedStatement st2 = conn.prepareStatement("DELETE FROM clan_alliances WHERE clan_a = ? OR clan_b = ?");
             PreparedStatement st3 = conn.prepareStatement("DELETE FROM clan_wars WHERE clan_a = ? OR clan_b = ?");
             PreparedStatement st4 = conn.prepareStatement("DELETE FROM clans WHERE id = ?")) {
            st1.setInt(1, clan.getId());
            st1.executeUpdate();
            st2.setInt(1, clan.getId());
            st2.setInt(2, clan.getId());
            st2.executeUpdate();
            st3.setInt(1, clan.getId());
            st3.setInt(2, clan.getId());
            st3.executeUpdate();
            st4.setInt(1, clan.getId());
            st4.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to disband clan: " + e.getMessage());
        }
        for (UUID uuid : clan.getMembers().keySet()) {
            membership.remove(uuid);
        }
        clans.remove(clan.getId());
    }

    public void saveMember(Clan clan, UUID uuid, Clan.Role role) {
        databaseWrite(new Runnable() {
            @Override
            public void run() {
                try (Connection conn = plugin.getDatabase().getConnection();
                     PreparedStatement statement = conn.prepareStatement(
                             "INSERT OR REPLACE INTO clan_members (clan_id, uuid, role) VALUES (?, ?, ?)")) {
                    statement.setInt(1, clan.getId());
                    statement.setString(2, uuid.toString());
                    statement.setString(3, role.name());
                    statement.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().severe("Failed to save clan member: " + e.getMessage());
                }
            }
        });
    }

    public void removeMember(Clan clan, UUID uuid) {
        membership.remove(uuid);
        clan.removeMember(uuid);
        databaseWrite(new Runnable() {
            @Override
            public void run() {
                try (Connection conn = plugin.getDatabase().getConnection();
                     PreparedStatement statement = conn.prepareStatement("DELETE FROM clan_members WHERE clan_id = ? AND uuid = ?")) {
                    statement.setInt(1, clan.getId());
                    statement.setString(2, uuid.toString());
                    statement.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().severe("Failed to remove clan member: " + e.getMessage());
                }
            }
        });
    }

    public void saveBank(Clan clan) {
        databaseWrite(new Runnable() {
            @Override
            public void run() {
                try (Connection conn = plugin.getDatabase().getConnection();
                     PreparedStatement statement = conn.prepareStatement("UPDATE clans SET bank = ? WHERE id = ?")) {
                    statement.setDouble(1, clan.getBank());
                    statement.setInt(2, clan.getId());
                    statement.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().severe("Failed to save clan bank: " + e.getMessage());
                }
            }
        });
    }

    public void addAlliance(Clan a, Clan b) {
        a.addAlliance(b.getId());
        b.addAlliance(a.getId());
        databaseWrite(new Runnable() {
            @Override
            public void run() {
                try (Connection conn = plugin.getDatabase().getConnection();
                     PreparedStatement statement = conn.prepareStatement(
                             "INSERT OR REPLACE INTO clan_alliances (clan_a, clan_b) VALUES (?, ?)")) {
                    statement.setInt(1, a.getId());
                    statement.setInt(2, b.getId());
                    statement.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().severe("Failed to save alliance: " + e.getMessage());
                }
            }
        });
    }

    public Clan getClan(int id) {
        return clans.get(id);
    }

    public Clan getClanByPlayer(UUID uuid) {
        Integer clanId = membership.get(uuid);
        return clanId == null ? null : clans.get(clanId);
    }

    public Clan getClanByName(String name) {
        for (Clan clan : clans.snapshot().values()) {
            if (clan.getName().equalsIgnoreCase(name)) {
                return clan;
            }
        }
        return null;
    }

    public Clan getClanByTag(String tag) {
        for (Clan clan : clans.snapshot().values()) {
            if (clan.getTag().equalsIgnoreCase(tag)) {
                return clan;
            }
        }
        return null;
    }

    public void invite(Clan clan, String playerName) {
        invites.put(playerName.toLowerCase(), clan.getId());
    }

    public Clan getInvite(String playerName) {
        Integer clanId = invites.get(playerName.toLowerCase());
        return clanId == null ? null : clans.get(clanId);
    }

    public void clearInvite(String playerName) {
        invites.remove(playerName.toLowerCase());
    }

    public int getMaxMembers() {
        return plugin.getConfigManager().get("clans").getConfig().getInt("max-members", 10);
    }

    private void databaseWrite(Runnable r) {
        plugin.getDatabase().runAsync(r);
    }
}

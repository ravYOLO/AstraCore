package com.astra.core.module.clans;

import com.astra.core.AstraCorePlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

public class WarManager {

    private final AstraCorePlugin plugin;

    public WarManager(AstraCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        new BukkitRunnable() {
            @Override
            public void run() {
                resolveExpired();
            }
        }.runTaskTimer(plugin, 600L, 600L);
    }

    public void declareWar(Clan clanA, Clan clanB, long endsAt) {
        plugin.getDatabase().runAsync(new Runnable() {
            @Override
            public void run() {
                try (Connection conn = plugin.getDatabase().getConnection();
                     PreparedStatement statement = conn.prepareStatement(
                             "INSERT INTO clan_wars (clan_a, clan_b, starts_at, ends_at, score_a, score_b) VALUES (?, ?, ?, ?, 0, 0)")) {
                    statement.setInt(1, clanA.getId());
                    statement.setInt(2, clanB.getId());
                    statement.setLong(3, System.currentTimeMillis());
                    statement.setLong(4, endsAt);
                    statement.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().severe("Failed to declare war: " + e.getMessage());
                }
            }
        });
    }

    public void addScore(UUID killerUuid) {
        Clan clan = manager().getClanByPlayer(killerUuid);
        if (clan == null) {
            return;
        }
        int score = plugin.getConfigManager().get("clans").getConfig().getInt("war-score-per-kill", 10);
        plugin.getDatabase().runAsync(new Runnable() {
            @Override
            public void run() {
                try (Connection conn = plugin.getDatabase().getConnection();
                     PreparedStatement statement = conn.prepareStatement(
                             "UPDATE clan_wars SET score_a = score_a + ? WHERE clan_a = ? AND ends_at > ?")) {
                    statement.setInt(1, score);
                    statement.setInt(2, clan.getId());
                    statement.setLong(3, System.currentTimeMillis());
                    statement.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().severe("Failed to add war score: " + e.getMessage());
                }
            }
        });
    }

    private void resolveExpired() {
        try (Connection conn = plugin.getDatabase().getConnection();
             PreparedStatement query = conn.prepareStatement("SELECT id, clan_a, clan_b, score_a, score_b FROM clan_wars WHERE ends_at <= ?")) {
            query.setLong(1, System.currentTimeMillis());
            try (ResultSet rs = query.executeQuery()) {
                while (rs.next()) {
                    final int warId = rs.getInt(1);
                    final int clanA = rs.getInt(2);
                    final int clanB = rs.getInt(3);
                    final int scoreA = rs.getInt(4);
                    final int scoreB = rs.getInt(5);
                    resolveWar(warId, clanA, clanB, scoreA, scoreB);
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to resolve wars: " + e.getMessage());
        }
    }

    private void resolveWar(final int warId, final int clanAId, final int clanBId, final int scoreA, final int scoreB) {
        final Clan clanA = manager().getClan(clanAId);
        final Clan clanB = manager().getClan(clanBId);
        if (clanA == null || clanB == null) {
            deleteWar(warId);
            return;
        }
        final boolean aWins = scoreA > scoreB;
        final Clan winner = aWins ? clanA : clanB;
        final Clan loser = aWins ? clanB : clanA;
        final double reward = plugin.getConfigManager().get("clans").getConfig().getDouble("war-reward-amount", 1000);
        final String currency = plugin.getConfigManager().get("clans").getConfig().getString("war-reward-currency", "coins");
        winner.setBank(winner.getBank() + reward);
        manager().saveBank(winner);
        deleteWar(warId);
        for (UUID uuid : clanA.getMembers().keySet()) {
            notifyWarEnd(uuid, winner, loser);
        }
        for (UUID uuid : clanB.getMembers().keySet()) {
            notifyWarEnd(uuid, winner, loser);
        }
    }

    private void notifyWarEnd(UUID uuid, Clan winner, Clan loser) {
        Player player = Bukkit.getPlayer(uuid);
        if (player != null) {
            plugin.getMessageManager().send(player, "clan-war-over", "tag", loser.getTag(), "winner", winner.getName());
        }
    }

    private void deleteWar(int warId) {
        plugin.getDatabase().runAsync(new Runnable() {
            @Override
            public void run() {
                try (Connection conn = plugin.getDatabase().getConnection();
                     PreparedStatement statement = conn.prepareStatement("DELETE FROM clan_wars WHERE id = ?")) {
                    statement.setInt(1, warId);
                    statement.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().severe("Failed to delete war: " + e.getMessage());
                }
            }
        });
    }

    private ClanManager manager() {
        return ((ClansModule) plugin.getModuleManager().get("clans")).getManager();
    }
}

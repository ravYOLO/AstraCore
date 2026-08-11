package com.astra.core.module.jobs;

import com.astra.core.AstraCorePlugin;
import com.astra.core.core.cache.CacheManager;
import com.astra.core.core.config.ConfigFile;
import org.bukkit.configuration.ConfigurationSection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class JobManager {

    private static final double XP_PER_LEVEL = 100.0;

    private final AstraCorePlugin plugin;
    private final Map<String, Job> jobs = new LinkedHashMap<String, Job>();
    private final CacheManager.Cache<UUID, ConcurrentHashMap<String, PlayerJob>> playerJobs;

    public JobManager(AstraCorePlugin plugin) {
        this.plugin = plugin;
        this.playerJobs = plugin.getCacheManager().create("player-jobs");
        loadJobs();
    }

    private void loadJobs() {
        ConfigFile config = plugin.getConfigManager().get("jobs");
        ConfigurationSection section = config.getConfig().getConfigurationSection("jobs");
        jobs.clear();
        if (section == null) {
            return;
        }
        for (String id : section.getKeys(false)) {
            ConfigurationSection j = section.getConfigurationSection(id);
            String title = j.getString("title", id);
            double baseSalary = j.getDouble("base-salary", 10);
            double growth = j.getDouble("salary-growth", 1.1);
            String currency = j.getString("currency", "coins");
            double xpPerAction = j.getDouble("xp-per-action", 10);
            LinkedHashSet<String> actions = new LinkedHashSet<String>(j.getStringList("actions"));
            jobs.put(id, new Job(id, title, baseSalary, growth, currency, xpPerAction, actions));
        }
    }

    public void reload() {
        loadJobs();
    }

    public Map<String, Job> getJobs() {
        return jobs;
    }

    public Job getJob(String id) {
        return jobs.get(id);
    }

    public void joinJob(UUID uuid, String jobId) {
        ConcurrentHashMap<String, PlayerJob> list = getPlayerJobs(uuid);
        if (!list.containsKey(jobId)) {
            list.put(jobId, new PlayerJob(jobId, 1, 0));
            saveAsync(uuid, list.get(jobId));
        }
    }

    public void leaveJob(UUID uuid, String jobId) {
        ConcurrentHashMap<String, PlayerJob> list = getPlayerJobs(uuid);
        if (list.remove(jobId) != null) {
            deleteAsync(uuid, jobId);
        }
    }

    public void addXp(UUID uuid, String jobId, double xp) {
        ConcurrentHashMap<String, PlayerJob> list = getPlayerJobs(uuid);
        PlayerJob playerJob = list.get(jobId);
        if (playerJob == null) {
            return;
        }
        playerJob.setXp(playerJob.getXp() + xp);
        while (playerJob.getXp() >= xpForLevel(playerJob.getLevel())) {
            playerJob.setXp(playerJob.getXp() - xpForLevel(playerJob.getLevel()));
            playerJob.setLevel(playerJob.getLevel() + 1);
        }
        saveAsync(uuid, playerJob);
    }

    private double xpForLevel(int level) {
        return XP_PER_LEVEL * level;
    }

    public ConcurrentHashMap<String, PlayerJob> getPlayerJobs(UUID uuid) {
        ConcurrentHashMap<String, PlayerJob> loaded = playerJobs.get(uuid);
        if (loaded != null) {
            return loaded;
        }
        loaded = new ConcurrentHashMap<String, PlayerJob>();
        try (Connection conn = plugin.getDatabase().getConnection();
             PreparedStatement statement = conn.prepareStatement("SELECT job_id, level, xp FROM player_jobs WHERE uuid = ?")) {
            statement.setString(1, uuid.toString());
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    loaded.put(rs.getString(1), new PlayerJob(rs.getString(1), rs.getInt(2), rs.getDouble(3)));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to load player jobs: " + e.getMessage());
        }
        playerJobs.put(uuid, loaded);
        return loaded;
    }

    public void paySalaries() {
        com.astra.core.module.economy.EconomyService economy = economy();
        for (Map.Entry<UUID, ConcurrentHashMap<String, PlayerJob>> entry : playerJobs.snapshot().entrySet()) {
            UUID uuid = entry.getKey();
            for (PlayerJob playerJob : entry.getValue().values()) {
                Job job = jobs.get(playerJob.getJobId());
                if (job == null) {
                    continue;
                }
                double salary = job.salaryForLevel(playerJob.getLevel());
                if (salary > 0) {
                    economy.deposit(uuid, job.getCurrency(), salary, true);
                    sendMessage(uuid, "job-salary",
                            "amount", com.astra.core.module.clans.Format.number(salary),
                            "currency", job.getCurrency(),
                            "level", String.valueOf(playerJob.getLevel()));
                }
            }
        }
    }

    public void unload(UUID uuid) {
        playerJobs.remove(uuid);
    }

    private void saveAsync(final UUID uuid, final PlayerJob playerJob) {
        plugin.getDatabase().runAsync(new Runnable() {
            @Override
            public void run() {
                try (Connection conn = plugin.getDatabase().getConnection();
                     PreparedStatement statement = conn.prepareStatement(
                             "INSERT OR REPLACE INTO player_jobs (uuid, job_id, level, xp) VALUES (?, ?, ?, ?)")) {
                    statement.setString(1, uuid.toString());
                    statement.setString(2, playerJob.getJobId());
                    statement.setInt(3, playerJob.getLevel());
                    statement.setDouble(4, playerJob.getXp());
                    statement.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().severe("Failed to save player job: " + e.getMessage());
                }
            }
        });
    }

    private void deleteAsync(final UUID uuid, final String jobId) {
        plugin.getDatabase().runAsync(new Runnable() {
            @Override
            public void run() {
                try (Connection conn = plugin.getDatabase().getConnection();
                     PreparedStatement statement = conn.prepareStatement("DELETE FROM player_jobs WHERE uuid = ? AND job_id = ?")) {
                    statement.setString(1, uuid.toString());
                    statement.setString(2, jobId);
                    statement.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().severe("Failed to delete player job: " + e.getMessage());
                }
            }
        });
    }

    private void sendMessage(UUID uuid, String key, String... replacements) {
        org.bukkit.entity.Player player = plugin.getServer().getPlayer(uuid);
        if (player != null) {
            plugin.getMessageManager().send(player, key, replacements);
        }
    }

    private com.astra.core.module.economy.EconomyService economy() {
        return ((com.astra.core.module.economy.EconomyModule) plugin.getModuleManager().get("economy")).getService();
    }
}

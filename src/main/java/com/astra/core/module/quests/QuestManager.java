package com.astra.core.module.quests;

import com.astra.core.AstraCorePlugin;
import com.astra.core.core.cache.CacheManager;
import com.astra.core.core.config.ConfigFile;
import org.bukkit.configuration.ConfigurationSection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class QuestManager {

    private final AstraCorePlugin plugin;
    private final Map<String, Quest> quests = new LinkedHashMap<String, Quest>();
    private final CacheManager.Cache<UUID, ConcurrentHashMap<String, QuestProgress>> progressCache;

    public QuestManager(AstraCorePlugin plugin) {
        this.plugin = plugin;
        this.progressCache = plugin.getCacheManager().create("quest-progress");
        loadQuests();
    }

    private void loadQuests() {
        ConfigFile config = plugin.getConfigManager().get("quests");
        ConfigurationSection section = config.getConfig().getConfigurationSection("quests");
        quests.clear();
        if (section == null) {
            return;
        }
        for (String id : section.getKeys(false)) {
            ConfigurationSection q = section.getConfigurationSection(id);
            String title = q.getString("title", id);
            Quest.Type type = parseType(q.getString("type", "BREAK"));
            String target = q.getString("material", q.getString("entity", ""));
            int amount = q.getInt("amount", 1);
            Map<String, Double> rewards = new LinkedHashMap<String, Double>();
            ConfigurationSection rewardSection = q.getConfigurationSection("rewards");
            if (rewardSection != null) {
                for (String currency : rewardSection.getKeys(false)) {
                    rewards.put(currency, rewardSection.getDouble(currency));
                }
            }
            String chain = q.getString("chain", "");
            quests.put(id, new Quest(id, title, type, target, amount, rewards, chain));
        }
    }

    public void reload() {
        loadQuests();
    }

    private Quest.Type parseType(String raw) {
        try {
            return Quest.Type.valueOf(raw.toUpperCase());
        } catch (IllegalArgumentException e) {
            return Quest.Type.BREAK;
        }
    }

    public Map<String, Quest> getQuests() {
        return quests;
    }

    public Quest getQuest(String id) {
        return quests.get(id);
    }

    public void addProgress(UUID uuid, Quest.Type type, String target, int delta) {
        if (quests.isEmpty()) {
            return;
        }
        ConcurrentHashMap<String, QuestProgress> playerProgress = getPlayerProgress(uuid);
        for (Quest quest : quests.values()) {
            if (quest.getType() != type || !quest.getTarget().equals(target)) {
                continue;
            }
            QuestProgress progress = playerProgress.get(quest.getId());
            if (progress == null) {
                long resetAt = dailyReset() ? nextReset() : Long.MAX_VALUE;
                progress = new QuestProgress(quest.getId(), 0, 0, resetAt);
                playerProgress.put(quest.getId(), progress);
            }
            if (progress.getCompletedAt() != 0 && System.currentTimeMillis() < progress.getResetAt()) {
                continue;
            }
            int newProgress = progress.getProgress() + delta;
            progress.setProgress(Math.min(newProgress, quest.getAmount()));
            if (progress.getProgress() >= quest.getAmount()) {
                completeQuest(uuid, quest, progress);
            }
            saveProgressAsync(uuid, progress);
        }
    }

    private void completeQuest(UUID uuid, Quest quest, QuestProgress progress) {
        progress.setProgress(quest.getAmount());
        progress.setCompletedAt(System.currentTimeMillis());
        progress.setResetAt(dailyReset() ? nextReset() : progress.getResetAt());
        com.astra.core.module.economy.EconomyService economy = economy();
        for (Map.Entry<String, Double> reward : quest.getRewards().entrySet()) {
            economy.deposit(uuid, reward.getKey(), reward.getValue(), true);
            sendMessage(uuid, "quest-reward",
                    "amount", com.astra.core.module.clans.Format.number(reward.getValue()),
                    "currency", reward.getKey());
        }
        sendMessage(uuid, "quest-complete", "title", quest.getTitle());
    }

    public ConcurrentHashMap<String, QuestProgress> getPlayerProgress(UUID uuid) {
        ConcurrentHashMap<String, QuestProgress> loaded = progressCache.get(uuid);
        if (loaded != null) {
            return loaded;
        }
        loaded = new ConcurrentHashMap<String, QuestProgress>();
        try (Connection conn = plugin.getDatabase().getConnection();
             PreparedStatement statement = conn.prepareStatement(
                     "SELECT quest_id, progress, completed_at, reset_at FROM player_quests WHERE uuid = ?")) {
            statement.setString(1, uuid.toString());
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    loaded.put(rs.getString(1), new QuestProgress(rs.getString(1), rs.getInt(2), rs.getLong(3), rs.getLong(4)));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to load quest progress: " + e.getMessage());
        }
        progressCache.put(uuid, loaded);
        return loaded;
    }

    private void saveProgressAsync(final UUID uuid, final QuestProgress progress) {
        plugin.getDatabase().runAsync(new Runnable() {
            @Override
            public void run() {
                try (Connection conn = plugin.getDatabase().getConnection();
                     PreparedStatement statement = conn.prepareStatement(
                             "INSERT OR REPLACE INTO player_quests (uuid, quest_id, progress, completed_at, reset_at) VALUES (?, ?, ?, ?, ?)")) {
                    statement.setString(1, uuid.toString());
                    statement.setString(2, progress.getQuestId());
                    statement.setInt(3, progress.getProgress());
                    statement.setLong(4, progress.getCompletedAt());
                    statement.setLong(5, progress.getResetAt());
                    statement.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().severe("Failed to save quest progress: " + e.getMessage());
                }
            }
        });
    }

    public void unload(UUID uuid) {
        progressCache.remove(uuid);
    }

    private boolean dailyReset() {
        return plugin.getConfigManager().get("quests").getConfig().getBoolean("daily-reset", true);
    }

    private long nextReset() {
        long now = System.currentTimeMillis();
        long day = 86400000L;
        return (now / day + 1) * day;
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

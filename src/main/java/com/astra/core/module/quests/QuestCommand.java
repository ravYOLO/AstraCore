package com.astra.core.module.quests;

import com.astra.core.AstraCorePlugin;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;

public class QuestCommand implements CommandExecutor {

    private final AstraCorePlugin plugin;

    public QuestCommand(AstraCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            return true;
        }
        Player player = (Player) sender;
        if (args.length == 0) {
            plugin.getMessageManager().send(sender, "quest-usage");
            return true;
        }
        String sub = args[0].toLowerCase();
        if ("list".equals(sub)) {
            list(player);
        } else if ("info".equals(sub)) {
            info(player, args);
        } else {
            plugin.getMessageManager().send(sender, "quest-usage");
        }
        return true;
    }

    private void list(Player player) {
        QuestManager manager = manager();
        if (manager.getQuests().isEmpty()) {
            plugin.getMessageManager().send(player, "quest-empty");
            return;
        }
        plugin.getMessageManager().send(player, "quest-header");
        Map<String, QuestProgress> progress = manager.getPlayerProgress(player.getUniqueId());
        for (Quest quest : manager.getQuests().values()) {
            QuestProgress p = progress.get(quest.getId());
            int value = p == null ? 0 : p.getProgress();
            plugin.getMessageManager().send(player, "quest-entry",
                    "id", quest.getId(),
                    "title", quest.getTitle(),
                    "progress", String.valueOf(value),
                    "target", String.valueOf(quest.getAmount()));
        }
    }

    private void info(Player player, String[] args) {
        if (args.length < 2) {
            plugin.getMessageManager().send(player, "quest-usage");
            return;
        }
        Quest quest = manager().getQuest(args[1]);
        if (quest == null) {
            plugin.getMessageManager().send(player, "quest-not-found", "id", args[1]);
            return;
        }
        QuestProgress p = manager().getPlayerProgress(player.getUniqueId()).get(quest.getId());
        int value = p == null ? 0 : p.getProgress();
        plugin.getMessageManager().send(player, "quest-progress",
                "id", quest.getId(),
                "progress", String.valueOf(value),
                "target", String.valueOf(quest.getAmount()));
    }

    private QuestManager manager() {
        return ((QuestsModule) plugin.getModuleManager().get("quests")).getManager();
    }
}

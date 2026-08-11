package com.astra.core.module.jobs;

import com.astra.core.AstraCorePlugin;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class JobCommand implements CommandExecutor {

    private final AstraCorePlugin plugin;

    public JobCommand(AstraCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            return true;
        }
        Player player = (Player) sender;
        if (args.length == 0) {
            plugin.getMessageManager().send(sender, "job-usage");
            return true;
        }
        String sub = args[0].toLowerCase();
        if ("list".equals(sub)) {
            list(player);
        } else if ("join".equals(sub)) {
            join(player, args);
        } else if ("leave".equals(sub)) {
            leave(player, args);
        } else if ("info".equals(sub)) {
            info(player, args);
        } else {
            plugin.getMessageManager().send(sender, "job-usage");
        }
        return true;
    }

    private void list(Player player) {
        JobManager manager = manager();
        plugin.getMessageManager().send(player, "job-header");
        java.util.Map<String, PlayerJob> playerJobs = manager.getPlayerJobs(player.getUniqueId());
        for (Job job : manager.getJobs().values()) {
            PlayerJob playerJob = playerJobs.get(job.getId());
            int level = playerJob == null ? 0 : playerJob.getLevel();
            plugin.getMessageManager().send(player, "job-entry",
                    "job", job.getId(),
                    "title", job.getTitle(),
                    "level", String.valueOf(level));
        }
    }

    private void join(Player player, String[] args) {
        if (args.length < 2) {
            plugin.getMessageManager().send(player, "job-usage");
            return;
        }
        Job job = manager().getJob(args[1]);
        if (job == null) {
            plugin.getMessageManager().send(player, "job-not-found", "job", args[1]);
            return;
        }
        manager().joinJob(player.getUniqueId(), job.getId());
        plugin.getMessageManager().send(player, "job-joined", "job", job.getId());
    }

    private void leave(Player player, String[] args) {
        if (args.length < 2) {
            plugin.getMessageManager().send(player, "job-usage");
            return;
        }
        if (!manager().getPlayerJobs(player.getUniqueId()).containsKey(args[1])) {
            plugin.getMessageManager().send(player, "job-no-job", "job", args[1]);
            return;
        }
        manager().leaveJob(player.getUniqueId(), args[1]);
        plugin.getMessageManager().send(player, "job-left", "job", args[1]);
    }

    private void info(Player player, String[] args) {
        if (args.length < 2) {
            plugin.getMessageManager().send(player, "job-usage");
            return;
        }
        Job job = manager().getJob(args[1]);
        if (job == null) {
            plugin.getMessageManager().send(player, "job-not-found", "job", args[1]);
            return;
        }
        PlayerJob playerJob = manager().getPlayerJobs(player.getUniqueId()).get(job.getId());
        int level = playerJob == null ? 1 : playerJob.getLevel();
        plugin.getMessageManager().send(player, "job-salary",
                "amount", com.astra.core.module.clans.Format.number(job.salaryForLevel(level)),
                "currency", job.getCurrency(),
                "level", String.valueOf(level));
    }

    private JobManager manager() {
        return ((JobsModule) plugin.getModuleManager().get("jobs")).getManager();
    }
}

package com.astra.core.module.jobs;

import com.astra.core.AstraCorePlugin;
import com.astra.core.core.module.CoreModule;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitRunnable;

public class JobsModule extends CoreModule implements Listener {

    private JobManager manager;

    public JobsModule(AstraCorePlugin plugin) {
        super(plugin, "jobs", "Jobs");
        plugin.getSchemaMigrator().register("jobs",
                "CREATE TABLE IF NOT EXISTS player_jobs(uuid TEXT, job_id TEXT, level INT, xp DOUBLE, PRIMARY KEY(uuid, job_id))");
    }

    @Override
    public void onEnable() {
        plugin.getConfigManager().register("jobs", "jobs.yml");
        manager = new JobManager(getPlugin());
        getPlugin().getServer().getPluginManager().registerEvents(this, getPlugin());
        getPlugin().getCommand("job").setExecutor(new JobCommand(getPlugin()));
        startSalaryTask();
    }

    @Override
    public void onDisable() {
    }

    @Override
    public void onReload() {
        plugin.getConfigManager().get("jobs").reload();
        manager.reload();
    }

    private void startSalaryTask() {
        long interval = plugin.getConfigManager().get("jobs").getConfig().getLong("salary-interval-minutes", 30);
        new BukkitRunnable() {
            @Override
            public void run() {
                manager.paySalaries();
            }
        }.runTaskTimer(plugin, interval * 1200L, interval * 1200L);
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        String material = event.getBlock().getType().name();
        for (Job job : manager.getJobs().values()) {
            if (job.getActions().contains(material)) {
                manager.addXp(event.getPlayer().getUniqueId(), job.getId(), job.getXpPerAction());
                return;
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        manager.unload(event.getPlayer().getUniqueId());
    }

    public JobManager getManager() {
        return manager;
    }
}

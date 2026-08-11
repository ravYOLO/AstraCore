package com.astra.core.module.clans;

import com.astra.core.AstraCorePlugin;
import com.astra.core.core.module.CoreModule;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

public class ClansModule extends CoreModule implements Listener {

    private ClanManager manager;
    private WarManager warManager;

    public ClansModule(AstraCorePlugin plugin) {
        super(plugin, "clans", "Clans");
        plugin.getSchemaMigrator().register("clans",
                "CREATE TABLE IF NOT EXISTS clans(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT UNIQUE, tag TEXT UNIQUE, leader_uuid TEXT, bank DOUBLE, created_at BIGINT)",
                "CREATE TABLE IF NOT EXISTS clan_members(clan_id INT, uuid TEXT, role TEXT, PRIMARY KEY(clan_id, uuid))",
                "CREATE TABLE IF NOT EXISTS clan_alliances(clan_a INT, clan_b INT, PRIMARY KEY(clan_a, clan_b))",
                "CREATE TABLE IF NOT EXISTS clan_wars(id INTEGER PRIMARY KEY AUTOINCREMENT, clan_a INT, clan_b INT, starts_at BIGINT, ends_at BIGINT, score_a INT, score_b INT)");
    }

    @Override
    public void onEnable() {
        plugin.getConfigManager().register("clans", "clans.yml");
        manager = new ClanManager(getPlugin());
        warManager = new WarManager(getPlugin());
        manager.loadAll();
        warManager.start();
        getPlugin().getServer().getPluginManager().registerEvents(this, getPlugin());
        getPlugin().getCommand("clan").setExecutor(new ClanCommand(getPlugin()));
    }

    @Override
    public void onDisable() {
    }

    @Override
    public void onReload() {
        plugin.getConfigManager().get("clans").reload();
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer != null) {
            warManager.addScore(killer.getUniqueId());
        }
    }

    public ClanManager getManager() {
        return manager;
    }

    public WarManager getWarManager() {
        return warManager;
    }
}

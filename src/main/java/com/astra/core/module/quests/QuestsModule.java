package com.astra.core.module.quests;

import com.astra.core.AstraCorePlugin;
import com.astra.core.core.module.CoreModule;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class QuestsModule extends CoreModule implements Listener {

    private QuestManager manager;

    public QuestsModule(AstraCorePlugin plugin) {
        super(plugin, "quests", "Quests");
        plugin.getSchemaMigrator().register("quests",
                "CREATE TABLE IF NOT EXISTS player_quests(uuid TEXT, quest_id TEXT, progress INT, completed_at BIGINT, reset_at BIGINT, PRIMARY KEY(uuid, quest_id))");
    }

    @Override
    public void onEnable() {
        plugin.getConfigManager().register("quests", "quests.yml");
        manager = new QuestManager(getPlugin());
        getPlugin().getServer().getPluginManager().registerEvents(this, getPlugin());
        getPlugin().getCommand("quest").setExecutor(new QuestCommand(getPlugin()));
    }

    @Override
    public void onDisable() {
    }

    @Override
    public void onReload() {
        plugin.getConfigManager().get("quests").reload();
        manager.reload();
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (player.isOp() && player.getInventory().getItemInMainHand() == null) {
            return;
        }
        manager.addProgress(player.getUniqueId(), Quest.Type.BREAK, event.getBlock().getType().name(), 1);
    }

    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        if (event.getEntity() instanceof Player) {
            return;
        }
        Player killer = event.getEntity().getKiller();
        if (killer != null) {
            manager.addProgress(killer.getUniqueId(), Quest.Type.KILL, event.getEntity().getType().name(), 1);
        }
    }

    @EventHandler
    public void onCraft(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        Player player = (Player) event.getWhoClicked();
        Material result = event.getRecipe().getResult().getType();
        int count = event.getRecipe().getResult().getAmount();
        manager.addProgress(player.getUniqueId(), Quest.Type.CRAFT, result.name(), count);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        manager.unload(event.getPlayer().getUniqueId());
    }

    public QuestManager getManager() {
        return manager;
    }
}

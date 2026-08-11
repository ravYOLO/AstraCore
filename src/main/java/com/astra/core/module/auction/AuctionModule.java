package com.astra.core.module.auction;

import com.astra.core.AstraCorePlugin;
import com.astra.core.core.module.CoreModule;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public class AuctionModule extends CoreModule implements Listener {

    private AuctionManager manager;

    public AuctionModule(AstraCorePlugin plugin) {
        super(plugin, "auction", "Auction House");
        plugin.getSchemaMigrator().register("auction",
                "CREATE TABLE IF NOT EXISTS auctions(id INTEGER PRIMARY KEY AUTOINCREMENT, seller_uuid TEXT, item_blob TEXT, currency TEXT, price DOUBLE, bidder_uuid TEXT, bid DOUBLE, expires_at BIGINT)");
    }

    @Override
    public void onEnable() {
        plugin.getConfigManager().register("auction", "auction.yml");
        manager = new AuctionManager(getPlugin());
        manager.loadAll();
        manager.start();
        getPlugin().getServer().getPluginManager().registerEvents(this, getPlugin());
        getPlugin().getCommand("ah").setExecutor(new AuctionCommand(getPlugin()));
    }

    @Override
    public void onDisable() {
    }

    @Override
    public void onReload() {
        plugin.getConfigManager().get("auction").reload();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        for (Auction auction : manager.getActive()) {
            if (auction.getSellerUuid().equals(player.getUniqueId())) {
                plugin.getMessageManager().send(player, "ah-returned");
            }
        }
    }

    public AuctionManager getManager() {
        return manager;
    }
}

package com.astra.core.module.auction;

import com.astra.core.AstraCorePlugin;
import com.astra.core.core.cache.CacheManager;
import com.astra.core.module.economy.EconomyService;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.StringReader;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class AuctionManager {

    private final AstraCorePlugin plugin;
    private final CacheManager.Cache<Integer, Auction> auctions;

    public AuctionManager(AstraCorePlugin plugin) {
        this.plugin = plugin;
        this.auctions = plugin.getCacheManager().create("auctions");
    }

    public void start() {
        new BukkitRunnable() {
            @Override
            public void run() {
                resolveExpired();
            }
        }.runTaskTimer(plugin, 600L, 600L);
    }

    public void loadAll() {
        try (Connection conn = plugin.getDatabase().getConnection();
             Statement statement = conn.createStatement();
             ResultSet rs = statement.executeQuery("SELECT id, seller_uuid, item_blob, currency, price, bidder_uuid, bid, expires_at FROM auctions")) {
            while (rs.next()) {
                String bidderRaw = rs.getString(6);
                Auction auction = new Auction(rs.getInt(1), UUID.fromString(rs.getString(2)), rs.getString(3), rs.getString(4),
                        rs.getDouble(5), bidderRaw == null ? null : UUID.fromString(bidderRaw), rs.getDouble(7), rs.getLong(8));
                auctions.put(auction.getId(), auction);
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to load auctions: " + e.getMessage());
        }
    }

    public boolean createAuction(Player seller, ItemStack item, String currency, double price) {
        double feePercent = plugin.getConfigManager().get("auction").getConfig().getDouble("fee-percent", 5);
        double fee = price * feePercent / 100.0;
        EconomyService economy = economy();
        if (fee > 0 && !economy.withdraw(seller.getUniqueId(), currency, fee, true)) {
            return false;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("item", item);
        String blob = yaml.saveToString();
        final long duration = (long) plugin.getConfigManager().get("auction").getConfig().getDouble("duration-hours", 24) * 3600000L;
        try (Connection conn = plugin.getDatabase().getConnection();
             PreparedStatement statement = conn.prepareStatement(
                     "INSERT INTO auctions (seller_uuid, item_blob, currency, price, bidder_uuid, bid, expires_at) VALUES (?, ?, ?, ?, NULL, 0, ?)",
                     Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, seller.getUniqueId().toString());
            statement.setString(2, blob);
            statement.setString(3, currency);
            statement.setDouble(4, price);
            statement.setLong(5, System.currentTimeMillis() + duration);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    auctions.put(keys.getInt(1), new Auction(keys.getInt(1), seller.getUniqueId(), blob, currency, price, null, 0, System.currentTimeMillis() + duration));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to create auction: " + e.getMessage());
            if (fee > 0) {
                economy.deposit(seller.getUniqueId(), currency, fee, true);
            }
            return false;
        }
        return true;
    }

    public boolean buyout(Player buyer, Auction auction) {
        if (auctions.get(auction.getId()) == null) {
            return false;
        }
        EconomyService economy = economy();
        double amount = auction.getBid() > 0 ? auction.getBid() : auction.getPrice();
        if (!economy.withdraw(buyer.getUniqueId(), auction.getCurrency(), amount, true)) {
            return false;
        }
        ItemStack item = auction.getItem();
        if (item != null) {
            Map<Integer, ItemStack> leftover = buyer.getInventory().addItem(item);
            if (!leftover.isEmpty()) {
                economy.deposit(buyer.getUniqueId(), auction.getCurrency(), amount, true);
                return false;
            }
        }
        if (auction.getBidderUuid() != null && !auction.getBidderUuid().equals(buyer.getUniqueId())) {
            Player oldBidder = Bukkit.getPlayer(auction.getBidderUuid());
            if (oldBidder != null) {
                economy.deposit(oldBidder.getUniqueId(), auction.getCurrency(), auction.getBid(), true);
                plugin.getMessageManager().send(oldBidder, "ah-outbid", "amount", com.astra.core.module.clans.Format.number(auction.getBid()));
            }
        }
        economy.deposit(auction.getSellerUuid(), auction.getCurrency(), amount, true);
        Player seller = Bukkit.getPlayer(auction.getSellerUuid());
        if (seller != null) {
            plugin.getMessageManager().send(seller, "ah-sold-notify", "amount", com.astra.core.module.clans.Format.number(amount), "currency", auction.getCurrency());
        }
        removeAuction(auction);
        return true;
    }

    private void resolveExpired() {
        List<Auction> expired = new ArrayList<Auction>();
        long now = System.currentTimeMillis();
        for (Auction auction : auctions.snapshot().values()) {
            if (auction.getExpiresAt() <= now) {
                expired.add(auction);
            }
        }
        for (Auction auction : expired) {
            if (auction.getBidderUuid() != null) {
                EconomyService economy = economy();
                economy.deposit(auction.getSellerUuid(), auction.getCurrency(), auction.getBid(), true);
                Player seller = Bukkit.getPlayer(auction.getSellerUuid());
                if (seller != null) {
                    plugin.getMessageManager().send(seller, "ah-sold-notify", "amount", com.astra.core.module.clans.Format.number(auction.getBid()), "currency", auction.getCurrency());
                }
            } else {
                returnToSeller(auction);
            }
            removeAuction(auction);
        }
    }

    private void returnToSeller(Auction auction) {
        Player seller = Bukkit.getPlayer(auction.getSellerUuid());
        if (seller != null) {
            ItemStack item = auction.getItem();
            if (item != null) {
                Map<Integer, ItemStack> leftover = seller.getInventory().addItem(item);
                if (!leftover.isEmpty()) {
                    seller.getWorld().dropItemNaturally(seller.getLocation(), leftover.get(0));
                }
            }
            plugin.getMessageManager().send(seller, "ah-returned");
        }
    }

    private void removeAuction(Auction auction) {
        auctions.remove(auction.getId());
        plugin.getDatabase().runAsync(new Runnable() {
            @Override
            public void run() {
                try (Connection conn = plugin.getDatabase().getConnection();
                     PreparedStatement statement = conn.prepareStatement("DELETE FROM auctions WHERE id = ?")) {
                    statement.setInt(1, auction.getId());
                    statement.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().severe("Failed to remove auction: " + e.getMessage());
                }
            }
        });
    }

    public List<Auction> getActive() {
        return new ArrayList<Auction>(auctions.snapshot().values());
    }

    private EconomyService economy() {
        return ((com.astra.core.module.economy.EconomyModule) plugin.getModuleManager().get("economy")).getService();
    }
}

package com.astra.core.module.claims;

import com.astra.core.AstraCorePlugin;
import com.astra.core.core.module.CoreModule;
import com.astra.core.module.clans.Clan;
import com.astra.core.module.clans.ClanManager;
import com.astra.core.module.clans.EconomyProxy;
import com.astra.core.module.clans.Format;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;

public class ClaimsModule extends CoreModule implements Listener {

    private ClaimManager manager;

    public ClaimsModule(AstraCorePlugin plugin) {
        super(plugin, "claims", "Claims");
        plugin.getSchemaMigrator().register("claims",
                "CREATE TABLE IF NOT EXISTS claims(world TEXT, chunk_x INT, chunk_z INT, owner_clan_id INT, price DOUBLE, expires_at BIGINT, flags TEXT, trusted TEXT, PRIMARY KEY(world, chunk_x, chunk_z))");
    }

    @Override
    public void onEnable() {
        plugin.getConfigManager().register("claims", "claims.yml");
        manager = new ClaimManager(getPlugin());
        manager.loadAll();
        getPlugin().getServer().getPluginManager().registerEvents(this, getPlugin());
        getPlugin().getCommand("claim").setExecutor(new ClaimCommand(getPlugin()));
        startRentTask();
    }

    @Override
    public void onDisable() {
    }

    @Override
    public void onReload() {
        plugin.getConfigManager().get("claims").reload();
    }

    private void startRentTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                processRent();
            }
        }.runTaskTimer(plugin, 6000L, 6000L);
    }

    private void processRent() {
        long now = System.currentTimeMillis();
        double price = plugin.getConfigManager().get("claims").getConfig().getDouble("rent-price", 100);
        String currency = plugin.getConfigManager().get("claims").getConfig().getString("rent-currency", "coins");
        long period = (long) plugin.getConfigManager().get("claims").getConfig().getDouble("rent-period-days", 7) * 86400000L;
        List<ChunkClaim> expired = new ArrayList<ChunkClaim>();
        for (ChunkClaim claim : manager().getAll()) {
            if (claim.getExpiresAt() > now) {
                continue;
            }
            Clan clan = clans().getClan(claim.getClanId());
            if (clan != null && clan.getBank() >= price) {
                clan.setBank(clan.getBank() - price);
                clans().saveBank(clan);
                claim.setExpiresAt(now + period);
                manager().save(claim);
                notifyClan(clan, "claim-rent-paid",
                        "amount", Format.number(price),
                        "currency", economy().defaultCurrencyName(),
                        "x", String.valueOf(claim.getChunkX() * 16),
                        "z", String.valueOf(claim.getChunkZ() * 16));
            } else {
                expired.add(claim);
            }
        }
        for (ChunkClaim claim : expired) {
            Clan clan = clans().getClan(claim.getClanId());
            manager().unclaim(claim);
            if (clan != null) {
                notifyClan(clan, "claim-expired",
                        "world", claim.getWorld(),
                        "x", String.valueOf(claim.getChunkX() * 16),
                        "z", String.valueOf(claim.getChunkZ() * 16));
            }
        }
    }

    private void notifyClan(Clan clan, String key, String... replacements) {
        for (java.util.UUID uuid : clan.getMembers().keySet()) {
            Player player = getPlugin().getServer().getPlayer(uuid);
            if (player != null) {
                getPlugin().getMessageManager().send(player, key, replacements);
            }
        }
    }

    private boolean canBuild(Player player, Block block) {
        ChunkClaim claim = manager().getClaim(block.getChunk());
        if (claim == null) {
            return true;
        }
        Clan clan = clans().getClanByPlayer(player.getUniqueId());
        if (clan != null && claim.getClanId() == clan.getId()) {
            return true;
        }
        return claim.isTrusted(player.getUniqueId());
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        if (!canBuild(event.getPlayer(), event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        if (!canBuild(event.getPlayer(), event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onExplode(EntityExplodeEvent event) {
        List<Block> toRemove = new ArrayList<Block>();
        for (Block block : event.blockList()) {
            ChunkClaim claim = manager().getClaim(block.getChunk());
            if (claim != null && !claim.getFlag("explosions")) {
                toRemove.add(block);
            }
        }
        event.blockList().removeAll(toRemove);
    }

    public ClaimManager getManager() {
        return manager;
    }

    private ClaimManager manager() {
        return manager;
    }

    private ClanManager clans() {
        return ((com.astra.core.module.clans.ClansModule) plugin.getModuleManager().get("clans")).getManager();
    }

    private EconomyProxy economy() {
        return new EconomyProxy(plugin);
    }
}

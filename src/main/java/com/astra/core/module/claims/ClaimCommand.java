package com.astra.core.module.claims;

import com.astra.core.AstraCorePlugin;
import com.astra.core.module.clans.Clan;
import com.astra.core.module.clans.ClanManager;
import com.astra.core.module.clans.EconomyProxy;
import com.astra.core.module.clans.Format;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.UUID;

public class ClaimCommand implements CommandExecutor {

    private final AstraCorePlugin plugin;

    public ClaimCommand(AstraCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            return true;
        }
        Player player = (Player) sender;
        if (args.length == 0) {
            plugin.getMessageManager().send(sender, "claim-usage");
            return true;
        }
        String sub = args[0].toLowerCase();
        if ("claim".equals(sub)) {
            claim(player);
        } else if ("unclaim".equals(sub)) {
            unclaim(player);
        } else if ("trust".equals(sub)) {
            trust(player, args);
        } else if ("untrust".equals(sub)) {
            untrust(player, args);
        } else if ("flags".equals(sub)) {
            flags(player, args);
        } else if ("info".equals(sub)) {
            info(player);
        } else {
            plugin.getMessageManager().send(sender, "claim-usage");
        }
        return true;
    }

    private void claim(Player player) {
        Clan clan = clans().getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            plugin.getMessageManager().send(player, "claim-no-clan");
            return;
        }
        Chunk chunk = player.getLocation().getChunk();
        ChunkClaim existing = manager().getClaim(chunk);
        if (existing != null) {
            Clan owner = clans().getClan(existing.getClanId());
            plugin.getMessageManager().send(player, "claim-foreign", "tag", owner == null ? "?" : owner.getName());
            return;
        }
        double price = plugin.getConfigManager().get("claims").getConfig().getDouble("rent-price", 100);
        String currency = plugin.getConfigManager().get("claims").getConfig().getString("rent-currency", "coins");
        long period = (long) plugin.getConfigManager().get("claims").getConfig().getDouble("rent-period-days", 7) * 86400000L;
        EconomyProxy economy = economy();
        if (clan.getBank() < price) {
            plugin.getMessageManager().send(player, "clan-bank-low");
            return;
        }
        clan.setBank(clan.getBank() - price);
        clans().saveBank(clan);
        manager().claimChunk(chunk, clan, price, System.currentTimeMillis() + period);
        com.astra.core.module.audit.AuditModule auditModule =
                (com.astra.core.module.audit.AuditModule) plugin.getModuleManager().get("audit");
        if (auditModule != null) {
            auditModule.getManager().log("claims", player.getUniqueId(), null, "claim",
                    chunk.getWorld().getName() + ";" + chunk.getX() + ";" + chunk.getZ());
        }
        plugin.getMessageManager().send(player, "claim-created",
                "price", Format.number(price), "currency", economy.defaultCurrencyName());
    }

    private void unclaim(Player player) {
        Clan clan = clans().getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            plugin.getMessageManager().send(player, "claim-no-clan");
            return;
        }
        ChunkClaim claim = manager().getClaim(player.getLocation().getChunk());
        if (claim == null || claim.getClanId() != clan.getId()) {
            plugin.getMessageManager().send(player, "claim-not-owner");
            return;
        }
        manager().unclaim(claim);
        plugin.getMessageManager().send(player, "claim-unclaimed");
    }

    private void trust(Player player, String[] args) {
        if (args.length < 2) {
            plugin.getMessageManager().send(player, "claim-usage");
            return;
        }
        ChunkClaim claim = ownClaim(player);
        if (claim == null) {
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            plugin.getMessageManager().send(player, "pay-unknown-player", "player", args[1]);
            return;
        }
        claim.addTrusted(target.getUniqueId());
        manager().save(claim);
        plugin.getMessageManager().send(player, "claim-trusted", "player", target.getName());
    }

    private void untrust(Player player, String[] args) {
        if (args.length < 2) {
            plugin.getMessageManager().send(player, "claim-usage");
            return;
        }
        ChunkClaim claim = ownClaim(player);
        if (claim == null) {
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            plugin.getMessageManager().send(player, "pay-unknown-player", "player", args[1]);
            return;
        }
        claim.removeTrusted(target.getUniqueId());
        manager().save(claim);
        plugin.getMessageManager().send(player, "claim-untrusted", "player", target.getName());
    }

    private void flags(Player player, String[] args) {
        if (args.length < 3) {
            plugin.getMessageManager().send(player, "claim-flags-usage");
            return;
        }
        ChunkClaim claim = ownClaim(player);
        if (claim == null) {
            return;
        }
        boolean value = Boolean.parseBoolean(args[2]);
        claim.setFlag(args[1].toLowerCase(), value);
        manager().save(claim);
        plugin.getMessageManager().send(player, "claim-flag-set",
                "flag", args[1].toLowerCase(), "value", String.valueOf(value));
    }

    private void info(Player player) {
        ChunkClaim claim = manager().getClaim(player.getLocation().getChunk());
        if (claim == null) {
            plugin.getMessageManager().send(player, "claim-usage");
            return;
        }
        Clan owner = clans().getClan(claim.getClanId());
        plugin.getMessageManager().send(player, "claim-info",
                "world", claim.getWorld(),
                "x", String.valueOf(claim.getChunkX() * 16),
                "z", String.valueOf(claim.getChunkZ() * 16),
                "tag", owner == null ? "?" : owner.getName(),
                "time", Format.time(claim.getExpiresAt()));
    }

    private ChunkClaim ownClaim(Player player) {
        Clan clan = clans().getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            plugin.getMessageManager().send(player, "claim-no-clan");
            return null;
        }
        ChunkClaim claim = manager().getClaim(player.getLocation().getChunk());
        if (claim == null || claim.getClanId() != clan.getId()) {
            plugin.getMessageManager().send(player, "claim-not-owner");
            return null;
        }
        return claim;
    }

    private ClaimManager manager() {
        return ((ClaimsModule) plugin.getModuleManager().get("claims")).getManager();
    }

    private ClanManager clans() {
        return ((com.astra.core.module.clans.ClansModule) plugin.getModuleManager().get("clans")).getManager();
    }

    private EconomyProxy economy() {
        return new EconomyProxy(plugin);
    }
}

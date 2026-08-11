package com.astra.core.module.clans;

import com.astra.core.AstraCorePlugin;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.UUID;

public class ClanCommand implements CommandExecutor {

    private final AstraCorePlugin plugin;

    public ClanCommand(AstraCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            return true;
        }
        Player player = (Player) sender;
        if (args.length == 0) {
            plugin.getMessageManager().send(sender, "clan-usage");
            return true;
        }
        String sub = args[0].toLowerCase();
        if ("create".equals(sub)) {
            create(player, args);
        } else if ("invite".equals(sub)) {
            invite(player, args);
        } else if ("join".equals(sub)) {
            join(player, args);
        } else if ("leave".equals(sub)) {
            leave(player);
        } else if ("info".equals(sub)) {
            info(player);
        } else if ("chat".equals(sub)) {
            chat(player, args);
        } else if ("deposit".equals(sub)) {
            deposit(player, args);
        } else if ("withdraw".equals(sub)) {
            withdraw(player, args);
        } else if ("war".equals(sub)) {
            war(player, args);
        } else if ("alliance".equals(sub)) {
            alliance(player, args);
        } else if ("kick".equals(sub)) {
            kick(player, args);
        } else if ("disband".equals(sub)) {
            disband(player);
        } else {
            plugin.getMessageManager().send(sender, "clan-usage");
        }
        return true;
    }

    private void create(Player player, String[] args) {
        if (args.length < 3) {
            plugin.getMessageManager().send(player, "clan-usage");
            return;
        }
        if (manager().getClanByPlayer(player.getUniqueId()) != null) {
            plugin.getMessageManager().send(player, "clan-already");
            return;
        }
        if (manager().getClanByName(args[1]) != null) {
            plugin.getMessageManager().send(player, "clan-exists");
            return;
        }
        Clan clan = manager().createClan(args[1], args[2], player.getUniqueId());
        if (clan != null) {
            audit(player, "clan-create", clan.getName());
            plugin.getMessageManager().send(player, "clan-created", "name", clan.getName());
        }
    }

    private void audit(Player player, String action, String data) {
        com.astra.core.module.audit.AuditModule module =
                (com.astra.core.module.audit.AuditModule) plugin.getModuleManager().get("audit");
        if (module != null) {
            module.getManager().log("clans", player.getUniqueId(), null, action, data);
        }
    }

    private void invite(Player player, String[] args) {
        if (args.length < 2) {
            plugin.getMessageManager().send(player, "clan-usage");
            return;
        }
        Clan clan = manager().getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            plugin.getMessageManager().send(player, "clan-no-clan");
            return;
        }
        if (!clan.canManage(player.getUniqueId())) {
            plugin.getMessageManager().send(player, "clan-not-leader");
            return;
        }
        if (clan.getMemberCount() >= manager().getMaxMembers()) {
            plugin.getMessageManager().send(player, "clan-full");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            plugin.getMessageManager().send(player, "pay-unknown-player", "player", args[1]);
            return;
        }
        manager().invite(clan, target.getName());
        plugin.getMessageManager().send(player, "clan-invite-sent", "player", target.getName());
        plugin.getMessageManager().send(target, "clan-invite-received",
                "player", player.getName(),
                "name", clan.getName());
    }

    private void join(Player player, String[] args) {
        if (args.length < 2) {
            plugin.getMessageManager().send(player, "clan-usage");
            return;
        }
        if (manager().getClanByPlayer(player.getUniqueId()) != null) {
            plugin.getMessageManager().send(player, "clan-already");
            return;
        }
        Clan clan = manager().getInvite(player.getName());
        if (clan == null || !clan.getName().equalsIgnoreCase(args[1])) {
            plugin.getMessageManager().send(player, "clan-not-invited");
            return;
        }
        if (clan.getMemberCount() >= manager().getMaxMembers()) {
            plugin.getMessageManager().send(player, "clan-full");
            return;
        }
        clan.addMember(player.getUniqueId(), Clan.Role.MEMBER);
        manager().saveMember(clan, player.getUniqueId(), Clan.Role.MEMBER);
        manager().clearInvite(player.getName());
        plugin.getMessageManager().send(player, "clan-joined", "name", clan.getName());
    }

    private void leave(Player player) {
        Clan clan = manager().getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            plugin.getMessageManager().send(player, "clan-no-clan");
            return;
        }
        if (clan.isLeader(player.getUniqueId())) {
            plugin.getMessageManager().send(player, "clan-not-leader");
            return;
        }
        manager().removeMember(clan, player.getUniqueId());
        plugin.getMessageManager().send(player, "clan-left");
    }

    private void info(Player player) {
        Clan clan = manager().getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            plugin.getMessageManager().send(player, "clan-no-clan");
            return;
        }
        plugin.getMessageManager().send(player, "clan-info-header", "name", clan.getName(), "tag", clan.getTag());
        for (UUID uuid : clan.getMembers().keySet()) {
            String roleKey = clan.getRole(uuid) == Clan.Role.LEADER ? "clan-role-leader"
                    : clan.getRole(uuid) == Clan.Role.OFFICER ? "clan-role-officer" : "clan-role-member";
            plugin.getMessageManager().send(player, "clan-info-member",
                    "role", plugin.getMessageManager().get(roleKey),
                    "player", Bukkit.getOfflinePlayer(uuid).getName());
        }
    }

    private void chat(Player player, String[] args) {
        if (args.length < 2) {
            plugin.getMessageManager().send(player, "clan-usage");
            return;
        }
        Clan clan = manager().getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            plugin.getMessageManager().send(player, "clan-no-clan");
            return;
        }
        StringBuilder message = new StringBuilder();
        for (int i = 1; i < args.length; i++) {
            if (i > 1) {
                message.append(' ');
            }
            message.append(args[i]);
        }
        String line = plugin.getMessageManager().get("clan-info-header", "name", clan.getName(), "tag", clan.getTag());
        for (UUID uuid : clan.getMembers().keySet()) {
            Player member = Bukkit.getPlayer(uuid);
            if (member != null) {
                member.sendMessage(line + " " + player.getName() + ": " + message);
            }
        }
    }

    private void deposit(Player player, String[] args) {
        if (args.length < 2) {
            plugin.getMessageManager().send(player, "clan-usage");
            return;
        }
        Clan clan = manager().getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            plugin.getMessageManager().send(player, "clan-no-clan");
            return;
        }
        double amount = parseAmount(player, args[1]);
        if (amount <= 0) {
            return;
        }
        EconomyProxy economy = economy();
        if (!economy.withdraw(player.getUniqueId(), economy.defaultCurrency(), amount)) {
            plugin.getMessageManager().send(player, "pay-insufficient", "currency", economy.defaultCurrencyName());
            return;
        }
        clan.setBank(clan.getBank() + amount);
        manager().saveBank(clan);
        plugin.getMessageManager().send(player, "clan-bank-deposit",
                "amount", Format.number(amount), "currency", economy.defaultCurrencyName());
    }

    private void withdraw(Player player, String[] args) {
        if (args.length < 2) {
            plugin.getMessageManager().send(player, "clan-usage");
            return;
        }
        Clan clan = manager().getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            plugin.getMessageManager().send(player, "clan-no-clan");
            return;
        }
        if (!clan.canManage(player.getUniqueId())) {
            plugin.getMessageManager().send(player, "clan-not-leader");
            return;
        }
        double amount = parseAmount(player, args[1]);
        if (amount <= 0) {
            return;
        }
        if (clan.getBank() < amount) {
            plugin.getMessageManager().send(player, "clan-bank-low");
            return;
        }
        clan.setBank(clan.getBank() - amount);
        manager().saveBank(clan);
        economy().deposit(player.getUniqueId(), economy().defaultCurrency(), amount);
        plugin.getMessageManager().send(player, "clan-bank-withdraw",
                "amount", Format.number(amount), "currency", economy().defaultCurrencyName());
    }

    private void war(Player player, String[] args) {
        if (args.length < 2) {
            plugin.getMessageManager().send(player, "clan-usage");
            return;
        }
        Clan clan = manager().getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            plugin.getMessageManager().send(player, "clan-no-clan");
            return;
        }
        if (!clan.isLeader(player.getUniqueId())) {
            plugin.getMessageManager().send(player, "clan-not-leader");
            return;
        }
        Clan target = manager().getClanByTag(args[1]);
        if (target == null) {
            plugin.getMessageManager().send(player, "clan-not-found", "name", args[1]);
            return;
        }
        long duration = plugin.getConfigManager().get("clans").getConfig().getLong("war-duration-minutes", 1440);
        long endsAt = System.currentTimeMillis() + duration * 60000;
        ((ClansModule) plugin.getModuleManager().get("clans")).getWarManager().declareWar(clan, target, endsAt);
        plugin.getMessageManager().send(player, "clan-war-declared", "tag", target.getTag(), "time", Format.time(endsAt));
        for (UUID uuid : target.getMembers().keySet()) {
            Player member = Bukkit.getPlayer(uuid);
            if (member != null) {
                plugin.getMessageManager().send(member, "clan-war-declared", "tag", clan.getTag(), "time", Format.time(endsAt));
            }
        }
    }

    private void alliance(Player player, String[] args) {
        if (args.length < 2) {
            plugin.getMessageManager().send(player, "clan-usage");
            return;
        }
        Clan clan = manager().getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            plugin.getMessageManager().send(player, "clan-no-clan");
            return;
        }
        if (!clan.isLeader(player.getUniqueId())) {
            plugin.getMessageManager().send(player, "clan-not-leader");
            return;
        }
        Clan target = manager().getClanByTag(args[1]);
        if (target == null) {
            plugin.getMessageManager().send(player, "clan-not-found", "name", args[1]);
            return;
        }
        if (clan.isAllied(target.getId()) || target.isAllied(clan.getId())) {
            plugin.getMessageManager().send(player, "clan-alliance-exists");
            return;
        }
        manager().addAlliance(clan, target);
        plugin.getMessageManager().send(player, "clan-alliance", "tag", target.getTag());
        for (UUID uuid : target.getMembers().keySet()) {
            Player member = Bukkit.getPlayer(uuid);
            if (member != null) {
                plugin.getMessageManager().send(member, "clan-alliance", "tag", clan.getTag());
            }
        }
    }

    private void kick(Player player, String[] args) {
        if (args.length < 2) {
            plugin.getMessageManager().send(player, "clan-usage");
            return;
        }
        Clan clan = manager().getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            plugin.getMessageManager().send(player, "clan-no-clan");
            return;
        }
        if (!clan.canManage(player.getUniqueId())) {
            plugin.getMessageManager().send(player, "clan-not-leader");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null || !clan.isMember(target.getUniqueId())) {
            plugin.getMessageManager().send(player, "pay-unknown-player", "player", args[1]);
            return;
        }
        manager().removeMember(clan, target.getUniqueId());
        plugin.getMessageManager().send(player, "clan-kicked", "player", target.getName());
    }

    private void disband(Player player) {
        Clan clan = manager().getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            plugin.getMessageManager().send(player, "clan-no-clan");
            return;
        }
        if (!clan.isLeader(player.getUniqueId())) {
            plugin.getMessageManager().send(player, "clan-not-leader");
            return;
        }
        manager().disbandClan(clan);
        plugin.getMessageManager().send(player, "clan-disbanded", "name", clan.getName());
    }

    private double parseAmount(Player player, String raw) {
        try {
            double amount = Double.parseDouble(raw);
            if (Double.isFinite(amount)) {
                return amount;
            }
        } catch (NumberFormatException e) {
        }
        plugin.getMessageManager().send(player, "admin-amount-invalid", "amount", raw);
        return Double.NaN;
    }

    private ClanManager manager() {
        return ((ClansModule) plugin.getModuleManager().get("clans")).getManager();
    }

    private EconomyProxy economy() {
        return new EconomyProxy(plugin);
    }
}

package com.astra.core.module.auction;

import com.astra.core.AstraCorePlugin;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class AuctionCommand implements CommandExecutor {

    private final AstraCorePlugin plugin;

    public AuctionCommand(AstraCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            return true;
        }
        Player player = (Player) sender;
        if (args.length == 0) {
            plugin.getMessageManager().send(sender, "ah-usage");
            return true;
        }
        String sub = args[0].toLowerCase();
        if ("sell".equals(sub)) {
            sell(player, args);
        } else if ("browse".equals(sub)) {
            browse(player);
        } else {
            plugin.getMessageManager().send(sender, "ah-usage");
        }
        return true;
    }

    private void sell(Player player, String[] args) {
        if (args.length < 2) {
            plugin.getMessageManager().send(player, "ah-usage");
            return;
        }
        ItemStack held = player.getInventory().getItemInMainHand();
        if (held == null || held.getType() == Material.AIR) {
            plugin.getMessageManager().send(player, "ah-no-item");
            return;
        }
        double price;
        try {
            price = Double.parseDouble(args[1]);
            if (!Double.isFinite(price) || price <= 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            plugin.getMessageManager().send(player, "admin-amount-invalid", "amount", args[1]);
            return;
        }
        String currency = args.length >= 3 ? args[2] : new com.astra.core.module.clans.EconomyProxy(plugin).defaultCurrency();
        boolean success = manager().createAuction(player, held.clone(), currency, price);
        if (!success) {
            plugin.getMessageManager().send(player, "pay-insufficient", "currency", currency);
            return;
        }
        held.setAmount(held.getAmount() - 1);
        if (held.getAmount() <= 0) {
            player.getInventory().setItemInMainHand(null);
        }
        plugin.getMessageManager().send(player, "ah-sold",
                "price", com.astra.core.module.clans.Format.number(price),
                "currency", currency);
    }

    private void browse(Player player) {
        final List<Auction> auctions = manager().getActive();
        List<ItemStack> items = new ArrayList<ItemStack>();
        for (Auction auction : auctions) {
            ItemStack item = auction.getItem();
            if (item == null) {
                continue;
            }
            ItemMeta meta = item.getItemMeta();
            List<String> lore = new ArrayList<String>();
            String amount = com.astra.core.module.clans.Format.number(auction.getBid() > 0 ? auction.getBid() : auction.getPrice());
            lore.add(ChatColor.YELLOW + "Price: " + ChatColor.WHITE + amount + " " + auction.getCurrency());
            lore.add(ChatColor.GRAY + "Seller: " + plugin.getServer().getOfflinePlayer(auction.getSellerUuid()).getName());
            lore.add(ChatColor.GRAY + "Click to buy");
            meta.setLore(lore);
            item.setItemMeta(meta);
            items.add(item);
        }
        plugin.getGuiFactory().open(player, plugin.getMessageManager().get("ah-listing"), items,
                new com.astra.core.core.gui.GuiFactory.ClickHandler() {
                    @Override
                    public void onClick(Player clicker, int index, org.bukkit.event.inventory.InventoryClickEvent event) {
                        if (index < 0 || index >= auctions.size()) {
                            return;
                        }
                        Auction auction = auctions.get(index);
                        if (auction.getSellerUuid().equals(clicker.getUniqueId())) {
                            return;
                        }
                        if (manager().buyout(clicker, auction)) {
                            plugin.getMessageManager().send(clicker, "ah-bid",
                                    "amount", com.astra.core.module.clans.Format.number(auction.getBid() > 0 ? auction.getBid() : auction.getPrice()),
                                    "currency", auction.getCurrency());
                            clicker.closeInventory();
                        } else {
                            plugin.getMessageManager().send(clicker, "pay-insufficient", "currency", auction.getCurrency());
                        }
                    }
                });
    }

    private com.astra.core.module.auction.AuctionManager manager() {
        return ((AuctionModule) plugin.getModuleManager().get("auction")).getManager();
    }
}

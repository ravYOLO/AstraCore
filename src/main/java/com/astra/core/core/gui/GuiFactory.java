package com.astra.core.core.gui;

import com.astra.core.AstraCorePlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class GuiFactory implements Listener {

    public interface ClickHandler {

        void onClick(Player player, int index, InventoryClickEvent event);
    }

    private static final int CONTENT_SIZE = 45;
    private static final int NAV_SLOT_PREV = 45;
    private static final int NAV_SLOT_INFO = 49;
    private static final int NAV_SLOT_CLOSE = 50;
    private static final int NAV_SLOT_NEXT = 53;

    private final AstraCorePlugin plugin;
    private final Map<UUID, OpenGui> openGuis = new ConcurrentHashMap<UUID, OpenGui>();

    public GuiFactory(AstraCorePlugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void open(Player player, String title, List<ItemStack> items, ClickHandler click) {
        open(player, title, 1, items, click);
    }

    public void open(Player player, String title, int page, List<ItemStack> items, ClickHandler click) {
        int maxPage = Math.max(1, (int) Math.ceil(items.size() / (double) CONTENT_SIZE));
        int safePage = Math.max(1, Math.min(page, maxPage));
        Inventory inv = Bukkit.createInventory(null, 54, ChatColor.translateAlternateColorCodes('&', title));
        int start = (safePage - 1) * CONTENT_SIZE;
        for (int i = 0; i < CONTENT_SIZE && start + i < items.size(); i++) {
            inv.setItem(i, items.get(start + i));
        }
        ItemStack filler = named(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 45; i < 54; i++) {
            inv.setItem(i, filler);
        }
        if (safePage > 1) {
            inv.setItem(NAV_SLOT_PREV, named(Material.ARROW, "&e&lPrevious page"));
        }
        inv.setItem(NAV_SLOT_INFO, named(Material.PAPER, "&fPage &e" + safePage + "&f/&e" + maxPage));
        inv.setItem(NAV_SLOT_CLOSE, named(Material.BARRIER, "&c&lClose"));
        if (safePage < maxPage) {
            inv.setItem(NAV_SLOT_NEXT, named(Material.ARROW, "&e&lNext page"));
        }
        openGuis.put(player.getUniqueId(), new OpenGui(title, safePage, maxPage, items, click));
        player.openInventory(inv);
    }

    private ItemStack named(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.translateAlternateColorCodes('&', name));
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        Player player = (Player) event.getWhoClicked();
        OpenGui gui = openGuis.get(player.getUniqueId());
        if (gui == null || !event.getInventory().equals(player.getOpenInventory().getTopInventory())) {
            return;
        }
        event.setCancelled(true);
        int slot = event.getRawSlot();
        if (slot >= 0 && slot < CONTENT_SIZE) {
            int index = (gui.page - 1) * CONTENT_SIZE + slot;
            if (index < gui.items.size()) {
                gui.click.onClick(player, index, event);
            }
            return;
        }
        if (slot == NAV_SLOT_PREV && gui.page > 1) {
            open(player, gui.title, gui.page - 1, gui.items, gui.click);
        } else if (slot == NAV_SLOT_NEXT && gui.page < gui.maxPage) {
            open(player, gui.title, gui.page + 1, gui.items, gui.click);
        } else if (slot == NAV_SLOT_CLOSE) {
            player.closeInventory();
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        openGuis.remove(event.getPlayer().getUniqueId());
    }

    private static class OpenGui {

        private final String title;
        private final int page;
        private final int maxPage;
        private final List<ItemStack> items;
        private final ClickHandler click;

        private OpenGui(String title, int page, int maxPage, List<ItemStack> items, ClickHandler click) {
            this.title = title;
            this.page = page;
            this.maxPage = maxPage;
            this.items = items;
            this.click = click;
        }
    }
}

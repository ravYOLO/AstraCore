package com.astra.core.module.clans;

import com.astra.core.AstraCorePlugin;
import com.astra.core.module.economy.EconomyService;

import java.util.UUID;

public class EconomyProxy {

    private final AstraCorePlugin plugin;

    public EconomyProxy(AstraCorePlugin plugin) {
        this.plugin = plugin;
    }

    public boolean deposit(UUID uuid, String currency, double amount) {
        return service().deposit(uuid, currency, amount, true);
    }

    public boolean withdraw(UUID uuid, String currency, double amount) {
        return service().withdraw(uuid, currency, amount, true);
    }

    public double getBalance(UUID uuid, String currency) {
        return service().getBalance(uuid, currency);
    }

    public String defaultCurrency() {
        return service().getCurrencies().getDefault().getId();
    }

    public String defaultCurrencyName() {
        return org.bukkit.ChatColor.translateAlternateColorCodes('&', service().getCurrencies().getDefault().getDisplayName());
    }

    public EconomyService service() {
        return ((com.astra.core.module.economy.EconomyModule) plugin.getModuleManager().get("economy")).getService();
    }
}

package com.astra.core.module.economy;

import com.astra.core.core.config.ConfigFile;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public class CurrencyManager {

    private final ConfigFile config;
    private final Map<String, Currency> currencies = new LinkedHashMap<String, Currency>();

    public CurrencyManager(ConfigFile config) {
        this.config = config;
        reload();
    }

    public void reload() {
        currencies.clear();
        ConfigurationSection section = config.getConfig().getConfigurationSection("currencies");
        if (section == null) {
            return;
        }
        for (String id : section.getKeys(false)) {
            Currency currency = loadCurrency(id, section.getConfigurationSection(id));
            if (currency != null) {
                currencies.put(id, currency);
            }
        }
    }

    private Currency loadCurrency(String id, ConfigurationSection section) {
        if (section == null) {
            return null;
        }
        String displayName = section.getString("display-name", id);
        String symbol = section.getString("symbol", "");
        double defaultBalance = section.getDouble("default-balance", 0.0);
        String permission = section.getString("permission", "none");
        boolean isDefault = section.getBoolean("default", false);
        return new Currency(id, displayName, symbol, defaultBalance, permission, isDefault);
    }

    public Currency getCurrency(String id) {
        return currencies.get(id);
    }

    public Set<String> getIds() {
        return currencies.keySet();
    }

    public Collection<Currency> getAll() {
        return currencies.values();
    }

    public Currency getDefault() {
        for (Currency currency : currencies.values()) {
            if (currency.isDefault()) {
                return currency;
            }
        }
        if (currencies.isEmpty()) {
            return null;
        }
        return currencies.values().iterator().next();
    }

    public boolean exists(String id) {
        return currencies.containsKey(id);
    }
}

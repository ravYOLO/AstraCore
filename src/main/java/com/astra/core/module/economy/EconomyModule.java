package com.astra.core.module.economy;

import com.astra.core.AstraCorePlugin;
import com.astra.core.core.module.CoreModule;

public class EconomyModule extends CoreModule {

    private CurrencyManager currencyManager;
    private EconomyService service;

    public EconomyModule(AstraCorePlugin plugin) {
        super(plugin, "economy", "Economy");
        plugin.getSchemaMigrator().register("economy",
                "CREATE TABLE IF NOT EXISTS balances(player_uuid TEXT, currency TEXT, balance DOUBLE, PRIMARY KEY(player_uuid, currency))",
                "CREATE TABLE IF NOT EXISTS transactions(id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT, type TEXT, currency TEXT, amount DOUBLE, time BIGINT, module TEXT)",
                "CREATE INDEX IF NOT EXISTS idx_transactions_uuid ON transactions(uuid, id DESC)");
    }

    @Override
    public void onEnable() {
        plugin.getConfigManager().register("economy", "economy.yml");
        currencyManager = new CurrencyManager(plugin.getConfigManager().get("economy"));
        service = new EconomyService(getPlugin(), currencyManager, getPlugin().getDatabase(), getPlugin().getEventBus(),
                getPlugin().getCacheManager().create("economy-balances"));
        getPlugin().getCommand("balance").setExecutor(new com.astra.core.module.economy.command.BalanceCommand(getPlugin()));
        getPlugin().getCommand("bal").setExecutor(new com.astra.core.module.economy.command.BalanceCommand(getPlugin()));
        getPlugin().getCommand("pay").setExecutor(new com.astra.core.module.economy.command.PayCommand(getPlugin()));
        getPlugin().getCommand("baltop").setExecutor(new com.astra.core.module.economy.command.BaltopCommand(getPlugin()));
        getPlugin().getCommand("eco").setExecutor(new com.astra.core.module.economy.command.EcoCommand(getPlugin()));
    }

    @Override
    public void onDisable() {
        service.saveAll();
    }

    @Override
    public void onReload() {
        plugin.getConfigManager().get("economy").reload();
        currencyManager.reload();
    }

    public EconomyService getService() {
        return service;
    }
}

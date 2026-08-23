package com.astra.core;

import com.astra.core.command.AstraCommand;
import com.astra.core.core.cache.CacheManager;
import com.astra.core.core.config.ConfigManager;
import com.astra.core.core.db.Database;
import com.astra.core.core.db.SchemaMigrator;
import com.astra.core.core.event.EventBus;
import com.astra.core.core.gui.GuiFactory;
import com.astra.core.core.module.ModuleManager;
import com.astra.core.core.msg.MessageManager;
import org.bukkit.plugin.java.JavaPlugin;

public class AstraCorePlugin extends JavaPlugin {

    private static AstraCorePlugin instance;

    private ConfigManager configManager;
    private Database database;
    private SchemaMigrator schemaMigrator;
    private ModuleManager moduleManager;
    private CacheManager cacheManager;
    private MessageManager messageManager;
    private GuiFactory guiFactory;
    private EventBus eventBus;

    public static AstraCorePlugin getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        configManager = new ConfigManager(this);
        configManager.register("core", "config.yml");
        org.bukkit.configuration.ConfigurationSection dbConfig = getConfig().getConfigurationSection("database");
        database = new Database(this, dbConfig == null ? getConfig() : dbConfig);
        schemaMigrator = new SchemaMigrator(this, database);
        moduleManager = new ModuleManager(this);
        cacheManager = new CacheManager();
        eventBus = new EventBus(this);
        guiFactory = new GuiFactory(this);
        messageManager = new MessageManager(this, getConfig().getString("locale", "ru"));
        moduleManager.register(new com.astra.core.module.economy.EconomyModule(this));
        moduleManager.register(new com.astra.core.module.clans.ClansModule(this));
        moduleManager.register(new com.astra.core.module.claims.ClaimsModule(this));
        moduleManager.register(new com.astra.core.module.quests.QuestsModule(this));
        moduleManager.register(new com.astra.core.module.jobs.JobsModule(this));
        moduleManager.register(new com.astra.core.module.auction.AuctionModule(this));
        moduleManager.register(new com.astra.core.module.audit.AuditModule(this));
        schemaMigrator.run();
        moduleManager.enableAll();
        getCommand("astra").setExecutor(new AstraCommand(this));
        getLogger().info("AstraCore v" + getDescription().getVersion() + " enabled");
    }

    @Override
    public void onDisable() {
        moduleManager.disableAll();
        cacheManager.clearAll();
        database.shutdown();
        instance = null;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public Database getDatabase() {
        return database;
    }

    public SchemaMigrator getSchemaMigrator() {
        return schemaMigrator;
    }

    public ModuleManager getModuleManager() {
        return moduleManager;
    }

    public CacheManager getCacheManager() {
        return cacheManager;
    }

    public MessageManager getMessageManager() {
        return messageManager;
    }

    public GuiFactory getGuiFactory() {
        return guiFactory;
    }

    public EventBus getEventBus() {
        return eventBus;
    }
}

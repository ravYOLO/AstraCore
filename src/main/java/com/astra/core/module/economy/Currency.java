package com.astra.core.module.economy;

public final class Currency {

    private final String id;
    private final String displayName;
    private final String symbol;
    private final double defaultBalance;
    private final String permission;
    private final boolean isDefault;

    public Currency(String id, String displayName, String symbol, double defaultBalance, String permission, boolean isDefault) {
        this.id = id;
        this.displayName = displayName;
        this.symbol = symbol;
        this.defaultBalance = defaultBalance;
        this.permission = permission;
        this.isDefault = isDefault;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getSymbol() {
        return symbol;
    }

    public double getDefaultBalance() {
        return defaultBalance;
    }

    public String getPermission() {
        return permission;
    }

    public boolean isDefault() {
        return isDefault;
    }
}

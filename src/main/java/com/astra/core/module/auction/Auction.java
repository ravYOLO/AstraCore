package com.astra.core.module.auction;

import org.bukkit.inventory.ItemStack;

public final class Auction {

    private final int id;
    private final java.util.UUID sellerUuid;
    private final String itemBlob;
    private final String currency;
    private final double price;
    private java.util.UUID bidderUuid;
    private double bid;
    private final long expiresAt;

    public Auction(int id, java.util.UUID sellerUuid, String itemBlob, String currency, double price, java.util.UUID bidderUuid, double bid, long expiresAt) {
        this.id = id;
        this.sellerUuid = sellerUuid;
        this.itemBlob = itemBlob;
        this.currency = currency;
        this.price = price;
        this.bidderUuid = bidderUuid;
        this.bid = bid;
        this.expiresAt = expiresAt;
    }

    public int getId() {
        return id;
    }

    public java.util.UUID getSellerUuid() {
        return sellerUuid;
    }

    public String getItemBlob() {
        return itemBlob;
    }

    public ItemStack getItem() {
        org.bukkit.configuration.file.YamlConfiguration yaml = new org.bukkit.configuration.file.YamlConfiguration();
        try {
            yaml.loadFromString(itemBlob);
            return yaml.getItemStack("item");
        } catch (Exception e) {
            return null;
        }
    }

    public String getCurrency() {
        return currency;
    }

    public double getPrice() {
        return price;
    }

    public java.util.UUID getBidderUuid() {
        return bidderUuid;
    }

    public void setBidder(java.util.UUID bidderUuid, double bid) {
        this.bidderUuid = bidderUuid;
        this.bid = bid;
    }

    public double getBid() {
        return bid;
    }

    public long getExpiresAt() {
        return expiresAt;
    }
}

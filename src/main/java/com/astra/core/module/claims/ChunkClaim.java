package com.astra.core.module.claims;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ChunkClaim {

    private final String world;
    private final int chunkX;
    private final int chunkZ;
    private final int clanId;
    private double price;
    private long expiresAt;
    private final Map<String, Boolean> flags = new HashMap<String, Boolean>();
    private final Set<UUID> trusted = ConcurrentHashMap.newKeySet();

    public ChunkClaim(String world, int chunkX, int chunkZ, int clanId, double price, long expiresAt) {
        this.world = world;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.clanId = clanId;
        this.price = price;
        this.expiresAt = expiresAt;
    }

    public String getKey() {
        return world + ";" + chunkX + ";" + chunkZ;
    }

    public String getWorld() {
        return world;
    }

    public int getChunkX() {
        return chunkX;
    }

    public int getChunkZ() {
        return chunkZ;
    }

    public int getClanId() {
        return clanId;
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    public long getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(long expiresAt) {
        this.expiresAt = expiresAt;
    }

    public boolean getFlag(String flag) {
        Boolean value = flags.get(flag);
        return value == null || value;
    }

    public void setFlag(String flag, boolean value) {
        flags.put(flag, value);
    }

    public Map<String, Boolean> getFlags() {
        return flags;
    }

    public void addTrusted(UUID uuid) {
        trusted.add(uuid);
    }

    public void removeTrusted(UUID uuid) {
        trusted.remove(uuid);
    }

    public boolean isTrusted(UUID uuid) {
        return trusted.contains(uuid);
    }

    public Set<UUID> getTrusted() {
        return trusted;
    }

    public String serializeTrusted() {
        StringBuilder sb = new StringBuilder();
        for (UUID uuid : trusted) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(uuid);
        }
        return sb.toString();
    }
}

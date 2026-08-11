package com.astra.core.module.clans;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class Clan {

    public enum Role {
        LEADER, OFFICER, MEMBER
    }

    private final int id;
    private final String name;
    private final String tag;
    private final UUID leaderUuid;
    private double bank;
    private final long createdAt;
    private final Map<UUID, Role> members = new ConcurrentHashMap<UUID, Role>();
    private final Set<Integer> alliances = ConcurrentHashMap.newKeySet();

    public Clan(int id, String name, String tag, UUID leaderUuid, double bank, long createdAt) {
        this.id = id;
        this.name = name;
        this.tag = tag;
        this.leaderUuid = leaderUuid;
        this.bank = bank;
        this.createdAt = createdAt;
        members.put(leaderUuid, Role.LEADER);
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getTag() {
        return tag;
    }

    public UUID getLeaderUuid() {
        return leaderUuid;
    }

    public double getBank() {
        return bank;
    }

    public void setBank(double bank) {
        this.bank = bank;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public Map<UUID, Role> getMembers() {
        return new LinkedHashMap<UUID, Role>(members);
    }

    public Role getRole(UUID uuid) {
        Role role = members.get(uuid);
        return role == null ? Role.MEMBER : role;
    }

    public boolean isMember(UUID uuid) {
        return members.containsKey(uuid);
    }

    public boolean isLeader(UUID uuid) {
        return leaderUuid.equals(uuid);
    }

    public boolean canManage(UUID uuid) {
        Role role = members.get(uuid);
        return role == Role.LEADER || role == Role.OFFICER;
    }

    public void addMember(UUID uuid, Role role) {
        members.put(uuid, role);
    }

    public void removeMember(UUID uuid) {
        members.remove(uuid);
    }

    public int getMemberCount() {
        return members.size();
    }

    public void addAlliance(int clanId) {
        alliances.add(clanId);
    }

    public void removeAlliance(int clanId) {
        alliances.remove(clanId);
    }

    public boolean isAllied(int clanId) {
        return alliances.contains(clanId);
    }

    public Set<Integer> getAlliances() {
        return alliances;
    }
}

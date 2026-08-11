package com.astra.core.module.quests;

import java.util.Map;

public final class Quest {

    public enum Type {
        BREAK, KILL, CRAFT, COLLECT
    }

    private final String id;
    private final String title;
    private final Type type;
    private final String target;
    private final int amount;
    private final Map<String, Double> rewards;
    private final String chain;

    public Quest(String id, String title, Type type, String target, int amount, Map<String, Double> rewards, String chain) {
        this.id = id;
        this.title = title;
        this.type = type;
        this.target = target;
        this.amount = amount;
        this.rewards = rewards;
        this.chain = chain;
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public Type getType() {
        return type;
    }

    public String getTarget() {
        return target;
    }

    public int getAmount() {
        return amount;
    }

    public Map<String, Double> getRewards() {
        return rewards;
    }

    public String getChain() {
        return chain;
    }
}

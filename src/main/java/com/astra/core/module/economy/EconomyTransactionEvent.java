package com.astra.core.module.economy;

import com.astra.core.core.event.AstraEvent;
import org.bukkit.event.HandlerList;

import java.util.UUID;

public class EconomyTransactionEvent extends AstraEvent {

    public enum Type {
        PAY, GIVE, TAKE, SET, RESET, DEPOSIT, WITHDRAW
    }

    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID player;
    private final String currency;
    private final double amount;
    private final Type type;
    private final String cause;

    public EconomyTransactionEvent(UUID player, String currency, double amount, Type type, String cause) {
        this.player = player;
        this.currency = currency;
        this.amount = amount;
        this.type = type;
        this.cause = cause;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public UUID getPlayer() {
        return player;
    }

    public String getCurrency() {
        return currency;
    }

    public double getAmount() {
        return amount;
    }

    public Type getType() {
        return type;
    }

    public String getCause() {
        return cause;
    }
}

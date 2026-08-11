package com.astra.core.module.jobs;

import java.util.LinkedHashSet;
import java.util.Set;

public final class Job {

    private final String id;
    private final String title;
    private final double baseSalary;
    private final double salaryGrowth;
    private final String currency;
    private final double xpPerAction;
    private final Set<String> actions;

    public Job(String id, String title, double baseSalary, double salaryGrowth, String currency, double xpPerAction, Set<String> actions) {
        this.id = id;
        this.title = title;
        this.baseSalary = baseSalary;
        this.salaryGrowth = salaryGrowth;
        this.currency = currency;
        this.xpPerAction = xpPerAction;
        this.actions = actions;
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public double getBaseSalary() {
        return baseSalary;
    }

    public double getSalaryGrowth() {
        return salaryGrowth;
    }

    public String getCurrency() {
        return currency;
    }

    public double getXpPerAction() {
        return xpPerAction;
    }

    public Set<String> getActions() {
        return new LinkedHashSet<String>(actions);
    }

    public double salaryForLevel(int level) {
        return baseSalary * Math.pow(salaryGrowth, level - 1);
    }
}

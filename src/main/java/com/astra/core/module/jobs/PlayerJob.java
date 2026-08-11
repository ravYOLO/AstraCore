package com.astra.core.module.jobs;

public final class PlayerJob {

    private final String jobId;
    private int level;
    private double xp;

    public PlayerJob(String jobId, int level, double xp) {
        this.jobId = jobId;
        this.level = level;
        this.xp = xp;
    }

    public String getJobId() {
        return jobId;
    }

    public int getLevel() {
        return level;
    }

    public void setLevel(int level) {
        this.level = level;
    }

    public double getXp() {
        return xp;
    }

    public void setXp(double xp) {
        this.xp = xp;
    }
}

package com.astra.core.module.quests;

public final class QuestProgress {

    private final String questId;
    private int progress;
    private long completedAt;
    private long resetAt;

    public QuestProgress(String questId, int progress, long completedAt, long resetAt) {
        this.questId = questId;
        this.progress = progress;
        this.completedAt = completedAt;
        this.resetAt = resetAt;
    }

    public String getQuestId() {
        return questId;
    }

    public int getProgress() {
        return progress;
    }

    public void setProgress(int progress) {
        this.progress = progress;
    }

    public long getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(long completedAt) {
        this.completedAt = completedAt;
    }

    public long getResetAt() {
        return resetAt;
    }

    public void setResetAt(long resetAt) {
        this.resetAt = resetAt;
    }
}

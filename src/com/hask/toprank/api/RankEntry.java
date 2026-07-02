package com.hask.toprank.api;

import java.util.UUID;

public class RankEntry {
    private final UUID uuid;
    private final String playerName;
    private final double value;
    private final int rank;

    public RankEntry(UUID uuid, String playerName, double value, int rank) {
        this.uuid = uuid;
        this.playerName = playerName;
        this.value = value;
        this.rank = rank;
    }

    public UUID getUuid() { return uuid; }
    public String getPlayerName() { return playerName; }
    public double getValue() { return value; }
    public int getRank() { return rank; }
    public String getFormattedValue() { return String.format("%,.0f", value); }
}

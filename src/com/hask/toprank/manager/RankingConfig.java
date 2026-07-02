package com.hask.toprank.manager;

import org.bukkit.Location;

public class RankingConfig {
    public String id;
    public String placeholder;
    public int topN;
    public String title;
    public String format;
    public boolean ascending;
    public Location location;
    public String lastKnownPlayer; // cache do último update para evitar re-render desnecessário

    public RankingConfig(String id, String placeholder, int topN, String title, String format, boolean ascending, Location location) {
        this.id = id;
        this.placeholder = placeholder;
        this.topN = topN;
        this.title = title;
        this.format = format;
        this.ascending = ascending;
        this.location = location;
    }
}

package com.hask.toprank;

import com.hask.toprank.api.TopRankAPI;
import com.hask.toprank.cmd.CmdHaskTop;
import com.hask.toprank.listener.PlayerListener;
import com.hask.toprank.manager.OfflineDataCache;
import com.hask.toprank.manager.PodiumManager;
import com.hask.toprank.manager.RankingManager;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public class HaskTopRank extends JavaPlugin {

    private static HaskTopRank instance;
    private RankingManager rankingManager;
    private OfflineDataCache offlineCache;
    private PodiumManager podiumManager;

    @Override
    public void onEnable() {
        instance = this;

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") == null) {
            getLogger().severe("PlaceholderAPI não encontrado! Desativando.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (Bukkit.getPluginManager().getPlugin("HolographicDisplays") == null) {
            getLogger().severe("HolographicDisplays não encontrado! Desativando.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        saveDefaultConfig();
        long expiryDays = getConfig().getLong("offline-data-expiry-days", 30);
        long updateIntervalTicks = getConfig().getLong("update-interval-seconds", 60) * 20L;

        offlineCache = new OfflineDataCache(this, expiryDays);
        rankingManager = new RankingManager(this, offlineCache);
        podiumManager = new PodiumManager(this, rankingManager);

        getServer().getPluginManager().registerEvents(new PlayerListener(rankingManager, offlineCache), this);

        CmdHaskTop cmdHandler = new CmdHaskTop(rankingManager, podiumManager);
        getCommand("htr").setExecutor(cmdHandler);
        getCommand("htr").setTabCompleter(cmdHandler);

        // Task periódica de atualização
        Bukkit.getScheduler().runTaskTimerAsynchronously(this, new Runnable() {
            public void run() {
                for (String id : rankingManager.getRankingIds()) {
                    rankingManager.updateHologram(id);
                }
                // Atualiza pódios na mesma frequência
                Bukkit.getScheduler().runTask(HaskTopRank.this, new Runnable() {
                    public void run() { podiumManager.updateAll(); }
                });
            }
        }, updateIntervalTicks, updateIntervalTicks);

        // Limpeza de cache expirado (uma vez por dia)
        Bukkit.getScheduler().runTaskTimerAsynchronously(this, new Runnable() {
            public void run() { offlineCache.cleanExpired(); }
        }, 20 * 60 * 60 * 24L, 20 * 60 * 60 * 24L);

        getLogger().info("HaskTopRank ativado com " + rankingManager.getRankingIds().size() + " rankings.");
    }

    @Override
    public void onDisable() {
        if (rankingManager != null) rankingManager.deleteAll();
        instance = null;
    }

    public static HaskTopRank get() { return instance; }
    public static TopRankAPI getAPI() { return instance.rankingManager; }
    public RankingManager getRankingManager() { return rankingManager; }
    public PodiumManager getPodiumManager() { return podiumManager; }
}

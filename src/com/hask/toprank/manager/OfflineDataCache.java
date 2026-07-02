package com.hask.toprank.manager;

import com.hask.toprank.api.RankEntry;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class OfflineDataCache {

    private final JavaPlugin plugin;
    private final File dataFolder;
    private final Map<String, Map<UUID, PlayerData>> cache = new ConcurrentHashMap<>();
    private final long expiryMs;

    public OfflineDataCache(JavaPlugin plugin, long expiryDays) {
        this.plugin = plugin;
        this.dataFolder = new File(plugin.getDataFolder(), "playerdata");
        this.expiryMs = expiryDays * 86400L * 1000L;
        if (!dataFolder.exists()) dataFolder.mkdirs();
        loadAll();
    }

    public void update(Player player, String placeholder, double value) {
        Map<UUID, PlayerData> map = cache.get(placeholder);
        if (map == null) {
            map = new ConcurrentHashMap<>();
            cache.put(placeholder, map);
        }
        map.put(player.getUniqueId(), new PlayerData(player.getUniqueId(), player.getName(), value, System.currentTimeMillis()));
        final Map<UUID, PlayerData> finalMap = map;
        final UUID uuid = player.getUniqueId();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, new Runnable() {
            public void run() { save(placeholder, uuid, finalMap.get(uuid)); }
        });
    }

    public List<RankEntry> getTop(String placeholder, int topN, boolean ascending) {
        Map<UUID, PlayerData> map = cache.get(placeholder);
        if (map == null || map.isEmpty()) return new ArrayList<>();

        long cutoff = System.currentTimeMillis() - expiryMs;
        List<PlayerData> valid = new ArrayList<>();
        for (PlayerData d : map.values()) {
            if (d.lastSeen >= cutoff) valid.add(d);
        }

        Collections.sort(valid, new Comparator<PlayerData>() {
            public int compare(PlayerData a, PlayerData b) {
                return ascending ? Double.compare(a.value, b.value) : Double.compare(b.value, a.value);
            }
        });

        List<RankEntry> result = new ArrayList<>();
        for (int i = 0; i < Math.min(valid.size(), topN); i++) {
            PlayerData d = valid.get(i);
            result.add(new RankEntry(d.uuid, d.name, d.value, i + 1));
        }
        return result;
    }

    private void loadAll() {
        File[] files = dataFolder.listFiles(new java.io.FilenameFilter() {
            public boolean accept(File dir, String name) { return name.endsWith(".yml"); }
        });
        if (files == null) return;
        long cutoff = System.currentTimeMillis() - expiryMs;
        for (File file : files) {
            String placeholder = file.getName().replace(".yml", "");
            FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
            Map<UUID, PlayerData> map = new ConcurrentHashMap<>();
            for (String key : cfg.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(key);
                    String name = cfg.getString(key + ".name");
                    double value = cfg.getDouble(key + ".value");
                    long lastSeen = cfg.getLong(key + ".lastSeen");
                    if (lastSeen >= cutoff) map.put(uuid, new PlayerData(uuid, name, value, lastSeen));
                } catch (Exception ignored) {}
            }
            if (!map.isEmpty()) cache.put(placeholder, map);
        }
        plugin.getLogger().info("[HaskTopRank] Cache carregado para " + cache.size() + " placeholders.");
    }

    private void save(String placeholder, UUID uuid, PlayerData data) {
        if (data == null) return;
        File file = new File(dataFolder, placeholder + ".yml");
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        cfg.set(uuid + ".name", data.name);
        cfg.set(uuid + ".value", data.value);
        cfg.set(uuid + ".lastSeen", data.lastSeen);
        try { cfg.save(file); } catch (IOException e) {
            plugin.getLogger().warning("[HaskTopRank] Erro ao salvar cache: " + e.getMessage());
        }
    }

    public void cleanExpired() {
        long cutoff = System.currentTimeMillis() - expiryMs;
        for (Map.Entry<String, Map<UUID, PlayerData>> entry : cache.entrySet()) {
            List<UUID> toRemove = new ArrayList<>();
            for (Map.Entry<UUID, PlayerData> e : entry.getValue().entrySet()) {
                if (e.getValue().lastSeen < cutoff) toRemove.add(e.getKey());
            }
            for (UUID u : toRemove) entry.getValue().remove(u);
        }
    }

    private static class PlayerData {
        final UUID uuid;
        final String name;
        final double value;
        final long lastSeen;
        PlayerData(UUID uuid, String name, double value, long lastSeen) {
            this.uuid = uuid; this.name = name; this.value = value; this.lastSeen = lastSeen;
        }
    }
}

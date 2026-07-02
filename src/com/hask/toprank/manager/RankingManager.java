package com.hask.toprank.manager;

import com.hask.toprank.api.RankEntry;
import com.hask.toprank.api.TopRankAPI;
import me.clip.placeholderapi.PlaceholderAPI;
import me.filoghost.holographicdisplays.api.HolographicDisplaysAPI;
import me.filoghost.holographicdisplays.api.hologram.Hologram;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class RankingManager implements TopRankAPI {

    private final JavaPlugin plugin;
    private final OfflineDataCache cache;
    private final Map<String, RankingConfig> configs = new ConcurrentHashMap<>();
    private final Map<String, Hologram> holograms = new ConcurrentHashMap<>();
    private File hologramsFile;
    private FileConfiguration hologramsCfg;

    public RankingManager(JavaPlugin plugin, OfflineDataCache cache) {
        this.plugin = plugin;
        this.cache = cache;
        this.hologramsFile = new File(plugin.getDataFolder(), "holograms.yml");
        loadFromFile();
    }

    // --- TopRankAPI ---

    public List<RankEntry> getTop(String rankingId, int n) {
        RankingConfig cfg = configs.get(rankingId);
        if (cfg == null) return new ArrayList<>();
        return cache.getTop(cfg.placeholder, n, cfg.ascending);
    }

    public void update(String rankingId) {
        if (configs.containsKey(rankingId)) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, new Runnable() {
                public void run() { updateHologram(rankingId); }
            });
        }
    }

    public void updateAll() {
        for (String id : configs.keySet()) update(id);
    }

    public boolean exists(String rankingId) { return configs.containsKey(rankingId); }

    public Set<String> getRankingIds() { return Collections.unmodifiableSet(configs.keySet()); }

    // --- Gerenciamento de rankings ---

    public boolean create(String id, Location loc, String title) {
        if (configs.containsKey(id)) return false;
        RankingConfig cfg = new RankingConfig(id, "%player_name%", 10, title,
                "&e{rank}. &f{player} &7- &a{value}", false, loc);
        configs.put(id, cfg);
        createHologram(id, cfg);
        saveToFile();
        return true;
    }

    public boolean configure(String id, String placeholder, int topN, String format, boolean ascending) {
        RankingConfig cfg = configs.get(id);
        if (cfg == null) return false;
        cfg.placeholder = placeholder;
        cfg.topN = topN;
        cfg.format = format;
        cfg.ascending = ascending;
        saveToFile();
        update(id);
        return true;
    }

    public boolean setTitle(String id, String title) {
        RankingConfig cfg = configs.get(id);
        if (cfg == null) return false;
        cfg.title = title;
        saveToFile();
        update(id);
        return true;
    }

    public boolean move(String id, Location loc) {
        RankingConfig cfg = configs.get(id);
        if (cfg == null) return false;
        cfg.location = loc;
        Hologram holo = holograms.get(id);
        if (holo != null && !holo.isDeleted()) holo.setPosition(loc);
        saveToFile();
        return true;
    }

    public boolean remove(String id) {
        if (!configs.containsKey(id)) return false;
        configs.remove(id);
        Hologram holo = holograms.remove(id);
        if (holo != null && !holo.isDeleted()) holo.delete();
        saveToFile();
        return true;
    }

    public Map<String, RankingConfig> getAll() { return Collections.unmodifiableMap(configs); }

    // --- Update interno ---

    public void updateHologram(final String id) {
        RankingConfig cfg = configs.get(id);
        if (cfg == null) return;
        Hologram holo = holograms.get(id);
        if (holo == null || holo.isDeleted()) {
            Bukkit.getScheduler().runTask(plugin, new Runnable() {
                public void run() { createHologram(id, configs.get(id)); }
            });
            return;
        }

        // Coleta dados online
        final List<PlayerDataRaw> online = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            String raw = PlaceholderAPI.setPlaceholders(p, cfg.placeholder);
            try {
                // Remove formatação: pontos de milhar, vírgulas, espaços, símbolo $
                String clean = raw.replaceAll("[^0-9.\\-]", "");
                if (clean.isEmpty()) {
                    plugin.getLogger().info("[HaskTopRank] Placeholder retornou valor não numérico para " + p.getName() + ": '" + raw + "'");
                    continue;
                }
                double val = Double.parseDouble(clean);
                online.add(new PlayerDataRaw(p.getUniqueId(), p.getName(), val));
                cache.update(p, cfg.placeholder, val);
            } catch (NumberFormatException e) {
                plugin.getLogger().warning("[HaskTopRank] Falha ao parsear '" + raw + "' para " + p.getName());
            }
        }

        // Merge com cache offline
        List<RankEntry> offlineTop = cache.getTop(cfg.placeholder, cfg.topN, cfg.ascending);
        Set<UUID> onlineUUIDs = new HashSet<>();
        for (PlayerDataRaw r : online) onlineUUIDs.add(r.uuid);

        final List<RankEntry> merged = new ArrayList<>();
        // Adiciona online
        for (PlayerDataRaw r : online) merged.add(new RankEntry(r.uuid, r.name, r.value, 0));
        // Adiciona offline que não estão online
        for (RankEntry e : offlineTop) {
            if (!onlineUUIDs.contains(e.getUuid())) merged.add(e);
        }

        // Ordena
        Collections.sort(merged, new Comparator<RankEntry>() {
            public int compare(RankEntry a, RankEntry b) {
                return cfg.ascending ? Double.compare(a.getValue(), b.getValue()) : Double.compare(b.getValue(), a.getValue());
            }
        });

        // Limita
        final List<RankEntry> top = merged.size() > cfg.topN ? merged.subList(0, cfg.topN) : merged;
        final String title = color(cfg.title);
        final String format = cfg.format;

        Bukkit.getScheduler().runTask(plugin, new Runnable() {
            public void run() {
                Hologram h = holograms.get(id);
                if (h == null || h.isDeleted()) return;
                h.getLines().clear();
                h.getLines().appendText(title);
                if (top.isEmpty()) {
                    h.getLines().appendText(color("&7Ninguém no ranking ainda."));
                } else {
                    for (int i = 0; i < top.size(); i++) {
                        RankEntry e = top.get(i);
                        String line = format
                                .replace("{rank}", String.valueOf(i + 1))
                                .replace("{player}", e.getPlayerName())
                                .replace("{value}", e.getFormattedValue());
                        h.getLines().appendText(color(line));
                    }
                }
            }
        });
    }

    private void createHologram(String id, RankingConfig cfg) {
        Hologram old = holograms.remove(id);
        if (old != null && !old.isDeleted()) old.delete();
        Hologram holo = HolographicDisplaysAPI.get(plugin).createHologram(
                me.filoghost.holographicdisplays.api.Position.of(cfg.location));
        holo.getLines().appendText(color(cfg.title));
        holo.getLines().appendText(color("&7Carregando..."));
        holograms.put(id, holo);
    }

    // --- Persistência ---

    private void loadFromFile() {
        if (!hologramsFile.exists()) return;
        hologramsCfg = YamlConfiguration.loadConfiguration(hologramsFile);
        ConfigurationSection sec = hologramsCfg.getConfigurationSection("holograms");
        if (sec == null) return;
        for (String id : sec.getKeys(false)) {
            String base = "holograms." + id;
            String ph = hologramsCfg.getString(base + ".placeholder", "%player_name%");
            int topN = hologramsCfg.getInt(base + ".topN", 10);
            String title = hologramsCfg.getString(base + ".title", "&6Top");
            String format = hologramsCfg.getString(base + ".format", "&e{rank}. &f{player} &7- &a{value}");
            boolean asc = hologramsCfg.getBoolean(base + ".ascending", false);
            String world = hologramsCfg.getString(base + ".location.world");
            double x = hologramsCfg.getDouble(base + ".location.x");
            double y = hologramsCfg.getDouble(base + ".location.y");
            double z = hologramsCfg.getDouble(base + ".location.z");
            if (world == null || Bukkit.getWorld(world) == null) {
                plugin.getLogger().warning("[HaskTopRank] Mundo '" + world + "' não encontrado para ranking " + id);
                continue;
            }
            Location loc = new Location(Bukkit.getWorld(world), x, y, z);
            RankingConfig cfg = new RankingConfig(id, ph, topN, title, format, asc, loc);
            configs.put(id, cfg);
            createHologram(id, cfg);
            plugin.getLogger().info("[HaskTopRank] Ranking carregado: " + id);
        }
    }

    private void saveToFile() {
        hologramsCfg = new YamlConfiguration();
        for (RankingConfig cfg : configs.values()) {
            String base = "holograms." + cfg.id;
            hologramsCfg.set(base + ".placeholder", cfg.placeholder);
            hologramsCfg.set(base + ".topN", cfg.topN);
            hologramsCfg.set(base + ".title", cfg.title);
            hologramsCfg.set(base + ".format", cfg.format);
            hologramsCfg.set(base + ".ascending", cfg.ascending);
            hologramsCfg.set(base + ".location.world", cfg.location.getWorld().getName());
            hologramsCfg.set(base + ".location.x", cfg.location.getX());
            hologramsCfg.set(base + ".location.y", cfg.location.getY());
            hologramsCfg.set(base + ".location.z", cfg.location.getZ());
        }
        try { hologramsCfg.save(hologramsFile); } catch (IOException e) {
            plugin.getLogger().warning("[HaskTopRank] Erro ao salvar holograms.yml: " + e.getMessage());
        }
    }

    public void deleteAll() {
        for (Hologram h : holograms.values()) if (!h.isDeleted()) h.delete();
        holograms.clear();
    }

    private String color(String s) { return ChatColor.translateAlternateColorCodes('&', s); }

    private static class PlayerDataRaw {
        final UUID uuid; final String name; final double value;
        PlayerDataRaw(UUID uuid, String name, double value) { this.uuid = uuid; this.name = name; this.value = value; }
    }
}

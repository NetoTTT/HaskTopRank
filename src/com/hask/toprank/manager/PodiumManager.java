package com.hask.toprank.manager;

import com.hask.toprank.api.RankEntry;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import net.citizensnpcs.api.CitizensAPI;
import net.citizensnpcs.api.event.NPCSpawnEvent;
import net.citizensnpcs.api.npc.NPC;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

public class PodiumManager implements Listener {

    private final JavaPlugin plugin;
    private final RankingManager rankingManager;
    private final File podiumsFile;
    private FileConfiguration podiumsCfg;

    // npcId → PodiumBinding
    private final Map<Integer, PodiumBinding> bindings = new HashMap<>();

    private static final String MIF_CLASS = "com.mist.imperial.npc.NpcSkinListener";

    public PodiumManager(JavaPlugin plugin, RankingManager rankingManager) {
        this.plugin = plugin;
        this.rankingManager = rankingManager;
        this.podiumsFile = new File(plugin.getDataFolder(), "podiums.yml");
        load();
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler
    public void onNPCSpawn(NPCSpawnEvent e) {
        final int npcId = e.getNPC().getId();
        if (!bindings.containsKey(npcId)) return;
        // Aguarda o NPC estar completamente spawned antes de atualizar
        Bukkit.getScheduler().runTaskLater(plugin, new Runnable() {
            public void run() { updateNpc(npcId); }
        }, 40L);
    }

    // ─── Criação ─────────────────────────────────────────────────────────────

    public boolean create(Location loc, String rankingId, int position, String subLine) {
        if (!rankingManager.exists(rankingId)) return false;

        NPC npc = CitizensAPI.getNPCRegistry().createNPC(EntityType.PLAYER, "§r");
        npc.spawn(loc);
        npc.data().setPersistent("htr-podium", true);
        npc.data().setPersistent("htr-ranking-id", rankingId);
        npc.data().setPersistent("htr-position", position);
        npc.data().setPersistent("htr-sub-line", subLine != null ? subLine : "");

        PodiumBinding binding = new PodiumBinding(npc.getId(), rankingId, position, subLine != null ? subLine : "");
        bindings.put(npc.getId(), binding);
        save();

        // Atualiza imediatamente
        Bukkit.getScheduler().runTaskAsynchronously(plugin, new Runnable() {
            public void run() { updateNpc(npc.getId()); }
        });

        return true;
    }

    public boolean remove(int npcId) {
        PodiumBinding b = bindings.remove(npcId);
        if (b == null) return false;
        NPC npc = CitizensAPI.getNPCRegistry().getById(npcId);
        if (npc != null) npc.destroy();
        save();
        return true;
    }

    // ─── Update ──────────────────────────────────────────────────────────────

    public void updateAll() {
        for (int npcId : bindings.keySet()) updateNpc(npcId);
    }

    public void updateByRanking(String rankingId) {
        for (Map.Entry<Integer, PodiumBinding> e : bindings.entrySet()) {
            if (e.getValue().rankingId.equals(rankingId)) updateNpc(e.getKey());
        }
    }

    private void updateNpc(final int npcId) {
        PodiumBinding binding = bindings.get(npcId);
        if (binding == null) return;

        java.util.List<RankEntry> top = rankingManager.getTop(binding.rankingId, binding.position);
        if (top.size() < binding.position) return;

        final RankEntry entry = top.get(binding.position - 1);
        final String resolvedSubLine = binding.subLine
                .replace("{rank}", String.valueOf(binding.position))
                .replace("{player}", entry.getPlayerName())
                .replace("{value}", entry.getFormattedValue());

        // Skin lookup e NMS devem rodar na thread principal
        Bukkit.getScheduler().runTask(plugin, new Runnable() {
            public void run() {
                NPC npc = CitizensAPI.getNPCRegistry().getById(npcId);
                if (npc == null) return;
                String[] skin = lookupSkin(entry.getPlayerName());
                // Sempre atualiza nome/hologram; skin pode ser null (fica Alex sem skin)
                String skinValue = skin != null ? skin[0] : null;
                String skinSig   = skin != null ? skin[1] : null;
                callMifUpdate(npc, entry.getPlayerName(), skinValue, skinSig, resolvedSubLine);
            }
        });
    }

    // ─── Reflexão para chamar MistImperialFactions ────────────────────────────

    private void callMifUpdate(NPC npc, String playerName, String skinValue, String skinSig, String subLine) {
        try {
            Class<?> cls = Class.forName(MIF_CLASS);
            Method m = cls.getMethod("updatePodiumNpc", NPC.class, String.class, String.class, String.class, String.class);
            m.invoke(null, npc, playerName, skinValue, skinSig, subLine);
        } catch (Exception ex) {
            plugin.getLogger().warning("[HTR Podium] Falha ao chamar MIF updatePodiumNpc: " + ex.getMessage());
        }
    }

    // ─── Skin lookup ─────────────────────────────────────────────────────────

    private String[] lookupSkin(String playerName) {
        // 1. Tenta HaskSkin primeiro
        String[] haskSkin = lookupHaskSkin(playerName);
        if (haskSkin != null) return haskSkin;

        // 2. Fallback: player online → lê GameProfile atual
        Player online = Bukkit.getPlayerExact(playerName);
        if (online != null) return readGameProfileSkin(online);

        return null;
    }

    private String[] lookupHaskSkin(String playerName) {
        try {
            File file = new File(plugin.getDataFolder().getParentFile(), "HaskSkin/skins.yml");
            if (!file.exists()) return null;
            // Tenta UUID do player online primeiro, depois offline
            java.util.UUID uuid;
            Player online = Bukkit.getPlayerExact(playerName);
            uuid = online != null ? online.getUniqueId() : Bukkit.getOfflinePlayer(playerName).getUniqueId();
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
            String key = uuid.toString();
            if (!cfg.contains(key)) return null;
            String value = cfg.getString(key + ".value");
            String signature = cfg.getString(key + ".signature");
            if (value == null || signature == null) return null;
            return new String[]{value, signature};
        } catch (Exception e) {
            return null;
        }
    }

    private String[] readGameProfileSkin(Player player) {
        try {
            GameProfile profile = ((CraftPlayer) player).getProfile();
            java.util.Collection<Property> textures = profile.getProperties().get("textures");
            if (textures == null || textures.isEmpty()) return null;
            Property prop = textures.iterator().next();
            String value = prop.getValue();
            if (value == null || value.isEmpty()) return null;
            return new String[]{value, prop.getSignature() != null ? prop.getSignature() : ""};
        } catch (Exception e) {
            plugin.getLogger().warning("[HTR Podium] readGameProfileSkin erro: " + e.getMessage());
            return null;
        }
    }

    // ─── Persistência ────────────────────────────────────────────────────────

    private void load() {
        if (!podiumsFile.exists()) return;
        podiumsCfg = YamlConfiguration.loadConfiguration(podiumsFile);
        if (!podiumsCfg.contains("podiums")) return;
        for (String key : podiumsCfg.getConfigurationSection("podiums").getKeys(false)) {
            try {
                int npcId = Integer.parseInt(key);
                String rankingId = podiumsCfg.getString("podiums." + key + ".rankingId");
                int position = podiumsCfg.getInt("podiums." + key + ".position");
                String subLine = podiumsCfg.getString("podiums." + key + ".subLine", "");
                bindings.put(npcId, new PodiumBinding(npcId, rankingId, position, subLine));
            } catch (Exception ignored) {}
        }
        plugin.getLogger().info("[HTR Podium] " + bindings.size() + " pódios carregados.");
    }

    private void save() {
        podiumsCfg = new YamlConfiguration();
        for (PodiumBinding b : bindings.values()) {
            String base = "podiums." + b.npcId;
            podiumsCfg.set(base + ".rankingId", b.rankingId);
            podiumsCfg.set(base + ".position", b.position);
            podiumsCfg.set(base + ".subLine", b.subLine);
        }
        try { podiumsCfg.save(podiumsFile); } catch (IOException e) {
            plugin.getLogger().warning("[HTR Podium] Erro ao salvar podiums.yml: " + e.getMessage());
        }
    }

    public Map<Integer, PodiumBinding> getBindings() { return bindings; }

    public static class PodiumBinding {
        public final int npcId;
        public final String rankingId;
        public final int position;
        public final String subLine;
        PodiumBinding(int npcId, String rankingId, int position, String subLine) {
            this.npcId = npcId; this.rankingId = rankingId;
            this.position = position; this.subLine = subLine;
        }
    }
}

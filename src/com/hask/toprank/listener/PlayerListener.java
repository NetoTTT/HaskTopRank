package com.hask.toprank.listener;

import com.hask.toprank.manager.OfflineDataCache;
import com.hask.toprank.manager.RankingConfig;
import com.hask.toprank.manager.RankingManager;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public class PlayerListener implements Listener {

    private final RankingManager manager;
    private final OfflineDataCache cache;

    public PlayerListener(RankingManager manager, OfflineDataCache cache) {
        this.manager = manager;
        this.cache = cache;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        // Salva o valor de cada placeholder no cache antes do jogador sair
        for (RankingConfig cfg : manager.getAll().values()) {
            String raw = PlaceholderAPI.setPlaceholders(p, cfg.placeholder);
            try {
                String clean = raw.replaceAll("[^0-9.\\-]", "");
                if (clean.isEmpty()) continue;
                cache.update(p, cfg.placeholder, Double.parseDouble(clean));
            } catch (NumberFormatException ignored) {}
        }
    }
}

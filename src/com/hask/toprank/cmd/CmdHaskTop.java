package com.hask.toprank.cmd;

import com.hask.toprank.manager.PodiumManager;
import com.hask.toprank.manager.RankingConfig;
import com.hask.toprank.manager.RankingManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.*;

public class CmdHaskTop implements CommandExecutor, TabCompleter {

    private final RankingManager manager;
    private final PodiumManager podiumManager;

    public CmdHaskTop(RankingManager manager, PodiumManager podiumManager) {
        this.manager = manager;
        this.podiumManager = podiumManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("hasktop.admin")) {
            sender.sendMessage("§cSem permissão.");
            return true;
        }
        if (args.length == 0) { sendHelp(sender); return true; }

        switch (args[0].toLowerCase()) {
            case "create":   return handleCreate(sender, args);
            case "set":      return handleSet(sender, args);
            case "title":    return handleTitle(sender, args);
            case "order":    return handleOrder(sender, args);
            case "remove":   return handleRemove(sender, args);
            case "list":     return handleList(sender);
            case "movehere": return handleMoveHere(sender, args);
            case "refresh":  return handleRefresh(sender, args);
            case "reload":   return handleReload(sender);
            case "npc":      return handleNpc(sender, args);
            default:         sendHelp(sender); return true;
        }
    }

    // /htr create <id> <titulo>
    private boolean handleCreate(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) { sender.sendMessage("§cApenas jogadores."); return true; }
        if (args.length < 3) { sender.sendMessage("§cUso: /htr create <id> <título>"); return true; }
        String id = args[1];
        String title = join(args, 2);
        Location loc = ((Player) sender).getLocation();
        if (manager.create(id, loc, title)) {
            sender.sendMessage("§aRanking §6'" + id + "' §acriado! Use §e/htr set " + id + " <placeholder> <topN>§a para configurar.");
        } else {
            sender.sendMessage("§cJá existe um ranking com o ID §6'" + id + "'.");
        }
        return true;
    }

    // /htr set <id> <placeholder> <topN> [formato]
    private boolean handleSet(CommandSender sender, String[] args) {
        if (args.length < 4) { sender.sendMessage("§cUso: /htr set <id> <placeholder> <topN> [formato]"); return true; }
        String id = args[1];
        String placeholder = args[2];
        int topN;
        try { topN = Integer.parseInt(args[3]); } catch (NumberFormatException e) {
            sender.sendMessage("§ctopN deve ser um número."); return true;
        }
        String format = args.length >= 5 ? join(args, 4) : "&e{rank}. &f{player} &7- &a{value}";
        if (manager.configure(id, placeholder, topN, format, false)) {
            sender.sendMessage("§aRanking §6'" + id + "' §aconfigurado! Placeholder: §e" + placeholder + " §aTop: §e" + topN);
        } else {
            sender.sendMessage("§cRanking §6'" + id + "' §cnão encontrado.");
        }
        return true;
    }

    // /htr title <id> <titulo>
    private boolean handleTitle(CommandSender sender, String[] args) {
        if (args.length < 3) { sender.sendMessage("§cUso: /htr title <id> <título>"); return true; }
        String id = args[1];
        String title = join(args, 2);
        if (manager.setTitle(id, title)) {
            sender.sendMessage("§aTítulo do ranking §6'" + id + "' §aalterado.");
        } else {
            sender.sendMessage("§cRanking §6'" + id + "' §cnão encontrado.");
        }
        return true;
    }

    // /htr order <id> <asc|desc>
    private boolean handleOrder(CommandSender sender, String[] args) {
        if (args.length < 3) { sender.sendMessage("§cUso: /htr order <id> <asc|desc>"); return true; }
        String id = args[1];
        boolean asc = args[2].equalsIgnoreCase("asc");
        RankingConfig cfg = manager.getAll().get(id);
        if (cfg == null) { sender.sendMessage("§cRanking §6'" + id + "' §cnão encontrado."); return true; }
        manager.configure(id, cfg.placeholder, cfg.topN, cfg.format, asc);
        sender.sendMessage("§aOrdem do ranking §6'" + id + "' §aalterada para §e" + (asc ? "crescente" : "decrescente") + "§a.");
        return true;
    }

    // /htr remove <id>
    private boolean handleRemove(CommandSender sender, String[] args) {
        if (args.length < 2) { sender.sendMessage("§cUso: /htr remove <id>"); return true; }
        String id = args[1];
        if (manager.remove(id)) {
            sender.sendMessage("§aRanking §6'" + id + "' §aremovido.");
        } else {
            sender.sendMessage("§cRanking §6'" + id + "' §cnão encontrado.");
        }
        return true;
    }

    // /htr list
    private boolean handleList(CommandSender sender) {
        Map<String, RankingConfig> all = manager.getAll();
        if (all.isEmpty()) { sender.sendMessage("§7Nenhum ranking configurado."); return true; }
        sender.sendMessage("§b=== Rankings configurados ===");
        for (RankingConfig cfg : all.values()) {
            sender.sendMessage("§e- " + cfg.id + " §7(" + cfg.placeholder + ", Top " + cfg.topN + ")");
        }
        return true;
    }

    // /htr movehere <id>
    private boolean handleMoveHere(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) { sender.sendMessage("§cApenas jogadores."); return true; }
        if (args.length < 2) { sender.sendMessage("§cUso: /htr movehere <id>"); return true; }
        String id = args[1];
        if (manager.move(id, ((Player) sender).getLocation())) {
            sender.sendMessage("§aRanking §6'" + id + "' §amovido para sua posição.");
        } else {
            sender.sendMessage("§cRanking §6'" + id + "' §cnão encontrado.");
        }
        return true;
    }

    // /htr refresh [id]
    private boolean handleRefresh(CommandSender sender, String[] args) {
        if (args.length >= 2) {
            String id = args[1];
            manager.update(id);
            podiumManager.updateByRanking(id);
            sender.sendMessage("§aAtualizando ranking §6'" + id + "'§a...");
        } else {
            manager.updateAll();
            podiumManager.updateAll();
            sender.sendMessage("§aAtualizando todos os rankings...");
        }
        return true;
    }

    // /htr reload
    private boolean handleReload(CommandSender sender) {
        sender.sendMessage("§eUse §c/htr reload §eé necessário reiniciar o servidor para recarregar os holograms.");
        return true;
    }

    // /htr npc <rankId> <posição> [subline]
    // /htr npc remove <npcId>
    private boolean handleNpc(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) { sender.sendMessage("§cApenas jogadores."); return true; }
        Player p = (Player) sender;

        if (args.length >= 2 && args[1].equalsIgnoreCase("remove")) {
            if (args.length < 3) { p.sendMessage("§cUso: /htr npc remove <npcId>"); return true; }
            try {
                int npcId = Integer.parseInt(args[2]);
                if (podiumManager.remove(npcId)) {
                    p.sendMessage("§aPódio NPC §7(id: " + npcId + ")§a removido.");
                } else {
                    p.sendMessage("§cNenhum pódio com NPC id §7" + npcId + "§c encontrado.");
                }
            } catch (NumberFormatException e) {
                p.sendMessage("§cID deve ser um número.");
            }
            return true;
        }

        if (args.length < 3) {
            p.sendMessage("§cUso: /htr npc <rankId> <posição> [subline]");
            p.sendMessage("§7Ex: /htr npc ftop 1 &6TOP &a#{rank}");
            p.sendMessage("§7Para remover: /htr npc remove <npcId>");
            return true;
        }

        String rankId = args[1];
        int position;
        try { position = Integer.parseInt(args[2]); } catch (NumberFormatException e) {
            p.sendMessage("§cPosição deve ser um número."); return true;
        }
        String subLine = args.length >= 4 ? join(args, 3) : "&7#{rank} no ranking";

        if (!manager.exists(rankId)) {
            p.sendMessage("§cRanking §6'" + rankId + "' §cnão encontrado. Crie com /htr create.");
            return true;
        }

        if (podiumManager.create(p.getLocation(), rankId, position, subLine)) {
            p.sendMessage("§aPódio criado! NPC na sua posição vinculado ao §6" + rankId + " §aposição §e#" + position + "§a.");
            p.sendMessage("§7Atualizará automaticamente a cada ciclo do ranking.");
        } else {
            p.sendMessage("§cErro ao criar pódio.");
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage("§b=== HaskTopRank ===");
        sender.sendMessage("§e/htr create <id> <título> §7- Cria ranking na sua posição");
        sender.sendMessage("§e/htr set <id> <placeholder> <topN> [formato] §7- Configura");
        sender.sendMessage("§e/htr title <id> <título> §7- Altera título");
        sender.sendMessage("§e/htr order <id> <asc|desc> §7- Ordem do ranking");
        sender.sendMessage("§e/htr movehere <id> §7- Move para sua posição");
        sender.sendMessage("§e/htr remove <id> §7- Remove ranking");
        sender.sendMessage("§e/htr refresh [id] §7- Força atualização");
        sender.sendMessage("§e/htr list §7- Lista todos");
        sender.sendMessage("§e/htr npc <rankId> <pos> [subline] §7- Cria NPC pódio");
        sender.sendMessage("§e/htr npc remove <npcId> §7- Remove NPC pódio");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (args.length == 1) {
            return filter(Arrays.asList("create", "set", "title", "order", "remove", "list", "movehere", "refresh"), args[0]);
        }
        if (args.length == 2 && !args[0].equalsIgnoreCase("create")) {
            return filter(new ArrayList<>(manager.getRankingIds()), args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("order")) {
            return filter(Arrays.asList("asc", "desc"), args[2]);
        }
        return new ArrayList<>();
    }

    private List<String> filter(List<String> options, String prefix) {
        List<String> result = new ArrayList<>();
        for (String o : options) if (o.toLowerCase().startsWith(prefix.toLowerCase())) result.add(o);
        return result;
    }

    private String join(String[] args, int from) {
        StringBuilder sb = new StringBuilder();
        for (int i = from; i < args.length; i++) { if (i > from) sb.append(' '); sb.append(args[i]); }
        return sb.toString();
    }
}

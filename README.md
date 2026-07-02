# HaskTopRank

A Minecraft 1.8.8 plugin for creating configurable top rankings with hologram displays and podium NPCs.

## Features

- Rankings powered by [PlaceholderAPI](https://www.spigotmc.org/resources/placeholderapi.6245/) — supports any placeholder as a data source
- Hologram leaderboards via [HolographicDisplays](https://dev.bukkit.org/projects/holographic-displays)
- Podium NPCs with automatic skin and name update (requires [Citizens](https://www.spigotmc.org/resources/citizens.13811/) and [MistImperialFactions](https://github.com/NetoTTT/MistImperialFactions))
- Configurable display format, sort order (asc/desc), and top-N size
- `/htr refresh` to force-update rankings and podium NPCs at any time

## Requirements

| Dependency | Type |
|---|---|
| PlaceholderAPI | Required |
| HolographicDisplays | Required |
| Citizens | Optional (podium NPCs) |
| MistImperialFactions | Optional (podium NPC skins) |

## Commands

All commands require the `hasktop.admin` permission (default: op).

| Command | Description |
|---|---|
| `/htr create <id> <title>` | Create a ranking at your position |
| `/htr set <id> <placeholder> <topN> [format]` | Configure the ranking source |
| `/htr title <id> <title>` | Change the ranking title |
| `/htr order <id> <asc\|desc>` | Set sort order |
| `/htr movehere <id>` | Move ranking hologram to your position |
| `/htr remove <id>` | Delete a ranking |
| `/htr list` | List all rankings |
| `/htr refresh [id]` | Force update rankings and podium NPCs |
| `/htr npc <rankId> <position> [subline]` | Bind a Citizens NPC to a ranking position |
| `/htr npc remove <npcId>` | Remove a podium NPC binding |

## Setup

1. Drop the jar into your `plugins/` folder
2. Make sure PlaceholderAPI and HolographicDisplays are installed
3. Start the server
4. Stand where you want the hologram and run `/htr create coins Top Coins`
5. Configure the data source: `/htr set coins %vault_eco_balance% 10`
6. Done — the hologram updates automatically

### Podium NPCs

Requires Citizens and MistImperialFactions.

1. Create a Citizens NPC and stand next to it
2. Run `/htr npc coins 1 &6#1 on the server`
3. The NPC will automatically receive the skin and name of the #1 player on each update

### Format placeholders

The `[format]` argument in `/htr set` supports:

| Token | Value |
|---|---|
| `{rank}` | Position number |
| `{player}` | Player name |
| `{value}` | Placeholder value |

Default: `&e{rank}. &f{player} &7- &a{value}`

## License

MIT — see [LICENSE](LICENSE)

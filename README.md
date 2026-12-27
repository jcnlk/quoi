# quoi!

[![discord badge](https://img.shields.io/discord/1371490329508839455?label=discord&color=9089DA&logo=discord&style=for-the-badge)](https://discord.gg/QCWgrQ57pN)
![minecraft-version](https://img.shields.io/badge/Minecraft-26.2%20%7C%2026.3%20%7C%2026.4.x-6BAA57?style=for-the-badge&logoColor=white)
[![GitHub downloads](https://img.shields.io/github/downloads/jcnlk/quoi/total?label=downloads&color=6BAA57&logo=github&logoColor=white&style=for-the-badge)](https://github.com/jcnlk/quoi/releases)

Download the JAR for your Minecraft version from [Releases](https://github.com/jcnlk/quoi/releases/latest).

[Development builds from multiversion](https://github.com/jcnlk/quoi/actions/workflows/build.yml?query=branch%3Amultiversion+event%3Apush) are available as Actions artifacts and require a GitHub login.

## Commands

`/quoi` opens the Click GUI and `/quoi help` lists all subcommands in game. `/requise` works as an alias for `/quoi`.

Click a category to see its commands. `<value>` is required, `[value]` is optional. Aliases replace only the matching word, so `/quoi huds` is the same as `/quoi hud`.

<details>
<summary><b>General</b> - HUD editor, performance, chat, and party</summary>

| Command | Description |
| --- | --- |
| `/quoi` | Opens the Click GUI. |
| `/quoi help` | Lists the available `/quoi` subcommands. |
| `/quoi hud` | Opens the HUD editor. Aliases: `huds`, `edithud`. |
| `/quoi ct` | Opens the Custom Triggers editor. Aliases: `customtriggers`, `triggers`. |
| `/quoi fps` | Shows your current FPS. |
| `/quoi ping` | Shows your current and average ping. |
| `/quoi tps` | Shows the current and average server TPS. |
| `/clearchat` | Clears the in-game chat. |
| `/ptr` | Transfers the party to a random member. |

</details>

<details>
<summary><b>Configs</b> - <code>/quoi config</code></summary>

Manages global configs. Aliases: `configs`, `cfg`. Names can use up to 32 letters, numbers, `_`, and `-`.

| Command | Description |
| --- | --- |
| `/quoi config` | Shows all configs and the active one. |
| `/quoi config list` | Same as `/quoi config`. |
| `/quoi config create <name>` | Copies the current config and activates the copy. |
| `/quoi config load <name>` | Loads a saved config. |
| `/quoi config delete <name>` | Deletes a config. Deleting the active config loads `default`, which cannot be deleted. Aliases: `remove`, `rm`. |

</details>

<details>
<summary><b>Pets and gear</b> - <code>/quoi pet</code>, <code>equip</code>, <code>loadout</code>, <code>wardrobe</code></summary>

| Command | Description |
| --- | --- |
| `/quoi pet <name>` | Equips a pet by name. Alias: `pets`. |
| `/quoi equip <item>` | Equips an item from your inventory by name. Aliases: `eq`, `equipment`. |
| `/quoi loadout <1-12>` | Equips a SkyBlock loadout slot. Alias: `loadouts`. |
| `/quoi wardrobe <1-9>` | Equips a wardrobe slot. Alias: `wd`. |

</details>

<details>
<summary><b>Dungeons</b> - join floors, leap, and refill items</summary>

| Command | Description |
| --- | --- |
| `/f0` | Joins the Catacombs entrance. |
| `/f1` to `/f7` | Joins a Catacombs floor. |
| `/m1` to `/m7` | Joins a Master Mode floor. |
| `/quoi leap <name>` | Leaps to a teammate by player name. |
| `/quoi leap <class>` | Leaps to a teammate by class: `archer`, `berserk`, `healer`, `mage`, or `tank`. |

**Refill from sacks**

Tops up the item to the given amount, counting what you already carry.

| Command | Item | Default amount | Aliases |
| --- | --- | --- | --- |
| `/quoi ep [amount]` | Ender Pearl | 16 | `pearl`, `pearls` |
| `/quoi ij [amount]` | Inflatable Jerry | 64 | `jerry` |
| `/quoi sl [amount]` | Spirit Leap | 16 | `spiritleap` |
| `/quoi sb [amount]` | Superboom TNT | 64 | `superboom` |
| `/quoi dd [amount]` | Dungeon Decoy | 64 | `decoy` |
| `/quoi tap [amount]` | Toxic Arrow Poison | 64 | `toxic` |
| `/quoi twap [amount]` | Twilight Arrow Poison | 64 | `twilight` |

</details>

<details>
<summary><b>Auto Routes</b> - <code>/route</code></summary>

Edits the route nodes of the current room. Requires the Auto Routes module and only works during dungeon clear. Alias: `/routes`.

| Command | Description |
| --- | --- |
| `/route em` | Toggles edit mode. Routes do not run while it is on. Alias: `editmode`. |
| `/route add <type> [options]` | Adds a node at your position. |
| `/route edit <type> <options>` | Changes the options of the node you are standing in. |
| `/route editdb` | Toggles the block editor for the `dungeon_breaker` node you are standing in. Right-click blocks to add them, or sneak and right-click to remove them. Up to 20 blocks per node. |
| `/route rm [type]` | Removes the closest nearby node, optionally only of one type. Aliases: `remove`, `delete`. |
| `/route rm last` | Removes the last node in the room's list. |
| `/route clear` | Removes all nodes in the current room. |
| `/route restore` | Undoes the last `rm` or `clear`. Alias: `undo`. |
| `/route chain <name>` | Adds newly placed nodes to this chain. |
| `/route chain` | Stops adding new nodes to the active chain. |
| `/route convert <legacy\|rsa>` | Imports `auto_routes.json` (`legacy`) or `rsa.json` (`rsa`) from the config folder. |
| `/route reload` | Reloads the routes from disk. |

**Node types**

| Type | Action |
| --- | --- |
| `etherwarp` | Etherwarps to the block you were looking at when adding the node. |
| `use_item` | Uses the item you were holding, in the direction you were looking. |
| `boom` | Uses Superboom TNT on the block you were looking at. |
| `dungeon_breaker` | Mines the blocks selected with `/route editdb`. |
| `rotate` | Turns your camera to the direction you were looking. |

**Options**

Separate multiple options with spaces, for example `/route add etherwarp radius:1 await:2`.

| Option | Description |
| --- | --- |
| `radius:<number>` | Distance from the centre of the node to its edge. Defaults to `0.5`. |
| `height:<number>` | Height of the node. Defaults to `0.1`. |
| `await:<number>` | Waits for this many secrets before running. |
| `await:raycast` | Waits until the etherwarp target is reachable. `etherwarp` only. |
| `chain:<name>` | Adds the node to a chain. Nodes in a chain run in order. |
| `index:<number>` | Sets the position in the chain, starting at `0`. |
| `start` | Marks the node as a route start and shows it through walls. |
| `unsneak` | Stops sneaking while the node runs. Not available for `etherwarp`. |

With `/route edit`, leave the value empty to reset an option, for example `radius:` or `chain:`.

</details>

<details>
<summary><b>Auto Croesus</b> - <code>/quoi autocroesus</code></summary>

Requires the Auto Croesus module to be enabled. Alias: `croesus`.

| Command | Description |
| --- | --- |
| `/quoi autocroesus go` | Updates prices if needed and starts claiming. |
| `/quoi autocroesus forcego` | Starts claiming without updating prices. |
| `/quoi autocroesus api` | Refreshes the prices. |
| `/quoi autocroesus reset` | Stops claiming and clears the current state. |
| `/quoi autocroesus copylog` | Copies the debug log. |
| `/quoi autocroesus loot` | Shows all logged loot. |
| `/quoi autocroesus loot <floor> [score] [limit]` | Shows loot from one floor (`F1`-`F7`, `M1`-`M7`), optionally with a minimum score and only the latest runs up to the limit. |
| `/quoi autocroesus alwaysbuy` | Lists the items that are always claimed. |
| `/quoi autocroesus alwaysbuy <item id>` | Adds a SkyBlock item ID to the list, or removes it if already present. |
| `/quoi autocroesus alwaysbuy reset` | Restores the default list. |
| `/quoi autocroesus worthless` | Lists the items counted as worth nothing. |
| `/quoi autocroesus worthless <item id>` | Adds a SkyBlock item ID to the list, or removes it if already present. |
| `/quoi autocroesus worthless reset` | Restores the default list. |

</details>

<details>
<summary><b>Auto Hotbar</b> - <code>/quoi hotbar</code></summary>

Manages Auto Hotbar presets. Aliases: `hotbars`, `autohotbar`.

| Command | Description |
| --- | --- |
| `/quoi hotbar save <name>` | Saves your current hotbar as a preset. |
| `/quoi hotbar load <name>` | Loads a preset. Requires the Auto Hotbar module. |
| `/quoi hotbar list` | Lists all presets with their triggers and requirements. |
| `/quoi hotbar delete <name>` | Deletes a preset. Aliases: `remove`, `rm`. |
| `/quoi hotbar setmsg <name> [message]` | Loads the preset when this exact chat message appears. |
| `/quoi hotbar setfloor <name> [floor]` | Limits the preset to a floor, `f1`-`f7` or `m1`-`m7`. |
| `/quoi hotbar setclass <name> [class]` | Limits the preset to `archer`, `berserk`, `healer`, `mage`, or `tank`. |

Leave out the last value of `setmsg`, `setfloor`, or `setclass` to remove that setting. Put preset names with spaces in quotes.

</details>

<details>
<summary><b>Item lists</b> - <code>/quoi autosell</code>, <code>autoclicker</code>, <code>blocking</code></summary>

**Auto Sell**

Alias: `sell`.

| Command | Description |
| --- | --- |
| `/quoi autosell add [item]` | Adds an item by name, or the held item. |
| `/quoi autosell remove [item]` | Removes an item by name, or the held item. Aliases: `delete`, `rm`. |
| `/quoi autosell list` | Shows the list. |
| `/quoi autosell clear` | Clears the list. |

**Auto Clicker**

Each mouse button has its own item whitelist. Alias: `clicker`.

| Command | Description |
| --- | --- |
| `/quoi autoclicker add <left\|right>` | Adds the held item to the whitelist. |
| `/quoi autoclicker remove <left\|right>` | Removes the held item from the whitelist. Aliases: `delete`, `rm`. |
| `/quoi autoclicker clear <left\|right>` | Clears the whitelist. |

**Visual Blocking**

All commands work with both `whitelist` and `blacklist`. Alias: `visualblocking`.

| Command | Description |
| --- | --- |
| `/quoi blocking whitelist add <type> [item]` | Adds an item, or the held item. |
| `/quoi blocking whitelist remove <type> [item]` | Removes an item, or the held item. Aliases: `delete`, `rm`. |
| `/quoi blocking whitelist toggle <type> [item]` | Adds the item if it is missing, otherwise removes it. |
| `/quoi blocking whitelist list` | Shows the list. |
| `/quoi blocking whitelist clear` | Clears the list. |

`<type>` is `skyblock` for SkyBlock IDs or `vanilla` for Minecraft items and tags, for example `/quoi blocking whitelist add vanilla #minecraft:swords`.

</details>

<details>
<summary><b>Utilities</b> - lobby finder, anti-AFK, and timer</summary>

**Lobby finder**

Warps between lobbies until one matches. Move to cancel. Alias: `lobby`.

| Command | Description |
| --- | --- |
| `/quoi findlobby <area> day <number>` | Finds a lobby at or below this Minecraft day. |
| `/quoi findlobby <area> server <id>` | Finds a lobby by server ID. |
| `/quoi findlobby <area> player <name>` | Finds a lobby with this player in it. |

Replace spaces in area names with `_`, for example `/quoi findlobby Crystal_Hollows day 5`. Put names with an apostrophe in quotes, for example `"Spider's Den"`.

**Anti-AFK**

| Command | Description |
| --- | --- |
| `/quoi antiafk <delay>` | Steps left and right with this delay in ticks, at least 20. Move your camera to cancel. Alias: `afk`. |

**Timer**

A stopwatch you can use anywhere. Timer rings from Action Rings control the same timer. Alias: `stopwatch`.

| Command | Description |
| --- | --- |
| `/quoi timer start` | Starts or restarts the timer. |
| `/quoi timer stop` | Stops the timer and shows its time. |
| `/quoi timer time` | Shows the current time without stopping. |
| `/quoi timer cancel` | Stops the timer without showing its time. Alias: `reset`. |

</details>

## Features

<details>
<summary><b>Dungeon</b></summary>

- **Auto Croesus**
  - Claims profitable Croesus chests, with profit estimates, chest keys, and optional Kismet rerolls.
- **Auto Door Opener**
  - Opens nearby Wither and Blood doors with Aura or Triggerbot mode.
- **Auto Blood Rush**
  - Automates blood rushing after the dungeon starts. Can be stopped and resumed from your current position.
  - **Doorcamp** - Travels to the closest locked Wither or Blood door and auras it until it opens, then continues to the next door.
    - Works with the Interactive Map open and skips its own aura when Auto Door Opener is enabled.
- **Auto Routes** (Beta)
  - Edits and runs dungeon routes for teleporting, item use, and block breaking through `/route`.
- **Blood Camp**
  - Predicts Blood Room spawn positions and timings.
- **Dungeon Abilities**
  - Uses class ultimate abilities at specific boss dialogue and enrage messages.
- **Dungeon Breaker**
  - Tracks charges and mines saved blocks automatically or with a triggerbot, with immediate client-side block prediction.
- **Dungeon ESP**
  - Highlights teammates, starred mobs, and Wither bosses.
- **Dungeon Map** (Beta)
  - Shows rooms, doors, players, and dungeon stats, with appearance settings shared by the Interactive Map.
- **Fire Freeze**
  - Shows the F3/M3 Fire Freeze timer and can automate its use.
- **Interactive Map** (Beta)
  - Teleports to rooms and locked doors selected on the map.
- **Puzzle Solvers**
  - Shows dungeon puzzle solutions, with optional automation.
  - **Ice Fill** - Draws the path and can walk it automatically.
  - **Teleport Maze** - Marks possible exit pads and can navigate the maze.
  - **Quiz** - Highlights correct answers, with auto answers or a triggerbot.
  - **Three Weirdos** - Finds the correct chest, with auto interactions or a triggerbot.
  - **Tic Tac Toe** - Shows the best move, with auto play or a triggerbot.
  - **Water Board** - Shows the lever sequence, with auto clicks or a triggerbot.
  - **Creeper Beams** - Marks matching lanterns, with auto shots or a triggerbot.
  - **Blaze** - Shows the shooting order, with auto shots or a triggerbot.
  - **Ice Path** - Draws the silverfish path and can complete it automatically.
  - **Boulder** - Shows the button sequence, with auto completion or a triggerbot.
- **Secrets**
  - Highlights and automatically collects dungeon secrets.
  - **Highlights** - Marks clicked secrets, locked chests, and dropped items, with optional sounds.
  - **Aura** - Clicks nearby secret chests, levers, and skulls.
  - **Triggerbot** - Clicks secrets you aim at.
  - **Auto close chest** - Closes secret chest menus.
  - **Full block** - Expands button, chest, lever, mushroom, and skull hitboxes.
- **Score Calculator**
  - Shows dungeon score with secret, puzzle, death, time, and bonus points, with automatic EZPZ detection and a Force Paul option.
- **Splits**
  - Shows dungeon and boss phase times, including Goldor sections and optional tick times.
- **Warp Cooldown**
  - Shows the dungeon warp cooldown and can block `/joininstance` while it is active.

</details>

<details>
<summary><b>Floor 7</b></summary>

- **Arrow Align**
  - Shows the solution and can complete the device automatically.
- **Auto Invincibility**
  - Swaps to an available invincibility mask or Phoenix Pet after a proc.
- **Auto Leap**
  - **Fast Leap** - Left-click a Spirit Leap to leap to the target for your location.
  - **Auto Leap** - Leaps to configured teammates at clear, boss, device, and relic triggers.
- **Barrier Boom**
  - Uses Superboom when you aim at Goldor's gates.
- **Crystals**
  - Picks up active Energy Crystals in F7 P1 with Aura or Triggerbot mode.
- **Fuck Diorite**
  - Replaces Storm's pillars with glass.
- **Invincibility Timer**
  - Shows mask and Phoenix cooldowns and can announce procs in party chat.
- **Lights Device**
  - Adds a triggerbot and hides useless levers.
- **P4 Platform Highlight**
  - Marks the 3x3 area to mine after Goldor dies.
- **Relics**
  - Adds relic look, a triggerbot and an aura for both pickup and placement.
- **Simon Says**
  - Shows the sequence and can complete the device automatically.
- **Terminals**
  - Opens terminals in P3 with Aura or Triggerbot mode, with optional ground and leap-delay checks.
- **Tick Timers**
  - Shows the Death tick timer during clear and Storm pad and Goldor timers in seconds or server ticks.
- **Wither Cloak**
  - Tracks Creeper Veil, hides cloak creepers, and can activate cloak during the boss countdown.

</details>

<details>
<summary><b>General</b></summary>

- **Action Rings** (Beta)
  - Runs actions like walking, jumping, aligning, item use, and commands when you walk into rings placed in the ring editor. Rings are saved per world.
- **AntiNick**
  - Detects nicked players.
- **Auto Book Combine**
  - Combines matching enchanted books in the Hypixel Anvil.
- **Auto Clicker**
  - Repeats left or right clicks while a keybind is held, with optional item whitelists.
- **Auto GFS**
  - Refills selected items from sacks by amount or timer.
- **Auto Hotbar**
  - Saves and restores hotbar presets, with chat triggers and dungeon floor or class requirements.
- **Auto Join SkyBlock**
  - Joins SkyBlock after connecting to Hypixel.
- **Auto Loadout**
  - Equips one of 12 loadout slots through keybinds or `/quoi loadout`.
- **Auto Sell**
  - Sells items from a configurable list in trade and cookie menus.
- **Auto Wardrobe**
  - Equips wardrobe slots through keybinds or `/quoi wardrobe`.
- **Auto Sprint**
  - Keeps sprint enabled.
- **Chat**
  - Customises chat display, messages, and history.
  - **Chat bypass** - Replaces outgoing characters to bypass chat filters.
  - **Chat peek** - Shows chat while a keybind is held.
  - **Compact chat** - Combines duplicate messages.
  - **Copy chat** - Copies clicked messages, optionally including formatting codes.
  - **Infinite chat limit** - Removes the vanilla 100-message limit.
  - **Keep history** - Preserves chat across disconnects.
  - **Auto dialogue** - Continues NPC dialogues automatically.
  - **Chat replacements** - Cleans up dungeon and Party Finder messages and hides unwanted messages.
- **Escrow Fix**
  - Reopens the Auction House or Bazaar after escrow errors.
- **Inventory**
  - Adds inventory search and a HUD.
  - **Search bar** - Finds items by name or lore and evaluates arithmetic.
  - **Inventory HUD** - Shows inventory slots, with an optional player model.
- **Player Display**
  - Adds SkyBlock stat HUDs and can hide vanilla status bars.
  - **Health** - Shows health, a health bar, and effective health.
  - **Mana** - Shows mana, overflow mana, and ability usage.
  - **Other stats** - Shows vitality, defence, speed, Crimson stacks, and Salvation.
  - **Secrets** - Shows the current room's secret count, with an optional SBA-style layout.
- **Titles**
  - Shows configurable titles or subtitles for AutoPet rules, invincibility procs, and Shadow Assassin alerts.
- **Tweaks**
  - Fixes camera bounce when sneaking, mutes sounds, and fixes SkyBlock cooldowns, interactions, fog, and cursor resets.

</details>

<details>
<summary><b>Misc</b></summary>

- **Auto Carnival**
  - Shoots the Dart Tube automatically in Carnival's Zombie Shootout.
- **Auto Fish**
  - Automatically reels in your fishing rod on bites, with optional recasting.
- **Auto Lasso**
  - Automatically reels in Hunting Lassos on the REEL prompt.
- **Cat Mode**
  - Adds meows and cat visuals.
  - **Meow sound and text** - Replaces sounds with meows and words with "meow".
  - **Falling cats** - Draws falling cats in menus.
  - **Cat models** - Renders yourself or other players as cats.
- **Chocolate Factory**
  - Automates clicks, upgrades, Time Tower, and stray rabbits, with Chocolate Hunt egg ESP.
- **Custom Triggers** (Beta)
  - Runs actions on configurable chat, keybind, and game events. Open the editor with `/quoi ct`.
- **Dojo** (Beta)
  - Adds challenge-specific overlays and automation.
  - **Force** - Highlights negative-point mobs and can block attacks on them.
  - **Mastery** - Shows target tracers and can aim and shoot automatically.
  - **Discipline** - Highlights valid mobs, blocks wrong attacks, and can swap swords.
  - **Swiftness** - Moves between green wool targets automatically.
  - **Control** - Predicts the skeleton's position, with auto aim and centring.
  - **Tenacity** - Shows fireball trajectories and impact areas.
- **Great Spook**
  - Triggers its solvers and spawn title directly from chat messages.
  - Automatically answers Quick Maths and Public Speaking in all chat and signs Commitment Phobia's document.
  - Configures each auto solver separately, with an answer delay in client ticks that defaults to zero.
  - Shows a Primal Fear spawn title, with an option to hide it in dungeons.
- **Mirrorverse Solvers**
  - Adds overlays and automation for the Rift's Mirrorverse.
  - **Lava Maze** - Walks the maze route automatically.
  - **Lava Parkour** - Moves and jumps through the parkour.
  - **Craft Room** - Shows mirrored mobs and crafting recipes.
  - **Red Green** - Automates movement and interactions.
  - **Tiny Dancer** - Performs movement, jumps, sneaks, and punches to the beats.
  - **Tubulator** - Climbs the parkour route automatically.
- **Rift**
  - **Wilted Berberis** - Tracks bushes from particles and highlights learned respawn sequences in Dreadfarm while holding a Farming Wand.
- **Slayers**
  - Adds boss ESP, spawn alerts, and spawn and kill time messages.
  - **Enderman** - Highlights the Yang Glyph beacon and draws a tracer.
  - **Blaze** - Adds dagger attunement, damage dodging, and a Gummy Polar Bear timer.

</details>

<details>
<summary><b>Render</b></summary>

- **Click GUI**
  - Configures modules, themes, keybinds, HUDs, and the size of menus and HUDs.
- **Custom Main Menu**
  - Replaces the vanilla menu with custom backgrounds, colours, and server shortcuts.
- **Etherwarp Overlay**
  - Shows the predicted Etherwarp destination.
- **Hide Players**
  - Hides players by distance or context, with optional click-through.
- **Info HUD**
  - Shows FPS, TPS, ping, and Minecraft day.
- **Item Animations**
  - Customises held item position, scale, rotation, swings, and other animations.
- **Name Tags**
  - Adds custom tags with distance, colour, background, and shadow settings.
- **Nick Hider**
  - Replaces your displayed name with a configured name and colour.
- **Player ESP**
  - Highlights players through walls.
- **Render Optimiser**
  - Controls text shadows, fog, entity visibility, particles, overlays, and full bright.
  - **Container dim** - Adjusts the dark overlay behind inventories and container menus. Set to 0% to remove it.
- **Revert Master Stars**
  - Restores the old red Master Star display.
- **Trajectories**
  - Shows bow and Ender Pearl paths, with optional impact boxes and planes.
- **Visual Blocking**
  - Shows a visual blocking pose while holding use, with optional third-person rendering.
  - Adds item whitelists and blacklists with Minecraft item, tag, and SkyBlock ID support.
- **Trail**
  - Draws a trail behind you.
- **Waypoints**
  - Creates temporary waypoints from coordinates in chat.

</details>

<details>
<summary><b>Mining</b></summary>

- **Ability Alert**
  - Alerts when your mining ability is ready.
- **Auto Excavator**
  - Loads Suspicious Scrap and a chisel, then digs automatically in the Fossil Excavator.
- **Commission Display**
  - Shows commissions in a HUD with completion titles and highlights.
- **Crystal Hollows Map**
  - Shows players, structures, and route blocks on a map.
- **Crystal Hollows Scanner**
  - Finds structures and mining route blocks in loaded chunks.
- **Ghost ESP**
  - Highlights or hides Ghosts in the Mist.
- **Glacite Tunnels**
  - Routes collector commissions and adds a base warp keybind.
- **Mineshaft ESP**
  - Highlights corpses, fossils, and Glacite mobs, with an option to hide looted corpses.
- **No Gemstone Desync**
  - Refreshes adjacent gemstone blocks after mining.

</details>

## Discord
Join the [quoi! Discord](https://discord.gg/QCWgrQ57pN) or DM me (@jcnlk).

## Contributing
Bug reports and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) for the setup and guidelines.

## License
quoi! is licensed under [GPL-3.0](LICENSE). Credits and third-party licenses are in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

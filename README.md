# Java Rogue

A console roguelike written in Java 21, inspired by the original *Rogue* (1980). Explore a procedurally generated dungeon of 21 levels, fight monsters, collect treasure, and try to reach the bottom alive. Playable in classic 2D or a first-person 3D raycasting mode.

## Features

- **21 procedurally generated levels**, each built as a 3×3 grid of rooms linked by corridors. Room connectivity is validated during generation so every level is fully traversable.
- **Six enemy types**, each with distinct stats and movement: Zombie, Vampire, Ghost, Ogre, Snake Mage, and the item-mimicking Mimic.
- **Turn-based combat** resolved in three stages — hit chance (from agility), damage (from strength and weapon modifiers), then applied damage.
- **Items and inventory**: food, elixirs, scrolls, weapons, and treasure, stored in a backpack that holds up to nine of each type.
- **Fog of war** driven by raycasting (Bresenham line-of-sight): unexplored areas stay hidden, explored rooms show only their walls, and the current room is fully lit.
- **Colored doors and keys** with generation checks that guarantee no soft-locks (every key stays reachable).
- **Adaptive difficulty** that scales enemy count and loot to the player's performance.
- **First-person 3D mode** rendered with raycasting, with the 2D map kept as a corner minimap.
- **Persistent progress and a scoreboard**, saved to JSON and restored on restart.

## Architecture

The project follows a clean, layered architecture with dependencies pointing inward toward the domain. Layers communicate through an MVP-style presenter, and the domain depends on no framework.

- **`domain`** — all game logic: entities (player, enemies, levels, rooms, items), level and door/key generation, combat, enemy AI, fog of war, 3D raycasting, and difficulty balancing. Framework-independent.
- **`presentation`** — the Lanterna-based terminal UI and input handling (`GameView`, `GamePresenter`).
- **`data`** — JSON persistence for saves and the scoreboard (`JsonGameRepository`), accessed through the `GameRepository` interface so the domain never depends on the storage details.

## Requirements

- Java 21 (a toolchain is declared, so Gradle can provision it)
- No manual dependency setup — Gradle pulls Lanterna and Gson from Maven Central

## Build and Run

This is a plain-Java application built with the Gradle `application` plugin. Run it from a real terminal (Lanterna needs a TTY for rendering and input):

```bash
./gradlew run
```

To build a distribution instead:

```bash
./gradlew build
```

## Controls

### 2D mode

| Key | Action |
|-----|--------|
| W / A / S / D | Move up / left / down / right |
| H | Use a weapon from the backpack |
| J | Use food from the backpack |
| K | Use an elixir from the backpack |
| E | Use a scroll from the backpack |
| 1–9 | Pick an item from the prompted list |
| 0 | Drop the equipped weapon |
| Tab | Switch to 3D mode |
| Escape | Cancel / open menu / quit |

### 3D mode

| Key | Action |
|-----|--------|
| W | Move forward |
| S | Move backward |
| A | Turn left |
| D | Turn right |
| H / J / K / E | Use items (same as 2D) |
| Tab | Switch back to 2D mode |
| Escape | Cancel / open menu / quit |

## Map Symbols

| Symbol | Color | Meaning |
|--------|-------|---------|
| `@` | White | Player (2D) |
| `^ v < >` | White | Player facing direction (3D) |
| `z` | Green | Zombie |
| `v` | Red | Vampire |
| `g` | White | Ghost |
| `O` | Yellow | Ogre |
| `s` | White | Snake Mage |
| `m` | White | Mimic (revealed) |
| `f` | Red | Food |
| `e` | Colored | Elixir |
| `S` | Colored | Scroll |
| `w` | Blue | Weapon |
| `*` | Yellow | Treasure |
| `K` | Colored | Key |
| `E` | Cyan | Exit to the next level |

## Gameplay Notes

- The player starts each level in an enemy-free starting room and must reach the exit to descend.
- The game is fully turn-based: every player action advances the enemies.
- Deeper levels bring more and tougher enemies, fewer helpful items, and richer treasure.
- Death resets the run; the result (deepest level and treasure collected) is recorded to the scoreboard, sorted by treasure.

## Persistence

Progress is stored as JSON under `data/`:

- `save.json` — current run state and per-run statistics
- `scoreboard.json` — all recorded runs, sorted by treasure collected

Statistics tracked per run include treasure, level reached, enemies defeated, food eaten, elixirs drunk, scrolls read, misses, and cells moved.

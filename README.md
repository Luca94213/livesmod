# HardrockSMP

A Minecraft server plugin for the Hardrock SMP. It adds a lives system, player graves, revival mechanics, and a custom Live Block item.

## Features

- Players start with a configurable number of lives.
- Losing a life on death; players are banned when they run out.
- Graves are created when a player loses their final life.
- Players can browse graves with `/grave`.
- A Live Block can be used to trade the configured number of netherite ingots for an extra life, up to the configured maximum.
- Player-versus-player combat starts a configurable timer that prevents grave teleporting.
- Admin commands to set lives, unban players, and give Live Blocks.
- Messages and grave sign text can be customized in `config.yml`.

## Requirements

- A Java runtime compatible with the target server. This project currently compiles for **Java 25**.
- A Paper-compatible server providing the **Purpur 26.3 API** (the API version declared by this project).
- Maven 3.9 or newer to build from source.

The plugin targets the Purpur 26.3 snapshot API. It may not load on older Minecraft/server versions without code and descriptor changes.

## Build

Clone the repository and run:

```bash
mvn clean package
```

The plugin JAR will be created in `target/`, named similar to `HardrockSMP-1.0.0.jar`.

To install it, stop your server, place the JAR in the server's `plugins/` directory, and start the server. The default configuration will be generated in `plugins/HardrockSMP/config.yml`.

## Commands

| Command | Description | Permission |
| --- | --- | --- |
| `/grave` | Opens the grave browser. | `hardrock.grave` |
| `/lives` | Shows your current lives. | None |
| `/lives set <player> <amount>` | Sets a player's lives. | `hardrock.admin` |
| `/lives unban <player>` | Unbans a player and restores them with one life. | `hardrock.admin` |
| `/liveblock give <player> [amount]` | Gives a player one or more Live Blocks. | `hardrock.admin` |

`hardrock.grave` is granted to everyone by default. `hardrock.admin` is granted to operators by default.

## Configuration

The main settings are in `config.yml`:

```yaml
max-lives: 3
life-cost: 5
combat-seconds: 30
```

The same file also contains the ban message, grave sign text, and player-facing messages. Changes can be made while the server is stopped; restart the server to apply them.

## Data and backups

The plugin stores player life, ban, grave, and revival data in its plugin data folder. Back up the entire `plugins/HardrockSMP/` directory before updating the plugin or changing server versions.

## Development

Source code is under `src/main/java/dev/hardrocksmp/`. Plugin metadata and the default configuration are under `src/main/resources/`.

Pull requests and bug reports are welcome. Include your server software/build, Minecraft version, Java version, and relevant console output when reporting a problem.

## License

No license has been specified yet. Unless a license is added to this repository, all rights are reserved by the copyright holder; do not assume the code is available for reuse or redistribution.

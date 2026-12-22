# Castle Server

A standalone Minecraft **1.8.9** test server (Paper 1.8.8, protocol 47)
with a Mini Castle BedWars map, game logic, and a strict built-in
anticheat. Built as a companion to
[hypixel-proxy](https://github.com/kotda0813/hypixel-proxy): point the
proxy at this server to test proxy features without a real Hypixel
account.

## Run

Requires Java 8 (Paper 1.8.8 does not run well on newer Java).

```bash
./build.sh   # downloads Paper 1.8.8, compiles the CastleCore plugin
./start.sh   # starts on port 25566, offline mode
```

Connect with Minecraft 1.8.9 to `127.0.0.1:25566`, or through the proxy:

```bash
UPSTREAM_HOST=127.0.0.1 UPSTREAM_PORT=25566 UPSTREAM_AUTH=offline \
  PROXY_LOCAL_ONLINE_MODE=false bun run start   # in hypixel-proxy
```

## Features

- **Mini Castle map** generated on startup: 64x64 arena, red/blue
  castles, three beds per team (Heart ♥, Star ★, Square ■), center wall
  with tunnel, diamond/emerald generators, launch pads, trees
- **Teams**: players alternate red/blue, team wool + sword kit
- **Beds**: break enemy beds (own beds protected), broadcast + streak
- **Generators**: diamond, emerald, iron, gold drops every 10 seconds
- **Streak points**: +1 per kill, +10 per bed, Tier 1 = 30, Tier 2 = 60
- **Scoreboard**: bed status, streak points, player count
- **Strict anticheat**: Speed, Fly, AutoClicker, Reach, ChatSpam,
  InvalidRotation; setback at VL 15, kick at VL 50
- **Test commands**:
  - `/castle` — bed and streak status
  - `/ac [reset|strict on|off]` — anticheat control
  - `/simlag [seconds]` — freeze the main thread to test lag detection
  - `/nicktest` — fake join message for nick-checker testing

Join messages use the Hypixel lobby format
(`Name has joined (n/80)!`) so proxy nick detection can be tested.

## License

MIT. Paper is downloaded separately and is not redistributed here.

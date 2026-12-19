# MCRailPIDS

Private passenger information for existing minecart railways. The server mod runs on a
Minecraft Java 26.3 dedicated Fabric server. Players can use an unmodified
client. The mod observes occupied carts and leaves switches, power and speed alone.

## Build and install

Use the project's mise configuration for Temurin 25 and the Gradle wrapper.

```sh
mise trust
mise install
mise exec -- ./gradlew clean build
```

Install `build/libs/mcrailpids-0.1.0.jar` alongside Fabric API
`0.169.4+26.3` and Fabric Language Kotlin `1.14.4+kotlin.2.5.0` in the
server's `mods/` directory. The tested Fabric Loader version is `0.20.1`.

The first start creates `<world>/mcrailpids/network.json` from the
[bundled Line 7 network](src/main/resources/line-7.json). The server writes
`markers.json` in the same directory on the first edit. Back up both files
with the world. Edit the network file and use commands to manage markers.
Each line may specify either `"colour": "#5EB6E4"` or `"color": "#5EB6E4"`.
Use six hexadecimal digits. Omission selects a neutral default. Using both
keys on one line or supplying a malformed value rejects the reload.

## Optional passenger display

Install `client/build/libs/mcrailpids-client-0.1.0.jar` in the client's
`mods/` directory with the same Minecraft, Loader, Fabric API and Fabric
Language Kotlin versions. Use only the server JAR on the dedicated server.
Without a compatible companion the server keeps using the private action
bar. The companion stays idle on servers without a matching channel.

A compatible rider sees a panel at the top of the HUD. Three gold arrows
point toward the next stop. They indicate direction only. At arrival the
panel shows the platform and following station or **Terminus**. F1 hides
the display with the rest of the HUD.

| Client command | Effect |
| --- | --- |
| `/pids style modern` | Draw a smooth PNG panel with a sans-serif font (default). |
| `/pids style vanilla` | Draw with Minecraft's active font and pixel graphics. |
| `/pidsclient continuous` | Keep the latest panel visible while riding (default). |
| `/pidsclient brief` | Hide each panel after five seconds. |
| `/pidsclient off` | Suppress automatic panels and action-bar fallback after negotiation. |
| `/pidsclient static` | Freeze the arrows. |
| `/pidsclient animated` | Resume arrow motion (default). |

Switch styles while riding to redraw the current panel without restarting
its timer. The modern renderer generates a PNG locally from the current
station data and reuses it while the arrows move. It uses Java's system
sans-serif font, so the exact typeface can vary across computers. No extra
rendering mod is required. Very small windows and image rendering failures
fall back to the vanilla layout.

The companion saves settings in `config/mcrailpids-client.properties`.
The server mute `/pids off` overrides all client modes. Use `/pids on` to
lift it. Manual recaps remain available in every mode.

## Mark a pilot journey

Builders need the vanilla game master permission level (2). Look at an
existing rail within reach for each mark command. Place each marker **after**
the relevant points in the direction of travel.

```text
→ entry points → A inside → brakes and button → exit points → D outside →
```

1. At Redstone Hi-Tech Park on the exit toward Fortress Portal, run
   `/pids mark redstone_hi_tech_park 3 d`.
2. Inside Zombified Piglin Farm on the arrival track, run
   `/pids mark zombified_piglin_farm 4 a`.
3. Run `/pids check`. With only these two assignments, 34 keys should
   still be unmarked. Waiting on the brakes should be silent.
4. With a vanilla client, ride from either starting track. Expect **7 · Next Zombified Piglin Farm**
   and then **Zombified Piglin Farm · P4** above the hotbar. Check that nearby
   players see neither message. At the farm, `/pids` should name Central
   Railway Station next. Check readability at large GUI scales.
5. On the other Redstone exit, run `/pids mark redstone_hi_tech_park 2 d`.
   Ride toward Iron Town and check that Paper Factory is next.

A fresh rider sees nothing until a departure. Use `/pids` for the latest
recap, `/pids route` for remaining stops and `/pids off` or `/pids on` for
automatic announcements. Muting lasts until re-enabled or the server restarts.
Dismounting ends the journey.

**One-way assumption.** A backwards push across a departure marker can start
a journey in the wrong direction. Keep markers away from routine shunting.
Repeated crossings of the same marker without another transition are suppressed.
Start the JVM with `-Dmcrailpids.trace=true` to log occupied rail entries by
cart, tick, dimension and position during commissioning.

## Maintain the railway

- Use `/pids inspect` or `/pids unmark` while looking at a block. Both accept
  explicit coordinates, for example `/pids inspect minecraft:overworld 10 64 -30`.
- `/pids check` reports active, missing, unchecked and unmarked rails.
  Unloaded chunks stay unloaded. Breaking a rail preserves its assignment,
  including across restarts. Restoring any rail reactivates it. Explicitly
  unmark before repurposing a coordinate.
- In network version 1 each stop row contains the station ID, platform toward
  the last stop and platform toward the first stop. Use strings for all three.
  Each station, platform and role combination must resolve to one journey.
  Termini can share arrival and departure platforms on separate rails.
- `/pids reload` validates the network before publishing it. An invalid edit
  or a change that would orphan a registration leaves the current network
  running. A changed network clears active journeys. If startup fails, check
  the log, repair the files and run the same command.

## Verification

`mise exec -- ./gradlew test` runs JVM tests. The full build also launches
a local Fabric GameTest server with mock riders. Use a clean build to discard
any registrations left in the test world after a failed test.

```sh
mise exec -- ./gradlew clean build
mise exec -- ./gradlew clean build -PfastCarts=true
```

The second run enables the minecart improvements experiment in the test world
and checks multiple rail entries in one tick. The test-only mixin is excluded
from the mod JAR. The server tests exercise synthetic tracks. The two starting
tracks, button behavior and client display still need a Line 7 playtest.

To run the graphical test with a display, use
`mise exec -- ./gradlew :client:runClientGameTest -PclientTests`.
It sends fixed panels from a test world to the companion. For live
acceptance, ride D3 → A4 with vanilla and companion riders in separate
carts. Check that the panel replaces the automatic bar for the companion
only, shows Central Railway Station next at A4 and clears on dismount.
Mark farm D4 and check that Central becomes the highlighted stop. Repeat
with a large GUI scale, then check a turnaround, reconnect and reload.

# Stage 2 · Optional passenger display

Second draft for review · December 2026 · [Annotated v1](design-v1.md)

Two riders take the [Line 7 pilot](../01-line-7-pilot/stage-1.md) in
separate carts. At Redstone Hi-Tech Park D3, the companion shows a large
top-centre panel and the vanilla rider sees a private action bar. Both
identify Zombified Piglin Farm as the next station. At A4 the panel shows
the same station and platform as the action bar, plus the following stop
available through the vanilla rider's `/pids` recap.

## One grid for both screens

Use the [hand sketch](pids-sketch.png) for placement and the
[MTRD example](pids-example.svg) for proportions, typography and contrast.
Keep the header and column divider fixed when the cart enters a station.
The 1920 × 360 mockups put the divider at x = 540 and the header edge at
y = 88. These are proportions for the HUD. The blue (`#5EB6E4`) comes from
the example and is provisional.

| Cell | Departure | Expected arrival |
| --- | --- | --- |
| Top left, line colour | Full line name only, e.g. **Line 7** | Same |
| Top right, dark background | **Terminus** followed by the destination | Same incoming destination |
| Bottom left | **Next Station**, station name, optional interchanges | **Arrived at**, station name, platform, optional interchanges |
| Bottom right | Route strip in travel order | **Next Station** and following stop, or **Terminus** |

Omit the separate short line badge. Use contrasting text on the line
colour. When the featured station serves other lines, place **Interchange
for** and coloured line names beneath its details. Make room by wrapping
the name and reducing spacing first. Hide the whole interchange row when
empty, as it is throughout the [bundled network](../../../src/main/resources/line-7.json).

### Departure · Redstone Hi-Tech Park D3

![Line 7 to Fortress Portal. Arrows run from Redstone Hi-Tech Park to the highlighted Zombified Piglin Farm.](departure-v2.svg)

> Some style issues: 
>
> - Do not use a big black stroke around the next station, please use a golden colour. 
> - The arrows should be in a golden colour, and just 3 arrows are OK. The arrows can be wider, and the margin between the arrows should be equal to the width of the arrow. 
> - The grey line should be continuous.
> - Also fill the future segments with the line's colour.
> 
> Reference for the style of the arrows: ![alt text](arrows-sketch.png)

Read left to right in either direction of travel. Use the server's ordered
window and zero-based highlight `h`. At D3, `h = 2`. Enlarge and fill that
stop, bold its label and repeat its name in the lower-left cell.

Draw every segment on the same centreline with the same outer height
(24 units at y = 184 in the mockup). For the segment joining stops `i`
and `i + 1`, use the [pilot strip conventions](../01-line-7-pilot/design-v2.md)
with the following treatment.

| Position | Appearance |
| --- | --- |
| Completed, `i < h - 1` | Grey dashes with grey stop rings and subdued labels |
| Current, `i = h - 1` | Solid band in the line colour with several contrasting right-pointing chevrons embedded inside it |
| Future, `i >= h` | Two strokes in the same line colour separated by a narrow white gap |

Move the chevrons at constant speed, clipping them inside the band between
the stop rings. Loop locally and freeze them for reduced motion. The arrows
show direction only. Rail entries give no distance, progress or arrival time.

### Arrival · Zombified Piglin Farm A4

![Line 7 to Fortress Portal. Arrived at Zombified Piglin Farm, platform 4. Central Railway Station is next.](arrival-v2.svg)

At A4 keep the farm in the left cell. Replace the strip with the following
stop from the incoming journey. Continuous mode holds this view while the
cart waits. Farm D4 starts a fresh departure panel highlighting Central
Railway Station. A different D can change the direction immediately.

At Fortress Portal A1 keep the incoming header, station, platform and any
interchanges. Replace the entire lower-right content with **Terminus**.
Wait for a new D before showing a return direction.

An unexpected A during a journey produces **Confirmed**. Clear the grid
and show only the confirmed station and platform in a neutral panel.
Mounting, waiting before departure and crossing A before the first D
stay silent.

### Fitting the HUD

Measure the active font in scaled GUI coordinates. Keep the crosshair and
hotbar clear and respect hidden HUD mode. Wrap stop labels to two lines.
If five stops do not fit, take three starting at
`clamp(h - 1, 0, window.size - 3)` and subtract that start from `h`.
Keep windows of two or three intact. Preserve the current segment even
at the terminus end of the strip. If space still runs out, omit the strip
or stack the arrival details. Give the featured name and platform priority
over secondary details.

## Server and client boundary

[Journey.kt](../../../src/main/kotlin/cc/cclvi/mcrailpids/Journey.kt)
already derives the display state. Convert each snapshot once on the
server. The client lays out the supplied values and animates the arrows.
It never infers crossings or predicts a route. Keep rail observation,
rider validity, commands, permissions and world files on the server.

Keep the existing server JAR and propose a separate optional client JAR
in the same Gradle build, with its own mod ID and client-only entrypoint.
Package shared Kotlin message types and codecs in both. Keep rendering
classes off the dedicated server classpath. The pilot uses server-only
Loom configuration. Verify both launches with a static panel first,
keeping Minecraft 26.3, Temurin 25 and the existing Fabric pins.

### Proposed protocol v1

The design revision and wire version are independent. Send plain text
and colour values. Both route screens include the full line name and
colour, destination name, featured station name and interchange names
and colours. Translate the remaining fields as follows.

| Server snapshot | Additional panel data |
| --- | --- |
| Departure | Ordered names from `window` (2–5 stops) and `highlight`. The current segment ends at the highlight. |
| Arrival | `station.platform` as a string and either `remaining.first().name` or an explicit terminus when `remaining` is empty |
| Confirmed | Only `station.name` and `station.platform`, with no route fields |

Arrival needs no cached strip. Departure already includes the featured
stop at the head of `remaining`, so that list cannot supply the preceding
stop. Use the window for the strip. Keep the full remaining route on the
server for `/pids route`.

Bound strings and lists. Validate modes, arrival variants and
`1 <= highlight < window.size` before rendering. Add optional
`"colour": "#RRGGBB"` to line definitions in the strict
[network reader](../../../src/main/kotlin/cc/cclvi/mcrailpids/Network.kt)
with tests. Use a neutral high-contrast default for existing worlds.
Reject malformed colours on reload and retain the last valid network.

### Private delivery and clearing

1. Start with the [existing action bar](../../../src/main/kotlin/cc/cclvi/mcrailpids/Announcements.kt).
   Request capabilities only on a supported channel. The companion replies
   with protocol version and preferred mode. Absent or incompatible clients
   keep vanilla delivery. On a server without MCRailPIDS the companion stays idle.
2. Select delivery per connection in
   [Riders.kt](../../../src/main/kotlin/cc/cclvi/mcrailpids/Riders.kt).
   On agreement clear any active PIDS bar and send the current valid
   snapshot once if enabled, even when negotiation finishes mid-ride.
3. Deliver each transition privately through one path. Duplicate crossings
   produce no update. If encoding fails, clear any stale panel and use the
   action bar for that update if enabled. No per-frame packets are needed.
4. Send **Clear** on dismount, cart or dimension change, invalidating
   reload or mute. Remove the panel and cancel its timer. Clear locally
   on world replacement or disconnect, discard queued work for the old
   connection and forget negotiation state on disconnect.

## Display controls

| Local preference | Automatic display after negotiation |
| --- | --- |
| Continuous (proposed default) | Hold the latest valid panel until replaced or cleared. |
| Brief | Hide locally five seconds after each update. |
| Off | Hide immediately and suppress both panel and action-bar fallback. |

Remember the preference locally and report changes to the server.
The server's `/pids off` mute takes precedence. Changing the client mode
cannot lift it. `/pids on` respects the local preference. When automatic
display becomes visible again, send the latest valid snapshot once.
Keep manual `/pids` and `/pids route` available in every mode.

## Review and acceptance

- Preview both SVG layouts in game with the active font, large GUI scale,
  a three-stop window, reduced motion and a fixture with interchanges.
  Review panel size, Line 7 colour, brief duration and two-JAR packaging.
- Cover snapshot conversion, colour parsing, clipping at both ends and
  mute precedence in JVM tests. Exercise delivery, clearing and rider
  swaps in server GameTests under both movement modes.
- Ride D3 → A4 → D4 with vanilla and companion clients. Compare both
  displays with the mockups and vanilla recap. Check an idle bystander,
  Redstone D2 toward Iron Town, a missed A, an unexpected A, a terminus
  and a turnaround. Capture departure, arrival and terminus screenshots.
- Check mid-ride negotiation, dismount during brief mode, reconnect,
  reload, an incompatible companion and a server without MCRailPIDS.

Sign rendering, Web UI, route extensions and rail physics remain outside
this stage.

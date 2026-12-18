# Stage 2 · Optional passenger display

> Several boxes are not aligned, and I have correct them, although they are not important at all.

First design for review · December 2026

The first milestone is the same [Line 7 pilot](../01-line-7-pilot/stage-1.md)
with two riders on separate carts. A rider with the companion sees a large
top-centre panel. A vanilla rider still receives the private action bar.
Both learn the same next station from the same two marked rails.

## What the rider sees

Follow the [original sketch](../01-line-7-pilot/line-style-handscript.png)
and the [annotated design](../01-line-7-pilot/design-v2.md). Keep the
crosshair and hotbar clear. Mounting, waiting and crossing an arrival
marker before the first departure stay silent.

### Redstone Hi-Tech Park D3

> Considering we're implementing the client mod and the UI, so I think you can also draw these images with SVG or even PNG/JPEG.
>
> I prefer this style: ![alt text](arrows-sketch.png)

```text
┌──────────────────────────────────────────────────────────────────────────┐
│  7   Line 7                                       Toward Fortress Portal │
│  Next station                                                            │
│  Zombified Piglin Farm                                                   │
│                                                                          │
│      ○ ┄┄┄┄┄┄┄┄┄ ○  › › › › › ›  ◉ ══════════════ ○ ════════════ ○       │
│    Paper      Redstone        Zombified        Central       Diamond     │
│   Factory   Hi-Tech Park     Piglin Farm    Railway Station    Plain     │
└──────────────────────────────────────────────────────────────────────────┘
```

Read left to right in either direction. Draw completed segments in dashed
grey, move chevrons from Redstone toward the farm, and draw future segments
as double lines in the line colour. Enlarge the featured stop and repeat
its name above the strip. Animate locally at a constant rate. The markers
provide no distance estimate, so the chevrons never imply percentage
complete or time to arrival.

> - Remove the short line name/label at top left.
> - Change the screen into the 2*2 grid view
> - The linegraph in my sketch is only for reference, keep the old style that we've confirmed. 
>
> About the grid view, you can just refer to the SVGs in mtrd: ![pids-example](pids-example.svg)
>
> You can keep the grid view, and the elements in this SVG, but replace the line graph in the five station span part. 
>
> All of the segments should be at the same height, the completed should be in grey, the current and the future should be in the same colour of the line, and the current segment should contain several arrows **embedded** in the segment lines. 

### Zombified Piglin Farm A4

```text
┌──────────────────────────────────────────────────────────────────────────┐
│  7   Line 7                                       Toward Fortress Portal │
│  Arrived at                           Next station                       │
│  Zombified Piglin Farm                Central Railway Station            │
│  Platform 4                                                              │
└──────────────────────────────────────────────────────────────────────────┘
```

> Also I prefer the 2*2 grid view for this screen. 

Continuous mode holds this panel while the cart waits. Farm D4 advances
the strip to Central Railway Station. At Fortress Portal A1, replace the
next-station column with **Terminus**. Wait for a new D before showing a
return direction. An unexpected A during a journey shows only the confirmed
station and platform. Clear the previous route, destination and transfers.

Show a transfer row only when other lines serve the featured station.
For the bundled network this row is absent. Use the same station ID for
the farm on approach and arrival, even when different lines use different
platforms.

### Layout under pressure

Measure text in scaled GUI coordinates using the active font. Start with
five stops from the server's window. On narrow screens take three centred
on the highlight, clamped to the available ends, and adjust the highlight
index. Keep both stops on a two-stop line. Wrap labels to two lines, then
drop the strip if it would obscure the main text. Stack the arrival columns
when necessary. Keep the station and platform readable before adding
secondary details. Respect hidden HUD mode and offer static chevrons for
reduced motion.

## Server and client boundary

Keep [Journey.kt](../../../src/main/kotlin/cc/cclvi/mcrailpids/Journey.kt)
as the sole source of predictions. It already produces the screen, route
window, highlight, remaining stops and transfers. In
[Riders.kt](../../../src/main/kotlin/cc/cclvi/mcrailpids/Riders.kt), isolate
the current action-bar send and clear operations behind a delivery choice
per connection. Keep rider validity, commands, permissions, rail hooks and
world files on the server.

**Proposed packaging.** Keep the existing server JAR and add an optional
client JAR in the same Gradle build. Give the client a distinct mod ID and
a client-only entrypoint. Share a small Kotlin protocol module packaged
with both artifacts. Keep rendering classes off the dedicated server
classpath. The pilot currently uses server-only Loom configuration, so
verify both launch configurations with a static panel before extending
the protocol. Keep Minecraft 26.3, Temurin 25 and the existing Fabric pins
for this first pass. A companion on a server without MCRailPIDS stays idle.

### Delivery and compatibility

1. On join, use the vanilla path until the server and client agree on a
   supported protocol. Only send a capability request on a supported channel.
   Forget negotiation state on disconnect.
2. On agreement, clear any active PIDS action bar and send the rider's
   current valid snapshot if enabled. This covers negotiation during a ride.
   For an absent or incompatible companion, retain Stage 1 behavior.
3. On each journey transition send one private update through the selected
   path. Duplicate rail entries produce no update. The client never reports
   station IDs or decides that a crossing occurred.
4. Send a clear on dismount, cart or dimension change, invalidating reload
   or mute. Also clear locally on disconnect and world replacement. Discard
   queued work for a previous connection. A new rider starts with no panel.

### Proposed version 1 messages

| Message | Contents |
| --- | --- |
| Client capabilities | Supported protocol version and preferred display mode |
| Departure | Line badge, name and colour, destination, featured name, transfers, up to five stop names and zero-based highlight |
| Arrival | Line details, destination, featured name, platform string, transfers and either the following station or an explicit terminus flag |
| Confirmed | Station name and platform string only |
| Clear | Remove the current panel and cancel its timer |

Use bounded lists and strings. Validate highlight bounds, mode values and
arrival variants before display. Send plain text and colour values only.
If the server cannot encode a valid panel, use the private action bar for
that update unless muted. Keep the full remaining route available through
`/pids route`. No world coordinates, registry edits or per-frame packets
are needed.

Add an optional `"colour": "#RRGGBB"` field to each line. Update the strict
network reader and tests in the same change. Use a neutral high-contrast
default when omitted so existing worlds load unchanged. Reject malformed
values during reload and keep the last valid network. Pick the actual
Line 7 colour during review.

## Display controls

| Preference | Behavior |
| --- | --- |
| Continuous (proposed default) | Hold the latest valid panel until replaced or cleared. |
| Brief | Show each update for five seconds, then hide it locally. |
| Off | Hide immediately and suppress automatic messages on both paths. |

Let the client remember its preference locally. Treat the server's existing
`/pids off` as a separate mute that takes precedence. A client mode change
cannot undo it. `/pids on` lifts that mute and respects the client preference.
When switching back to a visible mode, request the current valid snapshot
once. Keep manual `/pids` and `/pids route` available in every mode.

## Implementation and review order

1. **Preview.** Render both panels from fixed Line 7 examples. Review
   placement, font size, long labels and three-stop fallback before networking.
2. **Connect.** Add codecs, negotiation and delivery selection. Check that
   a vanilla rider and an incompatible companion each receive only the action
   bar. Confirm that the companion remains idle on a vanilla server.
3. **Exercise transitions.** Add JVM tests for snapshot conversion, colour
   parsing, window clipping and mode precedence. Extend server GameTests for
   delivery selection, clear events and rider swaps. Keep both movement modes
   passing. Server tests cannot establish visual readability.
4. **Ride together.** Test D3 → A4 with vanilla and companion clients, then
   D2 toward Iron Town. Check the idle bystander, a turnaround, a missed A,
   dismount during brief mode, reconnect, reload and a large GUI scale.
   Record screenshots of departure, arrival and terminus for review.

Leave sign rendering, Web UI, route extensions and rail physics outside
this stage. The first review decisions are the two-JAR packaging, panel
size, Line 7 colour and brief-mode duration.

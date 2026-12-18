# MCRailPIDS · Design V2

**The passenger chooses a direction. The rails guide the cart onto the right-hand track. The first departure marker tells the server what to display.**

> Formerly I have said that the departure and arrival track must be outside the guiding rails, but I think the departure rails should also be outside the guiding rails, and the arrival rails should be inside the guiding rails.
>
> Or in one word, the departure and arrival track should be **after** the guiding rails. 

This is a design proposal for Minecraft Java Edition based on the [annotated first draft](design.md). The Fabric server mod is required. In the diagrams, A means arrival, D means departure and the suffix identifies the platform. Players can join with an unmodified client and use the railway without a resource pack. The optional client mod adds a graphical passenger information display (PIDS). The Minecraft version remains open.

> For the arrival of platform 3, A3, 3A, P3A, and AP3 are all acceptable, you can choose one of them.

> PIDS stands for Passenger Information Display System, but that's not a big problem. I use "mcrailpids" as the mod name because PID may be confusing because the Process ID is also PID, that's why I picked PIDS.

## 1. A ride on Line 7

At Redstone Hi-Tech Park, a passenger wants to go toward Fortress Portal. A sign facing the boarding area can give both directions in four lines. Orient the arrows to suit the station.

```text
   7 · Redstone
   Hi-Tech Park
< Iron Town
Fortress Portal >
```

> We do not write the termini on the signs, because we should update the termini on each sign of every station when we have extended the line. So we want to develop this mod. 
>
> But it will be better if we can re-render the signs for the users who installed our mod. For the players with pure vanilla client, I think maybe showing the last and the next station is enough. 

Check the sign width in game. A rider should be able to choose a destination from either track.

Mounting a cart, waiting on the unpowered rails and pressing the button produce **no PIDS**. Even if the passenger starts on the left-hand track, the existing points guide the cart onto the right-hand track for the chosen direction. The mod observes the result. It never changes rail power, switches, cart speed or stopping behavior.

> But it seems that our design is also friendly for the left-handed rails, so I think just saying "the correct rail" is OK.

| Rail crossed | What the passenger learns |
| --- | --- |
| Redstone Hi-Tech Park · D3 | Line 7 toward Fortress Portal. Zombified Piglin Farm is next. |
| Zombified Piglin Farm · A4 | Arrived at Zombified Piglin Farm, platform 4. Central Railway Station follows. |
| Zombified Piglin Farm · D4 | The route strip advances. Central Railway Station is now the highlighted stop. |
| Fortress Portal · A1, at the end of the journey | End of Line 7. There is no next stop. |

A passenger leaving Redstone in the opposite direction crosses **D2** and sees **Paper Factory** next, toward **Iron Town**. Neither trip depends on where the passenger sat down or which way they face.

## 2. Two screens for the same journey

The server computes the information once. The examples below assume a second line, Line 3, also serves the farm. With only the [Line 7 configuration](#4-network-data) the interchange row disappears.

### Departure

```text
+-----------------------------------+-----------------------------------------------------------------------+
| Line 7                            |                                             Terminus: Fortress Portal |
+-----------------------------------+-----------------------------------------------------------------------+
| Next station                      |     o--------------o>>>>>>>>>>>>>>O==============o==============o     |
| Zombified Piglin Farm             |   Paper         Redstone       Zombified       Central        Diamond |
| Interchange for [3]               |  Factory      Hi-Tech Park    Piglin Farm    Railway Station   Plain  |
+-----------------------------------+-----------------------------------------------------------------------+
```

> You can follow my handscript there about the middle line:
>
> ![alt text](line-style-handscript.png)
>
> If my handwriting is too ugly for you to distinguish, you can ask me. Sorry. 

Read the diagram from left to right in either direction of travel. Thin dashes mark completed segments, chevrons point along the current segment, the large circle marks the next stop and double lines mark future segments. The chevrons indicate direction only. The two boundary crossings give no measure of distance traveled.

Use [MTRD’s window rule](https://github.com/tech-cats/mtrd/blob/39801d88f69cc03720ec4f7bf8facabec8c06326/crates/mtrd/src/pids/model.rs#L21-L30). For a trip of length `n`, let `i` be the zero-based index of the next station in travel order. Show `w = min(5, n)` stops starting at `clamp(i - floor(w / 2), 0, n - w)`. This keeps the next stop near the middle and fills the strip at both ends. A narrow screen can use three stops instead.

### Arrival

```text
+-----------------------------------+----------------------------------------+
| Line 7                            |              Terminus: Fortress Portal |
+-----------------------------------+----------------------------------------+
| Arrived at                        | Platform 4                             |
| Zombified Piglin Farm             | Next station                           |
| Interchange for [3]               | Central Railway Station                |
+-----------------------------------+----------------------------------------+
```

Both screens give transfers **at the farm**. The arrival screen uses the platform from the crossed A marker. Its next station comes from the incoming trip, so a rider can decide whether to stay aboard. The following D confirms where the cart actually goes.

At Fortress Portal, keep the arrival name, platform and any interchanges. Replace the next-station field with **End of line**. A return trip starts only when the cart crosses a departure marker.

> Use a big "Terminus" instead of the "End of line".

### How each client sees it

**Unmodified client.** Try a brief, private [boss bar](https://minecraft.wiki/w/Commands/bossbar) for the heading and a single [action bar message](https://minecraft.wiki/w/Commands/title) for details. Keep the fill constant and remove the bar after a few seconds. Leave the middle of the screen clear. The pilot should test these strings at large GUI scales.

> I do not want to use the boss bar. How about showing it as a title or something above the hotbar? Can we display more than 1 lines of information above the hotbar?

| Event | Top of screen | Above the hotbar |
| --- | --- | --- |
| D | 7 → Fortress Portal | Next · Zombified Piglin Farm · Change for [3] |
| A | 7 → Fortress Portal · P4 | Zombified Piglin Farm · Change for [3] · Next Central Railway Station |
| Final A | 7 · End of line | Fortress Portal · P1 |

If the arrival message is too wide, keep the station and transfers on screen. A private `/pids` recap in chat gives the full details, including the following stop. On departure it also shows the strip as a compact text sequence. `/pids route` lists remaining stops. `/pids off` and `/pids on` control automatic messages.

**Companion client.** Draw the two panels as a picture in the [Fabric HUD](https://docs.fabricmc.net/develop/rendering/hud). Use local shapes, text and optional PNG artwork so the client can measure names, wrap them and scale the diagram. Sending a completed image for each ride would tie text size to the server's choice of resolution.

> But I do not like that HUD like MiniHUD. I think the HUD should be at the top-centre or bottom-centre (above the hotbar), and bigger than common HUD. BTW it seems that top-centre may be better because they will cover the sky rather than the ground, and the PIDS screen of the real metro are also above the passengers' eyes.

Offer three display settings. **Continuous** is the proposed default. It keeps the latest panel visible from the first D, through arrivals and station waits, until dismount. **Brief** shows each update for a few seconds. **Off** hides automatic displays. Changing modes while seated uses the latest valid state. A new rider never inherits a previous rider's screen.

Use [Fabric networking](https://docs.fabricmc.net/develop/networking) to send a snapshot only to a compatible client. Include the screen type, line labels, destination, featured station, transfers and either the visible stops with highlighted index or the arrival platform and following stop. A clear message removes stale information. Send updates on changes, with no per-frame traffic. Choose one display path per rider. An incompatible client gets vanilla messages, while a deliberate opt-out stays silent.

## 3. Where to mark the railway

Place the markers **outside the points at both ends**. This example assumes Fortress Portal lies to the east. The center box represents the existing station viewed from above.

```text
                west end                                      east end
toward Iron Town    ← D2 ──┌────────┬──────────────────────┬────────┐── A2 ←
                           │ points │ brakes and buttons   │ points │
toward Fortress     → A3 ──└────────┴──────────────────────┴────────┘── D3 →
```

> This should be updated according to my words above.
> 
> ```text
>                 west end                                    east end
> toward Iron Town    ← D2 ──┌────────┬────────────────────┬─← A2 ──┐───────
>                            │ points │ brakes and buttons │ points │
> toward Fortress     ───────└─ A3 →──┴────────────────────┴────────┘── D3 →
> ```
>
> This will lead to a PIDS for the arrival shown for a short time for the passengers who takes the incorrect track, but I think that's acceptable. 

For the eastbound ride, A3 is before the west points and D3 is beyond the east points. The opposite ride uses A2 and D2. Platform 3 on D3 identifies the **outgoing service** even when the cart started on the other track. The mod cannot reconstruct the boarding position from that crossing.

> Also update this

A through platform has exactly two marked rail coordinates, one **arrival** (`a`) and one **departure** (`d`). There is no marker in the stopping area. Arrival means crossing the station boundary, so the arrival panel can appear just before the brakes stop the cart.

> That's acceptable too, it was also the same for the real metro lines. 

### Termini

Each stop row has the form `[station, platform toward last station, platform toward first station]`. Only mark roles the line actually uses. Here Fortress Portal is the **last** row.

```text
Shared platform                          Separate platforms

outbound  ← D1 ───╲                       outbound  ← D1 ───────── P1 ──|
                   ├───── P1 ──|
inbound   → A1 ───╱                       inbound   → A2 ───────── P2 ──|
```

| Last row | Arrival from Mansion | Departure toward Mansion | Complete set of markers |
| --- | --- | --- | --- |
| `["fortress_portal", "1", "1"]` | P1 | P1 | A1, D1 on separate approach and exit rails |
| `["fortress_portal", "2", "1"]` | P2 | P1 | A2, D1 |
| `["fortress_portal", "1", "4"]` | P1 | P4 | A1, D4 as in the original sample |

> The A1 D4 situation is also common. A terminus for some line need not to be the terminus for another line. For example, Admiralty in MTR. It's the terminus for East Rail Line, South Island Line, but not the terminus for Tsuen Wan line and the Island line.

At the **first** row the roles reverse. `["iron_town", "1", "2"]` needs D1 toward Paper Factory and A2 from Paper Factory. The checker should accept all these layouts without asking for unused rails.

## 4. Network data

Store an editable JSON document with a format version, stable station IDs and ordered lines. The line key identifies the line, `short` fits interchange badges and `name` heads the panel. Derive any longer description from the endpoint names. Platform labels are strings, so `"A"`, `"3A"` and `"03"` keep their spelling.

```json
{
  "version": 1,
  "stations": {
    "iron_town": "Iron Town",
    "paper_factory": "Paper Factory",
    "redstone_hi_tech_park": "Redstone Hi-Tech Park",
    "zombified_piglin_farm": "Zombified Piglin Farm",
    "central_railway_station": "Central Railway Station",
    "diamond_plain": "Diamond Plain",
    "explosive_temple": "Explosive Temple",
    "cherry_island": "Cherry Island",
    "mansion": "Mansion",
    "fortress_portal": "Fortress Portal"
  },
  "lines": {
    "7": {
      "short": "7",
      "name": "Line 7",
      "stops": [
        ["iron_town", "1", "2"],
        ["paper_factory", "1", "2"],
        ["redstone_hi_tech_park", "3", "2"],
        ["zombified_piglin_farm", "4", "1"],
        ["central_railway_station", "7", "2"],
        ["diamond_plain", "1", "2"],
        ["explosive_temple", "2", "1"],
        ["cherry_island", "2", "1"],
        ["mansion", "4", "3"],
        ["fortress_portal", "1", "4"]
      ]
    }
  }
}
```

Compile each line into two lists. Walk the rows top to bottom using the first platform column, then bottom to top using the second. In each list, generate an A key for every stop with a predecessor and a D key for every stop with a successor. Each key is `(station ID, platform label, role)`.

For example, looking up `(redstone_hi_tech_park, "3", d)` yields Line 7 toward Fortress Portal and the expected arrival `(zombified_piglin_farm, "4", a)`. In the ten-stop sample each direction has nine departures and nine arrivals, giving **36 marker keys** in total.

> The last vanilla server has almost 300+ platforms. Do you think it worths SQLite? 

Derive transfers from the other lines calling at the featured station ID. A station ID groups platforms passengers can walk between. Exclude the current line and deduplicate by line ID. A second line can share a station and use its own platforms.

Reject duplicate IDs, empty labels, unknown stations, fewer than two stops and repeated stations within one line. If two journeys generate the same key, report both to the editor. The pilot needs one answer per key. A shared terminal platform works because A and D are different keys. Branches, loops, short turns and shared departures fall outside this model.

> Implementation priority: Common > Loops > Branches, short turn will never be implemented because there're no concept of service in Minecraft vanilla railway network.

## 5. Builder tools and storage

An authorized builder looks at an existing rail of any vanilla type and runs a server command. No client installation, anvil, placement listener or rail replacement is needed.

```text
/pids mark redstone_hi_tech_park 3 d
/pids mark zombified_piglin_farm 4 a
/pids inspect
/pids unmark
/pids check
```

Use separate platform and role arguments so `/pids mark example A d` works for platform A. Use D3 and A4 as compact labels in diagrams and confirmations. Resolve the target on the server. Confirm the dimension, coordinates, station, platform, role and journey. Repeating the same assignment is harmless. Reject a conflicting position or a second position for the same key and show the existing assignment.

Keep **one world-specific registry** keyed by dimension and block coordinates. Each entry stores the marker key and editor identity. Persist it with the world and keep an in-memory lookup for crossings. The editable network contains no coordinates. Renaming a station's display label leaves the registry intact.

| What happened | What the checker reports | What the server does |
| --- | --- | --- |
| A required key has no coordinate | Unmarked | Allow staged construction. |
| The chunk is unloaded | Unchecked | Keep the registration and leave the chunk unloaded. |
| The coordinate is loaded but the rail is gone | Missing rail | Keep the registration across restarts and suppress crossings there. |
| Any vanilla rail is restored at that coordinate | Active | Resume on the next genuine crossing, even if the rail type changed. |
| A builder explicitly unmarks the coordinate | Unmarked if still required | Delete the registration. Rebuilding cannot restore it. |

A coordinate can outlive the track's intended use. When rerouting a line, explicitly unmark the old position. Support `/pids inspect <dimension> <x> <y> <z>` and the equivalent `unmark` form so editors can manage even a missing rail.

### Web UI for privileged editors

The Web UI connects to the running server so it can inspect the world and update markers. Each editor signs in with an authorized identity. The server owns both stores and applies the same permission checks and validation to commands and web requests.

- **Network** lets editors rename stations, edit line labels, reorder stops and edit both platform columns. Label the columns with the endpoint names. Preview both directions and both PIDS panels before publishing.
- **Markers** lists station, platform, role, dimension, coordinates and status. **Inspect** shows the resolved trip and editor. **Unmark** asks for confirmation with the exact coordinate and key. **Check** runs the same audit as `/pids check`, including unmarked and unchecked positions. New coordinates are marked in game.
- **Publish** shows the changes and affected markers. Validate drafts before applying them. Block changes that would orphan registered keys until the editor resolves them. Allow missing registrations during construction. Reject stale edits, including an unmark if the coordinate has been reassigned since inspection. Keep the previous working revision on failure.

Start with a world-local registry file and a network JSON file. Use the same validation for an authorized `/pids reload` and web publishing. A revision identifies a particular set of edits independently of the JSON format version.

## 6. When to change the screen

Track the current rider and cart together in memory. The layout assumes one-way running at each marked coordinate. A cart pushed backward across D could trigger a false departure. Test that case before adding any direction setting for builders. A marker counts when the occupied cart enters its rail along the track. Process crossed rails in travel order, including several in one tick. Test bends, slopes and adjacent tracks against the chosen Minecraft version. Never infer a crossing from proximity to the player.

| Current state | Event | Result |
| --- | --- | --- |
| No journey | Mount, button press or A alone | Stay silent. |
| Any | Valid D | Resolve the journey from D alone. Show departure and remember the expected A. |
| Traveling | Expected A | Show arrival, including the following station or end of line. |
| Arrived | Still seated | Keep the arrival state. A new D starts the next segment, even after a turnaround. |
| Traveling or arrived | Unexpected A | Clear the prediction. Show only the confirmed station and platform, then wait for D. |
| Any | Dismount, disconnect, cart or dimension change, or invalidated journey | Clear rider state and remove the display. |

> Well, I think this is better than my former suggestion, just keep this. 

Suppress duplicate updates from dwelling or bouncing over one marker. A missed A cannot prevent the next D from resolving a fresh journey. If a marker is missing, there is no reliable crossing time to infer. A continuous panel may remain on the last confirmed event until another marker or dismount. Clear affected journeys when the network changes underneath them.

## 7. Line 7 playtest

1. **Choose a direction.** Launch toward Fortress Portal from each starting track at Redstone. Both runs should first announce the farm at D3. Repeat toward Iron Town and expect Paper Factory at D2. Check that waiting or a button press that fails to move the cart produces no announcement.
2. **Ride through the farm.** Compare an unmodified client and the companion. Check the departure strip, A4 arrival, Central Railway Station as the following stop and the update at D4. Test with and without a Line 3 interchange. Only the rider sees the announcement.
3. **Change display settings.** Wait on the brakes with continuous mode, switch to brief and off, then dismount. A new passenger should see nothing until D.
4. **Turn back.** Try the shared and separate terminal examples. Verify end of line at A, no automatic return prediction and the correct reverse journey at D.
5. **Repair a rail.** Break a marked rail, restart, inspect its missing status and restore a different rail type. Ride across it. Then unmark via the Web UI, rebuild and confirm the marker stays gone.
6. **Audit a partial build.** Compare command and web checks with unloaded chunks. Reject a conflicting assignment and a stale web edit. Verify that an invalid draft leaves the working line usable.

The smallest useful trial needs just Redstone D3 and the farm's A4. Those two rails exercise both screens without requiring all 36 registrations.

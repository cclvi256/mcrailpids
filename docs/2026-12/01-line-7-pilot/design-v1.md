# MCRailPIDS · A pilot for Line 7

Brainstorming proposal. No Minecraft version or deployment model has been selected.

> Considering you have never used `>` in your document, so I used that style for my comments. 

## What a passenger needs

The three signs answer two different questions. **Before boarding**, is this the right track? **After departure**, where do I get off? A display triggered on departure comes too late to solve the first problem.

Keep one ordinary sign visible from the boarding position on each side. Try this on the Fortress Portal side, checking the actual text width in game.

```text
Line 7  |  P3
Redstone
Hi-Tech Park
> Fortress Portal
```

Let the mod handle the next stop and transfers. Keep the unpowered braking rails, button and track switches exactly as the builders arranged them. A broken configuration should cost passengers an announcement, never a ride.

> About the "vanilla" or "vanilla-like"
>
> This mod must be installed on the server, but optionally on the client. We can use some other method to simulate the PIDS in vanilla client, for example setting a title or a block just like Jade. For the clients which has installed our client mod, we can render pictures (PNG/JPG/SVG, they are all OK) of the PIDS for them.

### Decide where the mod can run

| Installation | What the pilot could do |
| --- | --- |
| Fabric server, unmodified Java clients | Recommended if the owner accepts Fabric. Register markers once for everyone and send private action bar messages to riders. No required pack or client install. |
| Same server plus optional Fabric clients | Add the graphical strip. Send a small trip snapshot only to clients that advertise support. Everyone else keeps the action bar. |
| Server stays on the vanilla jar | A client mod can match the rider's movements against a downloaded coordinate file and draw the strip. An editor can record existing rails locally and share the file. No central Fabric placement listener or server-enforced editing permissions in this setup. |

> I am the owner of the server. So there's no need to worry about the opinion of the server's owner. 

The [vanilla action bar](https://minecraft.wiki/w/Commands/title) gives us a line above the hotbar. For the full layout with independently positioned text and graphics, use [Fabric HUD rendering](https://docs.fabricmc.net/develop/rendering/hud) and [client/server networking](https://docs.fabricmc.net/develop/networking). A resource pack is another possible experiment if players accept one. I'd test readability at different GUI scales before investing in custom glyphs.

## Ride from Redstone Hi-Tech Park

On boarding in the marked stopping area, briefly show the station and destination. On leaving, show the next stop. On entering the next station, show its name and any transfer. Examples below assume Line 3 also calls at the farm.

> The stopping area will not be marked. There will be only 2 rails named at a same platform. station_id.platform_num.departure_or_arrival. So there's no need and no possibility to detect that the user is on the metro rail or display a PIDS for the user when they has not departed from the platform. 
>
> Considering the passengers may take the wrong platform, so I have added a common rail to correct the direction. So the named rails will be outside the direction correcting rails.

```text
Board       7 > Fortress Portal  |  Redstone Hi-Tech Park · P3
Depart      7 > Fortress Portal  |  Next  Zombified Piglin Farm
Arrive      Zombified Piglin Farm · P4  |  Change for 3
End         Fortress Portal  |  End of Line 7
```

> So the "Board" info will not be displayed baesd on my comment above. 

Send once per transition. Avoid constantly overwriting other action bar messages. Provide /pids for a private recap, /pids route for the remaining stops in chat and /pids off for opt-out. On small screens prioritize the next station. Put additional transfers and long labels in the recap.

The optional HUD can show more while the cart is between stations.

```text
  7   Line 7                                        To Fortress Portal
  Next   Zombified Piglin Farm                         Change for [3]

     o--------------o==============O--------------o--------------o
   Paper         Redstone       Zombified       Central        Diamond
  Factory      Hi-Tech Park    Piglin Farm    Railway Stn       Plain
```

> According to the supplements above, rendering like this for the passengers who has not installed our client mod is OK, but for the passengers who has installed our client mod, we can render a picture for them. 
>
> BTW, I think this style will be better:
>
>     o--------------o>>>>>>>>>>>>>>O==============o==============o

Here the double line marks the current segment and the large circle marks the next stop. Dim past stops and keep the shape distinction for color-blind riders. Allow two-line labels. Reduce to three stops if necessary.

Borrow the window calculation from MTRD's PIDS model (sibling repository, branch `dev`, commit `3980`, file `crates/mtrd/src/pids/model.rs`). Order the stops in the direction of travel. For zero-based next index i and n stops, start at clamp(i − 2, 0, max(0, n − 5)) and show up to five. That keeps Central Railway Station in the diagram. The sketch accidentally skips it. Derive every label from the same ordered list.

## How to instrument the existing railway

First walk both directions with the builder. Mark the actual braking zone and find the last rail unique to each outgoing direction. The overhead screenshot obscures the points, so this diagram describes the desired behavior, not a surveyed track plan.

```text
travel --->   [arrival]    [brake / board / button]    [departure]    ---> merge
                 A                   S                      D
```

- A identifies entry. Say “Arriving” if the cart is still moving. A crossing alone doesn't prove a stop.
- S is an optional boarding area. Start with one marked stopping rail if carts reliably come to rest there. Allow several rails to share that role if needed. A new rider often never crossed A.
- D identifies the outgoing trip, even for a rider with no prior state. Put it beyond the furthest normal stopping point, while the platform is still identifiable. A button press can launch an empty cart or fail to move a cart. Observe the cart itself.
- For a quick trial, D alone gives next-stop announcements. Add A for arrivals and S for boarding. An endpoint needs only the roles used there.

> Yes, I agree. D itself is already enough to identify the next station. But I want to add another PIDS, which is almost the same as the former "next station" PIDS. 
>
> ```
> +------------------------------------+-----------------------------+
> |               Line 7               |   Terminus: xxx             |
> +------------------------------------+-----------------------------+
> |                                    |                             |
> | Arrived at: Zombied Piglin Farm    |        Platform N           |
> | Interchange for: [3]               |       Next Station: xxx     |
> |                                    |                             |
> +------------------------------------+-----------------------------+
> ```

**Arrival and departure are roles.** The direction of travel is a separate fact. On a one-way platform the station and platform usually resolve the route. On a shared platform, put D on each distinct exit after the split, or record an expected crossing direction on a straight rail. If two routes still match, show only confirmed station information. Don't guess from the player's view or the closest track.

### Register rails without rebuilding the station

Make the primary editor operation “look at an existing rail and mark it”. It avoids breaking a powered rail, disturbing a switch or spending XP. Example commands for authorized builders follow.

> Well, I think this method is even better than mine. It will not cost any experience of the railway builders.
>
> The name can also be simplified, for example, we can use D3 for departure of platform 3, and A2 for arrival of platform 2.
>
> Or just reduce the command to `/pids mark redstone_hi_tech_park 3 d` is also nice.
>
> We can also mark the coordinate only so that the station data will not be corrupted if the rail was broken by someone accidentally.

```text
/pids mark redstone_hi_tech_park 3 departure
/pids inspect
/pids unmark
/pids check
```

> The external UI should also support the inspect, unmark, and check operation.

Resolve the targeted rail on the server. Confirm its dimension, coordinates, role and resolved trip to the editor. Reject conflicting assignments until explicitly replaced. Let inspect work on a stored position even if the rail has gone missing.

Named rails are a useful second input for new construction. Accept `redstone_hi_tech_park.3.departure` on any vanilla rail type. Use the same registration logic. Capture the held item's custom name before consumption, then commit only after successful placement at the actual resulting position. A use attempt can be cancelled or target a neighboring block. Check the target version's [Fabric event hooks](https://docs.fabricmc.net/develop/events) before choosing a mixin. Test off-hand, last item, creative mode and denied placement. A name grants no privileges.

> Considering there's no need to add any mods to use command supported only by the server, so I think use the /pids command is better.

Use one spelling, `redstone_hi_tech_park`. Flag `redstone_high_tech_park` as unknown and suggest the existing ID. Never silently create another station.

> Well, that's my typo, I'm sorry for that.

### Runtime rules

1. Track occupied carts and look up traversed rail positions by dimension and block coordinates. Process crossings in travel order, including multiple rails in one tick. Prototype against actual minecart movement in the chosen version. A straight line between tick positions can cut across a bend onto the wrong track.
2. On mounting, check S immediately. On A, resolve the station and check the expected stop. On D, resolve a unique outgoing trip and compute the next stop. A valid D can recover from a missing A or a mid-route login.
3. Trigger on entry, ignore dwelling and suppress repeated announcements from small rebounds. Reject reverse crossings when direction is known. If the cart reverses unexpectedly, clear the prediction until a reliable marker resolves it again.
4. At the last arrival announce the terminus and end the trip. Never wrap automatically. Clear rider state on dismount, disconnect, dimension change or cart replacement. Invalidate predictions on a network revision change. Keep trip state in memory.
5. If an unexpected station is reached, prefer its actual name and drop the stale prediction. A cart without a known trip stays quiet between stations. Never force-load chunks to find a route.

## One editable network and one world marker registry

Start with a versioned JSON document for names and stop order. A future browser editor can read and write the same structure. The compact two-column notation is pleasant for bulk entry and could be an import format. The example uses strings for platforms so a future “3A” works. Each row means station, platform toward the last station, platform toward the first.

```jsonc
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
      "full": "Line 7 · Iron Town – Fortress Portal",   // I think this may be useless.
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

> It seems that JSON supports arrays with different type. But I don't know if using strings for platform is correct, maybe one day I will use Platform A, or anything, well. Just keep using string. 

Generate two ordered trips per line. Reverse the rows and select the second platform column for the return. Derive the destination from the final stop, independent of the full label. Derive transfers from other lines sharing the station ID. The example data alone therefore shows no transfer to Line 3. Assume platforms sharing an ID are walkably connected within that station.

At terminals confirm which platform receives a cart and which sends it back. A single physical turnaround platform can appear in both columns. Only the outbound trip has a next stop there. For the pilot, reject repeated stations within a line, fewer than two stops, missing references, duplicate IDs and empty labels. Report ambiguous departures and missing markers separately so a partially surveyed line can still be tested. No branches, loops, skip stops or timetable.

> At termini, it may be like: `["fortress_portal", "1", "1"]` when it is like:
>
> ```
> -----------------------<--
>                           \          Platform 1
> ----------------------->--------------------------------| Platform End
> ```
>
> So a station can have only 1 platform, with both departure and arrival
>
> But it also can be:
> 
> ```
> ---------------------------<----------------------------| Platform End
>                                    Platform 1
>                                    Platform 2
> --------------------------->----------------------------| Platform End
> ```
>
> In this case, Platform 1 has no arrival, and Platform 2 has no departure.

Store physical markers with the world, keyed by dimension and position. Each record holds station ID, platform, role, optional crossing direction and editor UUID. Keep a lookup table in memory. Start with world saved data or a small atomically replaced file backed up with the world. SQLite becomes attractive if concurrent edits or searchable history justify it.

Remove registrations on observed rail removal, including loss of support. Keep them across power and shape changes. Recheck loaded positions on use and during audits. Mark unloaded positions as unchecked. An unobserved removal followed by an identical replacement cannot be detected from the final block alone. Give builders a way to audit after world edits or restores.

## Editing without a public admin service

First ship validation and an authorized /pids reload. Validate a candidate completely before swapping it in. Keep the previous network on failure and report the specific line, row and station involved. Warn about orphaned markers before changing IDs.

For privileged users without filesystem access, my first Web UI would be a static editor with file import, station names, line labels, sortable stop rows, two direction previews and JSON export. An operator still has to publish that file. If builders need independent publishing, a useful intermediate option is permission-checked in-game rename commands.

For direct web publishing, give approved editors a separate authenticated service with read, draft, validate and publish operations. Show the diff and affected markers. Reject stale revisions, record who published each change and keep a rollback copy. Have the server validate and apply the revision on its own thread. Keep physical marking in game. Avoid two processes writing the same world file.

## The first playtest

Use Paper Factory → Redstone Hi-Tech Park → Zombified Piglin Farm on the real track with the full Line 7 configuration. Register both Redstone exits first. Ride with an unmodified client if using the server option.

| Test | Expected result |
| --- | --- |
| Board at Redstone P3 and press the button | One departure message for the farm, bound for Fortress Portal |
| Board at Redstone P2 | Paper Factory next, bound for Iron Town |
| Sit on the brake, turn the camera, press the button with no movement | No departure |
| Ride past the opposite track's markers | No wrong-direction message |
| Reach the farm on P4 | Correct arrival, no invented transfer |
| Remove a marker, restart, then place an ordinary rail | Removed marker stays gone, other markers survive |
| Load an unknown station ID | Diagnostic and previous working network retained |
| Reach Fortress Portal, then turn back | No phantom next stop until a return departure is identified |

> If the passenger has installed our client mod, maybe we should show a constant PIDS screen for them until they unmount from the minecart. This feature should be switchable. 

Ask a new rider to choose the right track without help, then ask where they will change trains. If the first task fails, improve the platform sign. If the second fails, improve the ride display. That separates the two problems before investing in a custom HUD or a live editor.

> I think there's no need to ask them choose the correct track, just choose the correct direction is enough. I have already shown our method to correct the passengers into the right (the opposite of the left, not the opposite of the wrong) track.

---

I wrote a [design and brainstorming document](docs/design.md), including the architecture, configuration format, passenger display, Web UI and a proposed Line 7 playtest.

I like the idea of making the existing railway smarter while preserving its vanilla mechanics. I would make a few changes to your proposal.

### 1. Keep one sign per platform

Passengers need to know which direction they're boarding **before** they depart. The PIDS can take care of everything else.

```text
    Line 7 | P3
     Redstone
   Hi-Tech Park
 > Fortress Portal
```

### 2. Allow marking existing rails

Named rails are intuitive, but replacing existing rails could be inconvenient for railway builders.

I'd support both named rails and commands targeting an existing rail.

```mcfunction
/pids mark redstone_hi_tech_park 3 departure
/pids inspect
/pids unmark
```

### 3. Consider three marker roles

```text
Travel direction ────────────────────────────►

  [Arrival]       [Stopping area]     [Departure]
                      Button
```

The middle marker solves an interesting problem. A passenger boarding a stationary minecart has never crossed the arrival marker, but deserves to know where they're going.

### 4. Make the graphical HUD optional

This is probably the most important architectural decision.

| Installation | Passenger experience |
|---|---|
| Vanilla client + Fabric server | Action bar announcements |
| Fabric client + Fabric server | Full graphical PIDS |
| Fabric client + vanilla server | Graphical PIDS using locally configured coordinates |

My preference is a **server-side Fabric mod with an optional client companion**. Everyone benefits, and nobody is required to install anything to ride.

### 5. Keep the data model simple

Two directional platform columns are sufficient for your network. Destinations, next stations and interchange information can all be derived automatically.

I'd start with JSON configuration and world-specific marker storage, then introduce a Web UI once the railway model is stable.

---

One question will substantially influence the architecture. **When you say vanilla server, do you mean a strictly vanilla server executable, or a Fabric server that preserves vanilla gameplay and accepts unmodified clients?**

> Of course, the latter. 

The document considers both possibilities. No implementation has been started.

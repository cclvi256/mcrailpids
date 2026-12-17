# MCRailPIDS · Stage 1 implementation plan

[Annotated Design V2](design-v2.md) is ready for a **Fabric server pilot with unmodified clients**. The first playable journey is Redstone Hi-Tech Park D3 → Zombified Piglin Farm A4. Two marked rails and the full Line 7 data are enough to test departure, arrival and the following stop. No resource pack, client mod or changes to rail physics are needed.

## 1. Set up the project

Target **Minecraft Java Edition 26.3** and JDK 25. When implementation starts, select the latest stable compatible Loader, Fabric API, Loom and Fabric Language Kotlin releases and pin the tested versions. Use Gradle Kotlin DSL. Check [Fabric's version selector](https://fabricmc.net/develop/), [26.3 development notes](https://fabricmc.net/2026/09/15/263.html) and [mod metadata](https://docs.fabricmc.net/develop/loader/fabric-mod-json).

Start with one mod project. Keep the network and journey logic in Kotlin with no Minecraft imports so ordinary JVM tests can exercise it. Use [Fabric Language Kotlin](https://github.com/FabricMC/fabric-language-kotlin) for the entrypoint. Write commands, storage, event handling and presentation in Kotlin too. Use Java only where a hook requires it, such as a Mixin that delegates to Kotlin.

## 2. Verify rail crossings before building the rest

On a 26.3 test server, trace the ordered rail coordinates traversed by an occupied minecart. Check the available events against the movement code. If they miss intermediate rails, instrument the movement step with a small read-only hook. Never guess from player position or draw a straight line between tick endpoints.

Place both markers **after the relevant points in the direction of travel**.

```text
travel → entry points → A (inside) → brakes and button → exit points → D (outside) →
```

Test both starting tracks, bends, slopes, adjacent rails, dwelling, rebounds and multiple crossings in one tick. Record what happens when pushed backwards across D. The pilot assumes one-way running at each marker. If ordinary station movements cause false departures, resolve that before expanding the pilot.

## 3. Compile Line 7 and test rider state

- Load the [V2 JSON example](design-v2.md#4-network-data). Keep platform labels as strings. Validate IDs, references, labels and stop order. Reject ambiguous marker keys with both conflicting routes in the diagnostic.
- Compile both directions and assert **36 distinct keys**. Derive destinations and transfers by station ID. Test shared and separate terminal platforms. A station can be a terminus on one line and a through stop on another.
- Follow the [V2 transition table](design-v2.md#6-when-to-change-the-screen). Before the first D, even an A crossed on the opposite track stays silent. D always establishes the outgoing journey. Expected A shows the arrival. Unexpected A during a journey shows only the confirmed station and platform. Suppress duplicate crossings and clear stale state on rider, cart, dimension or relevant network changes.
- Produce a display snapshot independent of the delivery method. Include the following stop or **Terminus** at arrival. Never predict a return trip until another D.

## 4. Register existing rails and reload safely

Use editable network JSON and a separate world-local marker file with atomic replacement. Even 300 through platforms would need only about 600 registrations. Index by dimension and block position for crossings and by marker key for conflict checks. Disk access belongs on load and edit paths. Reconsider SQLite if concurrent edits or searchable history become requirements.

Implement permission-checked `/pids mark`, `inspect`, `unmark`, `check` and `reload`. Resolve targets on the server. Support explicit coordinates for inspect and unmark. Keep missing rails registered across restarts, reactivate them when repaired and leave unloaded chunks unchecked. Reject conflicting assignments and reloads that orphan registrations. Allow incomplete marking. A failed reload keeps the working network.

## 5. Deliver private announcements

Use one brief [action bar](https://minecraft.wiki/w/Action_bar) line above the hotbar per transition. [Title and subtitle](https://minecraft.wiki/w/Commands/title) occupy the centre of the screen. Skip boss bars. Prioritise the featured station and test long names at large GUI scales.

| Crossing | Example for the rider |
| --- | --- |
| Redstone D3 | 7 · Next Zombified Piglin Farm |
| Farm A4 | Zombified Piglin Farm · P4 |
| Fortress Portal A1 | Fortress Portal · P1 · Terminus |

Use private `/pids` chat for full details, including destination, transfers and following stop. Add `/pids route` for remaining stops and `/pids off` and `/pids on` for automatic announcements.

## Pilot acceptance

1. Join with an unmodified 26.3 client. With only D3 and A4 marked, launch toward Fortress Portal from either track. Waiting and an unsuccessful button press stay silent. Only the rider receives one departure and one arrival. The recap at A4 names Central Railway Station next.
2. Add Redstone D2 and verify Paper Factory toward Iron Town. Test a missed A, a turnaround and a rider swap. No passenger inherits the previous passenger's journey.
3. Break, restart, repair with a different rail type, then explicitly unmark and rebuild. Only the repair restores announcements. Check a partial build with unloaded chunks and verify that an invalid reload leaves the ride usable.

## Later stages

Build the optional large top-centre display from the same snapshots. Follow the [sketch](line-style-handscript.png) with grey completed segments, moving chevrons, a highlighted next stop and future segments in the line colour. Add a line colour field when implementing the display. Keep continuous, brief and off modes. Leave ordinary signs free of fixed termini and consider client-side sign rendering separately.

Add the privileged Web UI after command validation and storage are stable. Extend ordinary lines to loops before branches. Short turns are out of scope.

# Working on MCRailPIDS

## Collaboration and Git

- Make commands easy to review before requesting approval. Put each command on
  its own line, split long argument lists across indented lines, and explain
  what the command will change. Keep unrelated operations separate.
- Work on the user's current feature branch. Check `git status -sb` first and
  preserve unrelated changes. The usual integration branch is `dev`.
- Commit incrementally in atomic, reviewable units. Use Conventional Commits
  with concise imperative subjects, for example
  `fix: suppress duplicate departures after a rebound`. Include regression
  tests with the behavior they cover.
- Ask before rewriting published history unless the user has already
  requested that rewrite.
- Prefer `gh` for GitHub issues and pull requests. When asked to open a PR,
  check the base and existing PRs, link the issue, and distinguish automated
  results from pending playtests. Keep acceptance issues open while required
  live checks remain.

## Design documents

- Keep local Q&A and reading notes in the topic's ignored `drafts/`
  directory. Never stage them. Use PR comments for actionable review
  findings. Keep versioned design proposals in the topic directory itself.
- Create each new topic under `docs/YYYY-MM/NN-short-name/`. Use the year
  and month when the topic starts, the next available two-digit sequence
  within that month (starting at `01`), and a lowercase hyphenated name.
  For example, `docs/2026-12/02-client-mod/` follows
  `docs/2026-12/01-line-7-pilot/`.
- Name every design draft `design-vN.md`, starting with `design-v1.md`.
  Never use an unversioned `design.md`. Keep revisions in the same topic
  directory. Preserve earlier drafts and the user's inline annotations
  when writing the next version.
- Keep implementation plans separate from design revisions. For example,
  `stage-1.md` can implement `design-v2.md`. Link to the exact draft and
  check relative links to documents and assets after moves or renames.
- When drafting the next stage while the current PR is under review,
  leave the new draft unstaged and uncommitted for review. Once the PR
  merges, commit the agreed documents and referenced assets together on
  the new feature branch before the implementation commits.

## Toolchain and code

- Use `mise.toml` for Java (currently Eclipse Temurin 25) and the checked-in
  Gradle wrapper. Use Kotlin DSL for build configuration. Run `mise install`
  if the configured toolchain is missing.
- Keep tested versions pinned in [build.gradle.kts](build.gradle.kts). When
  upgrading Minecraft or Fabric, verify compatibility across Loader, Fabric
  API, Loom and Fabric Language Kotlin. Check [mod metadata](src/main/resources/fabric.mod.json)
  and recheck Mixin targets against the actual game code.
- Use `cc.cclvi.mcrailpids` as the base package across production and test
  sources. Keep entrypoint and Mixin metadata aligned with package names.
- Prefer Kotlin for the entrypoint, events, commands, storage, presentation
  and domain logic. Reserve Java for hooks that require it. Keep Mixins small
  and delegate decisions to Kotlin.
- Keep network compilation and journey transitions independent of Minecraft
  so ordinary JVM tests can exercise them. Derive a display snapshot once
  and keep message formatting separate from state transitions.

## Line 7 pilot

Read the [Stage 1 plan](docs/2026-12/01-line-7-pilot/stage-1.md) for scope
and the [annotated design](docs/2026-12/01-line-7-pilot/design-v2.md) for the
network format and transition table. Where earlier proposals differ, follow
the stage plan and the user's corrections.

- Support unmodified clients on a Minecraft Java 26.3 dedicated Fabric server.
  Keep automatic announcements private to the rider and use the action bar.
- Observe actual occupied-cart rail entries in travel order, including multiple
  steps per tick. Never infer crossings from the rider's position or interpolate
  tick endpoints. Leave rail power, switches and cart physics unchanged.
- Place A inside the station after entry points and D outside after exit points.
  Markers assume one-way travel. A backwards crossing of D can trigger a false
  departure.
- Stay silent until D establishes the journey. An unexpected A during a trip
  confirms only station and platform. Suppress rebounds and clear stale state
  when the rider, cart, dimension or network changes.
- Preserve string platform labels and stable station IDs. The bundled
  [Line 7 network](src/main/resources/line-7.json) compiles to 36 marker keys.
- Keep editable network JSON separate from world-local marker registrations.
  Use in-memory indexes on crossings, atomic file replacement on edits and
  validation before reload. Never load chunks for an audit. Preserve missing
  rails until explicit unmarking. Check builder permissions and targets on
  the server.

## Verification

Put ordinary JVM tests in `src/test` and Fabric integration tests that need
a Minecraft world in `src/gametest`. Keep test-only Mixins in the GameTest
source set and out of the shipped mod.

Run focused JVM tests while iterating. For movement changes, run both clean
builds sequentially. The second enables experimental minecart movement in
the GameTest world. Each clean build removes the previous test world.

```sh
mise exec -- ./gradlew test
mise exec -- ./gradlew clean build
mise exec -- ./gradlew clean build -PfastCarts=true
```

For interactive testing, use `mise exec -- ./gradlew runServer` and join
with a vanilla client. The development world lives under `run/`, separate
from the disposable GameTest world under `build/`.

Follow the [README playtest](README.md#mark-a-pilot-journey) for real-world
acceptance. The baseline ride is Redstone D3 → Zombified Piglin Farm A4,
with Central Railway Station next. Report which movement modes and live
client checks actually ran.

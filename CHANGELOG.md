# Changelog

## Unreleased

### Phase 0: setup
- Design review applied to `docs/DESIGN.md` and `CLAUDE.md`: a new *Review decisions* section, the missing roadmap phases, and a Phase 0 task list.
- Project skeleton for Minecraft 26.3 on Fabric (Loader 0.20.1, Fabric API 0.170.0+26.3, Loom 1.20.2, Gradle 9.9.4, Java 25), with split client and common sources and mod ID `almanac`. Loads on a dedicated server.
- Config file `config/almanac.json`: a preset plus a `preset`/`on`/`off` switch per feature. Bad values are repaired with a clear log message; a broken file falls back to defaults and is left in place to fix. Features added in later versions are added to older files automatically.
- Optional tick-time logger (`debug.tick_logger`): logs average and worst server tick times and counts spikes.
- Unit tests with JUnit.
- `docs/API_NOTES.md`: verified 26.3 APIs for clocks, timelines, environment attributes, biome temperature, weather, attachments, events, commands, colours, F3 and GameTest.
- GitHub Actions build: every push builds and tests the mod and offers the jar as a download.
- GameTests: server GameTests run as part of `./gradlew build`, and client GameTests (with screenshots) run with `./gradlew runClientGameTest`, or `tools/client-tests-headless.sh` on a machine without a screen. The build accepts the Minecraft EULA for test runs.

### Phase 1: seasons you can see
- Calendar: Almanac keeps its own day counter. One day passes per overworld day rollover; sleeping or skipping time forward counts as one day, and setting the time backward never changes the date. Year, season, early/mid/late sub-season and day are saved with the world and synced to clients. Covered by GameTests on the server and the client. Season length is configurable (`calendar.daysPerSeason` in the config file, default 28, 3 to 120); changing it keeps the current season and how far through it you are.
- `/almanac date` shows the date; operators can use `/almanac date set <season> [day]` and `/almanac date add <days>`. Seasons stop advancing when `calendar.advance_seasons` is off.

# Unrestricted

A [Weave](https://github.com/Weave-MC/Weave-Loader) mod for Lunar Client (Minecraft 1.8.9) that removes a handful of client-side restrictions:

- **Mod blacklist** — ignores server-pushed mod-blacklist enforcement
- **Polling rate** — disables Lunar's high-poll-rate detection thread
- **Texture packs** — bypasses the `assets/lunar/` resource lock so custom packs touching Lunar's namespace are accepted
- **Staff mods** — force-enables the client's staff-mod gate (currently: Xray)
- **Reach display** — removes the `Math.min(reach, distance)` clamp so the HUD reports true hit distance instead of capping at your interaction range

> **Credit:** This is a port of the original [unrestricted](https://github.com/Youded-byte/unrestricted) by **Youded**. All five behaviors and the bytecode-transform approach are theirs — this fork only updates the build to the current Weave Loader schema and refits the heuristics to match the May 2026 Lunar Client. Full credit and thanks for the original work.

---

## Why this fork exists

The original mod was written against Weave Loader `0.2.4` and a much older Lunar Client build. Two things happened in the interim:

1. **Weave Loader 1.1.0** changed its mod-loading schema. The old `Hook` API with no-arg constructors (which transformed every class) was replaced by `net.weavemc.api.Hook` requiring explicit target class names. Mod metadata moved out of `weave.mod.json` and into the Gradle build script.
2. **Lunar Client refactored** several of the classes the original mod targeted. The reach display had its hardcoded `3.0D` constant replaced with a runtime read from Mojang's `bridge$entityInteractionRange()`. The staff-mod system was rebuilt around per-player gates with new obfuscated names.

This port addresses both — it builds against current Weave, and the bytecode heuristics work against the current Lunar build.

---

## Build

Requires JDK 8 (toolchain target) and JDK 17+ (to run Gradle itself; the Gradle wrapper picks one up automatically). Tested with Eclipse Temurin 8 and 21.

```bash
./gradlew build
```

Output: `build/libs/unrestricted-1.0.0.jar`. Drop it into `%USERPROFILE%\.weave\mods\` (Windows) or `~/.weave/mods/` (macOS / Linux), then launch Lunar through Weave.

---

## Stability and limitations

This mod is **fragile by design** — the same fragility as the original. Lunar Client's classes are obfuscated, so the only way to identify them is by markers in their bytecode (string constants and structural shapes). When Lunar changes those markers, the affected hook stops matching and silently does nothing. The structural matchers used for the staff and reach hooks survive obfuscated-name rotation, but a sufficiently large refactor on Lunar's side will still break them.

Specifically known to be brittle:

- **Mod blacklist, polling rate, texture pack** rely on exact LDC string matches. Lunar i18n'ing or rephrasing any of those strings would break the corresponding hook.
- **Staff** relies on the `"Xray"` LDC plus the field/getter/setter shape. If Lunar renames the staff-mod identifier or restructures the gate, the structural fallback may still match — but it depends on exactly how the refactor lands.
- **Reach** relies on `LDC "REACH_DISPLAY"` and `LDC "#.##"` plus a recognisable `Math.min` clamp pattern. Removal of the clamp on Lunar's side, or a switch from `Math.min` to manual comparison, would break it.

There is no automated fallback when a hook stops matching. The intended workflow when something stops working is: read the Weave log to see which hooks fired, identify the one that didn't, disassemble the relevant Lunar class, and update the heuristic. The repo at [Youded-byte/unrestricted](https://github.com/Youded-byte/unrestricted) and the conversation history of this port are useful references for that process.

---

## License and attribution

Original mod © Youded — see [Youded-byte/unrestricted](https://github.com/Youded-byte/unrestricted) for the upstream license. This port retains the same intent and credits the original author for the design and implementation of the underlying transforms.

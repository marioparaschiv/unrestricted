# Unrestricted

A [Weave](https://github.com/Weave-MC/Weave-Loader) mod for Lunar Client (Minecraft 1.8.9) that disables a handful of client-side restrictions through ASM bytecode transforms.

> **Credit.** This is a port of the original [unrestricted](https://github.com/Youded-byte/unrestricted) by **Youded**. The five behaviors and the bytecode-transform approach are theirs. This fork only updates the build to the current Weave Loader schema and refits the heuristics to match the May 2026 Lunar Client. Full credit and thanks for the original work.

## What it does

| Hook | Effect |
| --- | --- |
| Mod blacklist | Drops server-pushed mod-blacklist enforcement |
| Polling rate | Disables Lunar's high-poll-rate detection thread |
| Texture packs | Bypasses the `assets/lunar/` resource lock so custom packs touching Lunar's namespace are accepted |
| Staff mods | Force-enables the client's staff-mod gate (currently scoped to Xray) |
| Reach display | Removes the `Math.min(reach, distance)` clamp so the HUD reports actual hit distance |

Each hook is implemented as a self-contained matcher in `UnrestrictedTransformer`. If a matcher fails to identify its target class, that hook silently does nothing and the others keep working.

## Why this fork exists

The original was written against Weave Loader `0.2.4` and a much older Lunar build. Two things shifted in the interim:

1. **Weave Loader 1.1.0** reworked its mod-loading schema. The old `Hook` API with no-arg constructors (which transformed every class) was replaced by `net.weavemc.api.Hook` requiring explicit target class names, and mod metadata moved out of `weave.mod.json` into the Gradle build script.
2. **Lunar Client refactored** several of the targeted classes. The reach display swapped its hardcoded `3.0D` constant for a runtime read from Mojang's `bridge$entityInteractionRange()`, and the staff-mod system was rebuilt around per-player gates with new obfuscated names.

This port addresses both. It builds against current Weave, and the bytecode heuristics work against the current Lunar build.

## Build

Requires JDK 8 as the toolchain target. Gradle itself needs JDK 17 or newer to run, which the Gradle wrapper resolves automatically through the Foojay toolchain plugin. Tested with Eclipse Temurin 8 and 21.

```bash
./gradlew build
```

Output: `build/libs/unrestricted-1.0.0.jar`. Drop it into your Weave mods directory and launch Lunar through Weave.

| OS | Path |
| --- | --- |
| Windows | `%USERPROFILE%\.weave\mods\` |
| macOS / Linux | `~/.weave/mods/` |

## How the transformer works

The transformer is a single `ClassFileTransformer` registered in `preInit`. It skips JDK, ASM, Weave, Kotlin, and the mod's own classes, then runs every other class through five independent matchers.

Identification is structural rather than name-based, which is what lets the mod survive obfuscated-name rotation between Lunar builds. The trade-offs differ per hook:

* **Mod blacklist** matches a public method with signature `(JsonElement)V` containing an LDC `"modSettings"`, then replaces its body with `RETURN`.
* **Polling rate** matches a public `start()V` containing the LDC `"Unable to start polling detection thread in headless client!"`, then replaces its body with `RETURN`.
* **Texture pack** matches a public static `(String)Z` containing the LDC `"assets/lunar/"`, then replaces its body with `return true`.
* **Reach display** identifies the class by co-occurrence of `"REACH_DISPLAY"` and `"#.##"` LDCs, rewrites the format constant to `"0.00"`, and replaces any `Math.min(D,D)D` call preceded (within 6 instructions) by an `INVOKEINTERFACE` returning a `double` with `POP2`, dropping the clamp while leaving the producer of the unclamped value on the stack.
* **Staff** identifies the class by an `"Xray"` LDC, finds the single non-static `boolean` field, finds its trivial getter and setter (each touching only that field), and rewrites them to `return true` and `field = true` respectively.

Every successful patch logs a line to stdout. If something stops working, that log is the first place to look.

## Stability and limitations

This mod is **fragile by design** — the same fragility as the original. Lunar's classes are obfuscated, so the only way to identify them is by markers in their bytecode. When Lunar changes those markers, the affected hook stops matching and silently does nothing. There is no automated fallback.

Known brittleness:

* **Mod blacklist, polling rate, texture pack** rely on exact LDC string matches. Lunar i18n'ing or rephrasing any of those strings would break the corresponding hook.
* **Staff** relies on the `"Xray"` LDC plus the single-boolean-field shape and the trivial getter/setter pattern. If Lunar renames the staff-mod identifier or restructures the gate (multiple boolean fields, non-trivial accessors), the matcher will reject it.
* **Reach** relies on `"REACH_DISPLAY"`, `"#.##"`, and a recognisable `Math.min` clamp following an interface call returning `double`. Removing the clamp on Lunar's side, or switching from `Math.min` to a manual comparison, would break it.

When a hook stops working, the intended workflow is: read the Weave log to see which hooks fired, identify the missing one, disassemble the relevant Lunar class, and update the heuristic. The upstream repo at [Youded-byte/unrestricted](https://github.com/Youded-byte/unrestricted) and the commit history of this fork are useful references.

## License and attribution

Original mod © Youded — see [Youded-byte/unrestricted](https://github.com/Youded-byte/unrestricted) for the upstream license. This port retains the same intent and credits the original author for the design and implementation of the underlying transforms.

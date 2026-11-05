# Project rules

- This is the independent Birds and flocks! repository. Keep its Git history separate from Witchcraft and ParticleFXLib; do not add either as a dependency or include this build in Witchcraft's settings.
- Read `docs/birds.md` for implemented behavior and art direction. Keep its implemented/planned status current. This is a copy of the bird feature, not a move from Witchcraft.
- Retain the inherited Minecraft 1.21.1, NeoForge 21.1.256, Java 21 and All Rights Reserved metadata unless the user requests a change. Ask before installing or upgrading tools/dependencies.
- Use focused checks. Verify packaging with `verifyStandaloneJar`; development probes must stay out of release and sources JARs.
- Minecraft automation must stay fully hidden in authenticated Xvfb `:99` through `tools/minecraft-qa.ps1`. Never use the real desktop, host input, a viewer or a direct game launch. See `docs/qa.md` for using the existing parent checkout's validated wrapper/cache.
- Reuse the configured tools/cache. Close the managed client before syncing changed sources, and close after testing. Do not compile into running client classes or stop unrelated processes.
- Screenshots default to zero. Reuse passed bird behavior checks for unchanged copies; a standalone load/namespace/asset check is required for extraction changes.

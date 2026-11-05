# Project rules

- In this chat, work only on this repository. Do not change Witchcraft or ParticleFXLib. The documented parent wrapper may be reused strictly as isolated QA infrastructure.
- This is the independent Birds and flocks! repository. Keep its Git history separate from Witchcraft and ParticleFXLib; do not add either as a dependency or include this build in Witchcraft's settings.
- Read `docs/birds.md` for implemented behavior and art direction. Keep its implemented/planned status current. This is a copy of the bird feature, not a move from Witchcraft.
- Support Minecraft 1.21.1 and 26.1.2 on Fabric and NeoForge; see `ports/README.md` for the pinned toolchains and source layout. The user approved the listed port tools/dependencies, author BuildWithoutReason and the MIT license. Ask before additional installations or dependency upgrades.
- Use focused checks. Verify packaging with `verifyStandaloneJar`; development probes must stay out of release and sources JARs.
- Minecraft automation must stay fully hidden in authenticated Xvfb `:99` through `tools/minecraft-qa.ps1`. Never use the real desktop, host input, a viewer or a direct game launch. See `docs/qa.md` for using the existing parent checkout's validated wrapper/cache.
- Reuse the configured tools/cache. Close the managed client before syncing changed sources, and close after testing. Do not compile into running client classes or stop unrelated processes.
- Screenshots default to zero. Reuse passed bird behavior checks for unchanged copies; a standalone load/namespace/asset check is required for extraction changes.

# Project rules

- Keep changes scoped to the requested repositories. The parent Witchcraft wrapper may be reused as isolated QA infrastructure; never change ParticleFXLib for bird integration.
- This is the independent Birds and flocks! repository. Keep its Git history/JAR separate from Witchcraft and ParticleFXLib. It has no required dependency on either. Witchcraft includes this checkout as a development dependency and requires the released bird mod; its optional integration supplies feathers and changes finch/swift/owl habitats.
- Read `docs/birds.md` for implemented behavior and art direction. Keep its implemented/planned status current. Birds and flocks! now exclusively owns the bird mobs; Witchcraft owns feathers and shedding.
- Package two CurseForge gameplay JARs per release through `ports/universal`, one per Minecraft family (1.21.x or 26.x); each JAR works on both Fabric and NeoForge. Use the explicit version lists in `curseforge/targets.json` for upload metadata. See `ports/README.md` for toolchains and runtime selection. The user approved the listed port tools/dependencies, author BuildWithoutReason and the MIT license. Ask before additional installations or dependency upgrades.
- Use focused checks. Verify packaging with `verifyStandaloneJar`; development probes must stay out of release and sources JARs.
- Minecraft automation must stay fully hidden in authenticated Xvfb `:99` through `tools/minecraft-qa.ps1`. Never use the real desktop, host input, a viewer or a direct game launch. See `docs/qa.md` for using the existing parent checkout's validated wrapper/cache.
- Reuse the configured tools/cache. Close the managed client before syncing changed sources, and close after testing. Do not compile into running client classes or stop unrelated processes.
- Screenshots default to zero. Reuse passed bird behavior checks for unchanged copies; a standalone load/namespace/asset check is required for extraction changes.

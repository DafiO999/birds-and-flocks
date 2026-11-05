# Bird behavior and design notes

Copied from the current Witchcraft bird implementation on 2026-11-05. This is
an independent copy, not an extraction that removes content from Witchcraft.
The original mod's Minecraft, NeoForge, Java, version and license metadata are
retained. Its metadata does not currently specify an author; none is invented
for this copy.

## Implemented scope

Three original small cuboid species: Grove Finch (gold/cream), Azure Swift
(blue/teal) and Dusk Owl (violet/cream). Each has a separate entity type, 6 HP,
spawn egg, feather item and native 64×64 skin. The Creative tab and all entity,
item, model and resource IDs use `birdsandflocks`.

| Species | Hitbox | Preferred clearance | Natural habitats | Spawn weight |
| --- | --- | --- | --- | --- |
| Grove Finch | 0.36 × 0.56 | 32–48 blocks | Forests, flower forests, meadows | 12 |
| Azure Swift | 0.36 × 0.43 | 56–80 blocks | Plains, sunflower plains, meadows, savannas, hills | 10 |
| Dusk Owl | 0.44 × 0.60 | 40–56 blocks | Forests, taigas, groves | 8 |

Finches and owls optionally include `witchcraft:gilded_grove` when it exists.
The biome reference is optional and adds no Witchcraft dependency or biome.

## Social flight

Natural packs request 4–6 birds through ordinary creature spawning, population
caps, animal-spawnable ground, light and collision rules. Spawn-group data shares
a leader immediately. Each egg creates its first bird plus safe nearby
companions on the first server tick, totaling 4–6 when space permits. Companion
spawning is bounded and does not recurse. Commands create one bird.

Same-species birds look for companions within 48 horizontal and 96 vertical
blocks about once a second. They follow a shared leader with side/trailing
offsets, spacing and catch-up speed. Strays rejoin, nearby groups can merge,
and the group replaces a missing leader. Social state re-forms after loading;
it does not keep chunks loaded. Leashed, passenger and NoAI birds are excluded
from social flight.

Birds use short obstacle-aware native paths, climb along rising arcs and cruise
in loose 14–24-block circuits above terrain, canopy or rooftops. Flight stays
below the build limit; planning checks loaded surroundings. Local wandering is
a fallback under shelter. Water escape has priority, and ceiling dimensions
keep local movement. The base render distance is 192 blocks, scaled by the
client setting; the tracking range is 12 chunks.

Finches have quick beats and short coasts, swifts brief bursts and long glides,
and owls slower deep strokes. Climbing and obstacle recovery call for wingbeats.
Powered wings have a quick downstroke, softer recovery and articulated tips.
Glides hold a shallow upward V. The body banks and follows the flight pitch,
the head partly stabilizes, the tail steers and the feet tuck backward.
Steering changes by at most seven degrees per powered tick or four while
gliding, with eased velocity. Individual beat phases avoid perfect synchrony.

## Feathers and art direction

Each living bird rolls once a second with a 1-in-1,800 chance to shed one feather
of its species: about one per 30 loaded minutes per bird at 20 TPS. Shedding is
harmless, server-side and suppressed by `doMobLoot=false`. Unloaded birds do not
accumulate drops. Death loot tables are empty; feathers have no recipes yet.

Keep small flat dark eye pixels. The user rejected raised eyeballs, gold rings
and modeled glints. The owl should look wise and composed, with a dark hood,
silvered brows and clear cream facial discs. Feather icons have closed dark
contours, a pale shaft and a chunky shade/base/light ramp. Preserve the distinct
species silhouettes, bird-like strokes, raised-wing soaring and banking.

Custom calls, breeding, taming, deliberate landing/perching and familiar/ritual
integration are future concepts. No other Witchcraft gameplay is included.

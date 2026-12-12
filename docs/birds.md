# Bird behavior and design notes

Copied from the current Witchcraft bird implementation on 2026-11-05. This is
now the sole owner of the bird mobs: Witchcraft requires this separate mod
and adds feathers without retaining duplicate mobs. Version 0.1.5 supports
Minecraft 1.21.1 through 1.21.11 and 26.1, 26.1.1, 26.1.2, 26.2, 26.3 and 26.4 on
Fabric and NeoForge through two release JARs, one per Minecraft family; each
works on both loaders. The 1.21.x builds use Java 21
and 26.x uses Java 25. See `ports/README.md` for the version-specific layout.
For this standalone release, the user selected author BuildWithoutReason and
the MIT license on 2026-11-05. Witchcraft's metadata and license are separate.

## Implemented scope

Twelve small cuboid species: Grove Finch (gold/cream), Azure Swift (blue/teal),
Dusk Owl (violet/cream), Verdant Parakeet (green), Cloud Dove (white), Sable
Raven (black), — added on 2026-11-11 — Marsh Heron (slate/white), Dune
Hoopoe (cinnamon with black-and-white bars) and Frost Puffin (black/white with
an orange bill), and — added on 2026-12-04, not yet released — River Mallard
(green head, chestnut breast), Glacier Penguin (black/white, flightless) and
Shore Gull (white/pale gray). Each has a separate entity type, distinct model, 6 HP,
flock spawn egg and native 64×64 skin. The Creative tab and all entity,
item, model and resource IDs use `birdsandflocks`.

| Species | Hitbox | Preferred clearance | Natural habitats | Spawn weight |
| --- | --- | --- | --- | --- |
| Grove Finch | 0.36 × 0.56 | 32–48 blocks | Forests, flower forests, meadows | 12 |
| Azure Swift | 0.36 × 0.43 | 56–80 blocks | Plains, sunflower plains, meadows, savannas, hills | 10 |
| Dusk Owl | 0.44 × 0.60 | 40–56 blocks | Forests, taigas, groves | 8 |
| Verdant Parakeet | 0.38 × 0.57 | 32–52 blocks | Jungles, bamboo jungles, forests | 10 |
| Cloud Dove | 0.40 × 0.54 | 40–60 blocks | Plains, sunflower plains, meadows, flower forests, cherry groves | 10 |
| Sable Raven | 0.46 × 0.68 | 48–72 blocks | Forests, taigas, hills | 8 |
| Marsh Heron | 0.46 × 0.88 | 24–40 blocks | Swamps, mangrove swamps | 8 |
| Dune Hoopoe | 0.38 × 0.60 | 28–44 blocks | Deserts, badlands | 8 |
| Frost Puffin | 0.40 × 0.58 | 36–56 blocks | Snowy plains, icy terrain, snowy beaches, frozen waterways | 8 |
| River Mallard | 0.42 × 0.50 | 28–44 blocks | Rivers, swamps | 12 |
| Glacier Penguin | 0.52 × 0.74 | Flightless | Snowy plains, snowy beaches, ice spikes, frozen rivers, frozen and deep frozen oceans | 8 |
| Shore Gull | 0.42 × 0.56 | 44–68 blocks | Beaches, stony shores | 10 |

The table describes standalone habitats. With Witchcraft installed, finches
spawn **only** in `witchcraft:gilded_grove`, swifts **only** in
`witchcraft:sorblands`, and owls do not spawn naturally. Eggs and commands remain
available, and the other species use their standalone habitat rules.
Witchcraft's feather set covers only the original six species by explicit ID;
newer species shed nothing and need no Witchcraft change. Conditional NeoForge
modifiers and Fabric habitat selection enable this without Witchcraft class
references or a required dependency. Optional biome references are safe when
Witchcraft is absent. Matching-loader/game integration currently exists on
NeoForge 1.21.1, where Witchcraft is available.

## Social flight

Natural packs request 4–6 birds through Minecraft's creature spawn lists.
Habitat tags include eligible vanilla biomes and optional shared `c:` tags,
such as `c:is_plains` and `c:is_swamp`. A datapack can extend
`birdsandflocks:spawns_<species>` for biomes without matching tags.

Every 400 ticks, a player without birds nearby can get an extra surface spawn
attempt in a ticking chunk. It uses the live spawn lists and ordinary spawn
checks, respects the mob-spawning gamerule, and lets only birds through this
attempt. It can spawn a flock when the shared creature cap is full and works
in already-generated chunks.

Bird-specific placement accepts exposed dirt-family blocks (including grass and
podzol), leaves, moss, snow blocks and layers, mud, sand, gravel, stone,
terracotta and ice,
with light, fluid and collision checks. The canopy-aware heightmap finds the
top surface, including leaves. The `birdsandflocks:bird_spawnable_on` tag
controls valid supports and includes the shared `c:sands` tag. Spawn-group data
shares a leader immediately. Each egg creates its first bird plus safe nearby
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
and owls slower deep strokes. Parakeets use quick strokes and medium coasts;
doves have measured beats and longer glides; ravens use slower strong strokes
and sustained soaring. Herons use very slow deep strokes and long glides with
the neck drawn back; hoopoes alternate short flaps and short coasts for an
undulating, butterfly-like flight; puffins whirr quickly and rarely glide.
Mallards fly fast and direct with whirring beats and short glides; gulls hold
long, banked coastal glides between brief bursts of flapping.
Climbing and obstacle recovery call for wingbeats.
Powered wings have a quick downstroke, softer recovery and articulated tips.
Glides hold a shallow upward V. The body banks and follows the flight pitch,
the head partly stabilizes, the tail steers and the feet tuck backward.
Steering changes by at most seven degrees per powered tick or four while
gliding, with eased velocity. Individual beat phases avoid perfect synchrony.

## Waterbirds and the flightless penguin

Mallards, penguins and gulls swim. Water is not an escape trigger for them:
they float on its surface, can rest, walk-paddle and peck (dabble) there, and
landing sites on open water count as safe. Lava still forces an escape.
Mallards strongly prefer an open-water landing within the usual 16-block
search; gulls and penguins accept water but do not seek it.

The Glacier Penguin never flies. It uses ground navigation from the moment it
exists and keeps the shared flock schedule on foot: instead of taking off, the
leader picks a new spot 6–14 blocks away and the flock walks there, hurrying
when the spot is more than six blocks off. Ordinary expiry picks a random
spot; a player within three blocks or damage picks the reachable spot farthest
from the threat, with a three-second calm-down before the next flight on foot.
It has no sky or formation flight and no flight pose; on the ground it waddles,
rocking its body from foot to foot with flippers held slightly out.

## Ground and air cycle

The flock leader schedules the group's activity. Newly spawned surface flocks
rest for roughly 8–15 seconds before their first takeoff. Later cycles spend
2–4 minutes airborne, descend to a safe shared landing area, and stay on the
ground for 20–45 seconds before taking off together. Members inherit the
leader's phase; a replacement leader continues the cached activity rather
than making the survivors immediately abandon their rest.

Landing searches only loaded surroundings. Clearings are preferred; safe
canopy perches are a fallback. Birds choose individual nearby spots, reject
water and dangerous/unsupported surfaces, and abandon an obstructed or timed-out
approach. The last part of the descent restores gravity. Once landed, they use
native ground navigation and a walking controller, fold their wings, wander
near the flock, pause, look around and peck. Pecking is an ambient animation;
it consumes no crops and creates no items.

A hurt member alarms its flock. A non-sneaking Survival/Adventure player within
three blocks also triggers takeoff; Creative and spectator players do not.
Crouching permits a quieter approach. Water escape remains higher priority.
The phase, remaining time and shared landing center survive save/load.

## Art direction and drops

The square mod icon, `src/main/resources/birdsandflocks.png`, is the user's
selected image of a flying Grove Finch and Azure Swift, with a soft sky
gradient, square sun, block clouds and wind streaks. The supplied PNG is the
canonical artwork and is copied exactly. The older `BirdIconCapture` utility
produces the previous grass-block composition, rather than the selected icon.
The approved 1024×1024 PNG ships unchanged inside the JAR; the matching
512×512 CurseForge upload copy is `curseforge/birdsandflocks-512.png`.

As requested on 2026-11-05, feather items and passive shedding are removed from
this mod. The Creative tab contains only the twelve flock eggs. Death loot tables
are empty, and birds have no passive item rewards when this mod runs alone. Witchcraft
optionally adds six of its own feather items and rare harmless shedding through
a server tick listener. Birds and flocks! never registers feathers itself. Removed item models, textures
and language entries are cleaned by the content generator and rejected by the
release packaging check.

Keep small flat dark eye pixels. The user rejected raised eyeballs, gold rings
and modeled glints. The owl should look wise and composed, with a dark hood,
silvered brows and clear cream facial discs. Preserve the distinct
species silhouettes, bird-like strokes, raised-wing soaring and banking.

The green parakeet has a small crest, two-part hooked beak, narrow stepped wings
and a long tapered tail. The white dove has a rounded body/breast, a smaller
head, soft gray wing bars, rose feet and a short broad fan tail. The black raven
is a little larger, with a longer chisel-shaped beak, throat ruff, broad wings,
wedge-like tail and restrained slate-blue plumage highlights. These are separate
models rather than recolors of the original birds. All retain small flat eyes
and articulated wing tips.

The Marsh Heron is the tallest bird: long stilt legs, a slate body with dark
flight feathers, and a white neck and narrow head whose pivot sits at the base
of the neck, so looking and pecking swing the whole neck. It has a black cap
and trailing plume and a yellow dagger bill, and its legs trail in flight. The
Dune Hoopoe is finch-sized and cinnamon, with a tall black-tipped crown fan, a
long thin down-curved bill, and black wings and square tail crossed by white
bars. The Frost Puffin stands upright and stocky: black back and cap, white
cheeks and belly plate, short wings, stub tail, orange feet and a deep narrow
bill with a slate base, orange middle and red tip.

The River Mallard has a low, broad, boat-shaped gray body, a green head over a
thin white collar, a chestnut breast, a flat broad yellow bill, a blue wing
speculum edged in white, orange feet and the drake's small upturned tail curl.
The Glacier Penguin is the bulkiest bird, upright and deliberately simple (nine
cubes): a single 5×7×5 body box with a painted white front and warm upper breast,
a 4×4×4 head, black back
and hood, a golden ear patch, flat flippers, a slim bill with an orange lower
stripe and plain feet; it has no chest plate, wing tips or tail geometry. The Shore Gull is white with a pale
gray mantle, long swept wings with black tips and white mirrors, a stout yellow
bill with a red spot and pinkish legs.

Custom calls, breeding, taming and familiar/ritual
integration are future concepts. No other Witchcraft gameplay is included.

## Port maintenance

Fabric 1.21.1 reuses the root's behavior/model sources with loader-specific
registration. The 26.1.2 builds share a separate API-adapted core, including
render-state extraction and ValueInput/ValueOutput persistence with the same
activity keys. All versions keep the twelve species, habitat tags, 4–6-member
packs, flight profiles, ground cycle and no-drop behavior. Shared skins, names,
license and the selected icon come from the root resources. Modern spawn eggs
use per-species colored 16px textures and current item definitions. Keep both
version cores aligned when changing behavior; loader glue should only handle
registration, events and biome injection. Fabric API is a required dependency
of the Fabric builds.

## Performance notes

In both cores, the ground-phase player alarm scans the level's player list.
Flock distance checks, leader selection and spacing create fewer temporary
objects. Flight goals reuse the loaded-chunk check when planning a path.
Models reset their pose from a cached part list in 1.21.1 and use the vanilla
pose reset in 26.1.2. Walking birds also have a quicker leg animation.

Planned, behavior-affecting candidates (not implemented): a steady 20-tick
landing-spot recheck in `GroundFlockGoal` (it currently reuses the frozen
approach counter, so grounded birds check either every tick or never); fewer
or cheaper flight path searches, the largest server cost.

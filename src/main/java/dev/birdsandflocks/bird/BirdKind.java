package dev.birdsandflocks.bird;

/** Separate species, kept independent of the quality and progression systems. */
public enum BirdKind {
    GROVE_FINCH("grove_finch",.36f,.56f,0xE8B64C,0x725131,32,48),
    AZURE_SWIFT("azure_swift",.36f,.43f,0x287DA8,0xBDE7E0,56,80),
    DUSK_OWL("dusk_owl",.44f,.60f,0x79618C,0xEADCC2,40,56),
    VERDANT_PARAKEET("verdant_parakeet",.38f,.57f,0x39934C,0xD1DC73,32,52),
    CLOUD_DOVE("cloud_dove",.40f,.54f,0xF2F1E9,0xABB8C8,40,60),
    SABLE_RAVEN("sable_raven",.46f,.68f,0x252A35,0x66758B,48,72),
    MARSH_HERON("marsh_heron",.46f,.88f,0x6F8496,0xE9EEF0,24,40),
    DUNE_HOOPOE("dune_hoopoe",.38f,.60f,0xD9925A,0x2B2622,28,44),
    FROST_PUFFIN("frost_puffin",.40f,.58f,0x23272E,0xF0763A,36,56),
    RIVER_MALLARD("river_mallard",.42f,.50f,0x1F6B45,0x9AA0A2,28,44),
    GLACIER_PENGUIN("glacier_penguin",.52f,.74f,0x1E232B,0xF2B53C,0,0),
    SHORE_GULL("shore_gull",.42f,.56f,0xF1F2EF,0x8C99A6,44,68);

    /** Most flights stay in this shared band above the ground or treetops, near a player's eye level. */
    static final int LOW_FLIGHT_MIN=12,LOW_FLIGHT_MAX=26;
    public final String id;
    public final float width,height;
    public final int eggBase,eggSpots;
    /** The species' own band, used by its high flights. */
    public final int minFlightHeight,maxFlightHeight;
    BirdKind(String id,float width,float height,int eggBase,int eggSpots,int minFlightHeight,int maxFlightHeight) {
        this.id=id;this.width=width;this.height=height;this.eggBase=eggBase;this.eggSpots=eggSpots;
        this.minFlightHeight=minFlightHeight;this.maxFlightHeight=maxFlightHeight;
    }
    /** Penguins keep the shared flock schedule on foot: no takeoff, sky cruising or flight pose. */
    public boolean flies(){return this!=GLACIER_PENGUIN;}
    /** Waterbirds float, rest and dabble on water instead of escaping it. */
    public boolean swims(){return this==RIVER_MALLARD || this==GLACIER_PENGUIN || this==SHORE_GULL;}
}

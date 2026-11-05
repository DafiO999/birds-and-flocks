package dev.birdsandflocks.bird;

/** Separate species, kept independent of the quality and progression systems. */
public enum BirdKind {
    GROVE_FINCH("grove_finch",.36f,.56f,0xE8B64C,0x725131,32,48),
    AZURE_SWIFT("azure_swift",.36f,.43f,0x287DA8,0xBDE7E0,56,80),
    DUSK_OWL("dusk_owl",.44f,.60f,0x79618C,0xEADCC2,40,56);

    public final String id;
    public final float width,height;
    public final int eggBase,eggSpots;
    public final int minFlightHeight,maxFlightHeight;
    BirdKind(String id,float width,float height,int eggBase,int eggSpots,int minFlightHeight,int maxFlightHeight) {
        this.id=id;this.width=width;this.height=height;this.eggBase=eggBase;this.eggSpots=eggSpots;
        this.minFlightHeight=minFlightHeight;this.maxFlightHeight=maxFlightHeight;
    }
}

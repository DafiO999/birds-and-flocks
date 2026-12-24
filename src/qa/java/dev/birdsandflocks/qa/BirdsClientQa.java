package dev.birdsandflocks.qa;

import net.minecraft.client.Minecraft;

/** Dispatch the focused live flight/group probes or the three new model specimens. */
final class BirdsClientQa {
    static void tick(Minecraft mc) {
        if(Boolean.getBoolean("birdsandflocks.birdsReleaseGallery")){BirdReleaseGallery.tick(mc);return;}
        if(Boolean.getBoolean("birdsandflocks.birdsIconQa")){BirdIconCapture.tick(mc);return;}
        if(Boolean.getBoolean("birdsandflocks.birdsGroundQa")){BirdGroundClientQa.tick(mc);return;}
        if(Boolean.getBoolean("birdsandflocks.birdsEdgeQa")){BirdEdgeClientQa.tick(mc);return;}
        if(Boolean.getBoolean("birdsandflocks.birdsGrowthQa")){BirdGrowthQa.tick(mc);return;}
        if(Boolean.getBoolean("birdsandflocks.birdsWorldQa")){BirdWorldSpawnQa.tick(mc);return;}
        if(Boolean.getBoolean("birdsandflocks.birdsSpawnQa")){BirdBiomeSpawnQa.tick(mc);return;}
        if(Boolean.getBoolean("birdsandflocks.birdsFlockQa")){BirdFlockClientQa.tick(mc);return;}
        if(Boolean.getBoolean("birdsandflocks.birdsSkyQa")){BirdSkyClientQa.tick(mc);return;}
        BirdVariantsGalleryQa.tick(mc);
    }
    private BirdsClientQa() {}
}

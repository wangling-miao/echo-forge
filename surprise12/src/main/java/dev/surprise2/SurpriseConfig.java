package dev.surprise2;

import net.minecraftforge.common.config.Config;

@Config(modid = Surprise.ID)
public final class SurpriseConfig {
    @Config.Comment("Generate the mod's landmarks in newly generated chunks.")
    public static boolean generateLandmarks = true;

    private SurpriseConfig() {
    }
}

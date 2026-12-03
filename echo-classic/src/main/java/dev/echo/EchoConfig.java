package dev.echo;

import net.minecraftforge.common.config.Config;

@Config(modid = Echo.ID)
public final class EchoConfig {
    @Config.Comment("Generate the mod's landmarks in newly generated chunks.")
    public static boolean generateLandmarks = true;

    private EchoConfig() {
    }
}

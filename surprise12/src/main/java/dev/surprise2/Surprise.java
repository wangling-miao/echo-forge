package dev.surprise2;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.storage.loot.LootTableList;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;

@Mod(modid = Surprise.ID, name = "Echo", version = "1.2.0",
        acceptedMinecraftVersions = "[1.12.2]", dependencies = "required-after:forge@[14.23.5.2859,);after:twilightforest")
public final class Surprise {
    public static final String ID = "surprise2";

    @Mod.EventHandler
    public void prepare(FMLPreInitializationEvent event) {
        LootTableList.register(id("cairns/overworld"));
        LootTableList.register(id("cairns/nether"));
        LootTableList.register(id("cairns/end"));
        MinecraftForge.EVENT_BUS.register(new Chronicle());
        GameRegistry.registerWorldGenerator(new Cairns(), 5);
    }

    static ResourceLocation id(String path) {
        return new ResourceLocation(ID, path);
    }
}

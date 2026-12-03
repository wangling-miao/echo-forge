package dev.surprise2;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = Surprise.ID)
public final class Relics {
    private static final List<Item> ITEMS = new ArrayList<>();
    static final Item JOURNAL = add("journal", new Instrument(null));

    enum Route {
        VEIN("vein", "lens", 6),
        LEAF("leaf", "grove", 8),
        TIDE("tide", "talisman", 3),
        EMBER("ember", "vessel", 5),
        VOID("void", "spindle", 4),
        DUSK("dusk", "dusk_lantern", 10),
        TRAIL("trail", "wayfinder", 3);

        final String key;
        final String recipe;
        final int threshold;
        final Item echo;
        final Item tool;

        Route(String key, String recipe, int threshold) {
            this.key = key;
            this.recipe = recipe;
            this.threshold = threshold;
            this.echo = add(key + "_echo", new Item());
            this.tool = add(recipe, new Instrument(this));
        }

        boolean available() {
            return this != DUSK || Twilight.available();
        }

        static List<Route> journalPages() {
            List<Route> pages = new ArrayList<>();
            for (Route route : values()) if (route.available()) pages.add(route);
            return pages;
        }
    }

    private static Item add(String path, Item item) {
        item.setRegistryName(Surprise.id(path));
        item.setUnlocalizedName(Surprise.ID + "." + path);
        item.setCreativeTab(CreativeTabs.MISC);
        ITEMS.add(item);
        return item;
    }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<Item> event) {
        if (!Route.DUSK.available()) {
            Route.DUSK.echo.setCreativeTab(null);
            Route.DUSK.tool.setCreativeTab(null);
        }
        event.getRegistry().registerAll(ITEMS.toArray(new Item[0]));
    }

    @Mod.EventBusSubscriber(modid = Surprise.ID, value = Side.CLIENT)
    public static final class Models {
        @SubscribeEvent
        public static void register(ModelRegistryEvent event) {
            for (Item item : ITEMS) {
                ModelLoader.setCustomModelResourceLocation(item, 0,
                        new ModelResourceLocation(item.getRegistryName(), "inventory"));
            }
        }
    }
}

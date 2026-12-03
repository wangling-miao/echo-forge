package dev.surprise2;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.IModRegistry;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.ingredients.VanillaTypes;
import net.minecraft.item.ItemStack;

@JEIPlugin
public final class JeiNotes implements IModPlugin {
    @Override
    public void register(IModRegistry registry) {
        for (Relics.Route route : Relics.Route.values()) {
            ItemStack echo = new ItemStack(route.echo);
            ItemStack instrument = new ItemStack(route.tool);
            if (route.available()) {
                registry.addIngredientInfo(echo, VanillaTypes.ITEM, "s12.journal." + route.key + ".hint");
                registry.addIngredientInfo(instrument, VanillaTypes.ITEM, route.tool.getUnlocalizedName() + ".tip");
            } else {
                registry.getJeiHelpers().getIngredientBlacklist().addIngredientToBlacklist(echo);
                registry.getJeiHelpers().getIngredientBlacklist().addIngredientToBlacklist(instrument);
            }
        }
    }
}

package dev.surprise2;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Loader;

final class Twilight {
    private static final String MOD = "twilightforest";
    static final List<String> BOSSES = Collections.unmodifiableList(Arrays.asList(
            "naga", "lich", "minoshroom", "hydra", "knight_phantom", "ur_ghast", "yeti_alpha", "snow_queen"));

    static boolean available() {
        return Loader.isModLoaded(MOD);
    }

    static boolean inForest(World world) {
        return available() && world.provider.getClass().getName().startsWith(MOD + ".");
    }

    static boolean recordDefeat(EntityPlayer player, EntityLivingBase victim) {
        if (!inForest(victim.world) || player.world != victim.world) return false;

        ResourceLocation key = EntityList.getKey(victim);
        if (key == null || !MOD.equals(key.getResourceDomain())) return false;

        String name = key.getResourcePath();
        NBTTagCompound data = Chronicle.data(player);
        Relics.Route route = Relics.Route.DUSK;
        if (BOSSES.contains(name)) {
            String stamp = "twilight_" + name;
            if (!data.getBoolean(stamp)) {
                data.setBoolean(stamp, true);
                Chronicle.advance(player, route, route.threshold * 2);
            }
        } else if (victim instanceof IMob && data.getBoolean("dusk_seen")) {
            Chronicle.advance(player, route, 1);
        }
        return true;
    }

    static int stamps(EntityPlayer player) {
        NBTTagCompound data = Chronicle.data(player);
        int count = 0;
        for (String boss : BOSSES) if (data.getBoolean("twilight_" + boss)) count++;
        return count;
    }
}

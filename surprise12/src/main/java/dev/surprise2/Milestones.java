package dev.surprise2;

import net.minecraft.advancements.Advancement;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;

import static dev.surprise2.Relics.Route;

final class Milestones {
    static void award(EntityPlayer player, String path) {
        if (!(player instanceof EntityPlayerMP)) return;

        EntityPlayerMP serverPlayer = (EntityPlayerMP) player;
        Advancement advancement = serverPlayer.getServerWorld().getAdvancementManager().getAdvancement(Surprise.id(path));
        if (advancement != null) serverPlayer.getAdvancements().grantCriterion(advancement, "earned");
    }

    static boolean allCorePages(EntityPlayer player) {
        for (Route route : Route.values()) {
            if (route != Route.DUSK && !Chronicle.data(player).getBoolean(route.key + "_completed")) return false;
        }
        return true;
    }

    private Milestones() {
    }
}

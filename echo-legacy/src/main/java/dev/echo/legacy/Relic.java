package dev.echo.legacy;

import java.util.List;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.BlockCrops;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import static dev.echo.legacy.Echo.Route;

final class Relic extends Item {
    private final Route route;

    Relic(Route route) {
        this.route = route;
        setMaxStackSize(1);
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("unchecked")
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
        lines.add(I18n.format(getUnlocalizedName() + ".tip"));
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (world.isRemote || route == Route.LEAF || route == Route.VOID) return stack;
        if (route == null) {
            journal(stack, player);
            return stack;
        }
        if (route == Route.TRAIL) {
            navigate(stack, player);
            return stack;
        }
        if (!canUse(player)) return stack;

        switch (route) {
            case VEIN:
                if (survey(world, player)) finish(player);
                break;
            case TIDE:
                if (player.isInWater()) {
                    player.addPotionEffect(new PotionEffect(Potion.waterBreathing.id, 1300));
                    player.addPotionEffect(new PotionEffect(Potion.nightVision.id, 1300));
                    finish(player);
                } else {
                    Echo.action(player, "echo.talisman.dry");
                }
                break;
            case EMBER:
                player.addPotionEffect(new PotionEffect(Potion.fireResistance.id, 900));
                player.addPotionEffect(new PotionEffect(Potion.digSpeed.id, 600, 1));
                finish(player);
                break;
            default:
                break;
        }
        return stack;
    }

    @Override
    public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z,
                             int side, float hitX, float hitY, float hitZ) {
        if (route != Route.LEAF && route != Route.VOID) return false;
        if (world.isRemote || !canUse(player)) return true;

        boolean applied = route == Route.LEAF ? tend(player, world, x, y, z)
                : weave(player, world, x, y, z, side, hitX, hitY, hitZ);
        if (applied) finish(player);
        else Echo.action(player, route == Route.LEAF ? "echo.grove.empty" : "echo.spindle.empty");
        return true;
    }

    private static void journal(ItemStack stack, EntityPlayer player) {
        NBTTagCompound tag = tags(stack);
        Route[] routes = Route.values();
        int page = Math.floorMod(tag.getInteger("section"), routes.length);
        if (player.isSneaking()) {
            page = (page + 1) % routes.length;
            tag.setInteger("section", page);
            Echo.action(player, "echo.journal.turned", page + 1, routes.length);
        }
        Route section = routes[page];
        NBTTagCompound progress = Echo.data(player);
        Echo.say(player, "echo.journal.heading", page + 1, routes.length, Echo.tip(section, "title"));
        if (progress.getBoolean(section.key + "_completed")) {
            Echo.say(player, "echo.journal.stage.done");
            player.addChatMessage(Echo.tip(section, "use"));
        } else if (player.inventory.hasItemStack(new ItemStack(section.tool))) {
            Echo.say(player, "echo.journal.stage.use");
            player.addChatMessage(Echo.tip(section, "use"));
        } else if (progress.getBoolean(section.key + "_seen") || player.inventory.hasItemStack(new ItemStack(section.echo))) {
            Echo.say(player, "echo.journal.stage.craft", new net.minecraft.util.ChatComponentTranslation(section.tool.getUnlocalizedName() + ".name"));
            Echo.say(player, "echo.legacy." + section.key + ".recipe");
        } else {
            Echo.say(player, "echo.journal.stage.find");
            player.addChatMessage(Echo.tip(section, "hint"));
        }
        Echo.say(player, "echo.journal.progress", progress.getInteger(section.key), section.threshold);
        Echo.say(player, "echo.journal.navigation", (page + 1) % routes.length + 1);
    }

    private boolean canUse(EntityPlayer player) {
        if (player.capabilities.isCreativeMode || player.inventory.hasItemStack(new ItemStack(route.echo))) return true;
        Echo.action(player, "echo.tool.empty", new net.minecraft.util.ChatComponentTranslation(route.echo.getUnlocalizedName() + ".name"));
        return false;
    }

    private void finish(EntityPlayer player) {
        if (!player.capabilities.isCreativeMode) {
            for (int i = 0; i < player.inventory.mainInventory.length; i++) {
                ItemStack stack = player.inventory.mainInventory[i];
                if (stack == null || stack.getItem() != route.echo) continue;
                player.inventory.decrStackSize(i, 1);
                break;
            }
        }
        player.worldObj.playSoundAtEntity(player, "random.orb", .35F, 1.05F);
        Echo.complete(player, route);
    }

    private static void navigate(ItemStack stack, EntityPlayer player) {
        NBTTagCompound tag = tags(stack);
        int x = MathHelper.floor_double(player.posX);
        int y = MathHelper.floor_double(player.posY);
        int z = MathHelper.floor_double(player.posZ);
        if (player.isSneaking()) {
            tag.setBoolean("legacy_waymark", true);
            tag.setInteger("mark_x", x);
            tag.setInteger("mark_y", y);
            tag.setInteger("mark_z", z);
            tag.setInteger("waymark_dimension", player.dimension);
            Echo.action(player, "echo.wayfinder.bound");
            return;
        }
        if (!tag.getBoolean("legacy_waymark")) {
            Echo.action(player, "echo.wayfinder.unbound");
            return;
        }
        if (tag.getInteger("waymark_dimension") != player.dimension) {
            Echo.action(player, "echo.wayfinder.dimension");
            return;
        }

        int dx = tag.getInteger("mark_x") - x;
        int dy = tag.getInteger("mark_y") - y;
        int dz = tag.getInteger("mark_z") - z;
        double distance = Math.sqrt((double) dx * dx + (double) dy * dy + (double) dz * dz);
        if (distance < 4) {
            Echo.action(player, "echo.wayfinder.arrived");
            return;
        }
        Echo.action(player, "echo.wayfinder.direction", direction(dx, dy, dz), (int) Math.ceil(distance));
        Echo.complete(player, Route.TRAIL);
    }

    private static boolean survey(World world, EntityPlayer player) {
        int x = MathHelper.floor_double(player.posX);
        int y = MathHelper.floor_double(player.posY + 1);
        int z = MathHelper.floor_double(player.posZ);
        int nearest = 100;
        int ax = 0;
        int ay = 0;
        int az = 0;
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                if (!world.getChunkProvider().chunkExists((x + dx) >> 4, (z + dz) >> 4)) continue;
                for (int dy = -7; dy <= 7; dy++) {
                    int distance = dx * dx + dy * dy + dz * dz;
                    if (distance >= nearest || !Echo.ore(world.getBlock(x + dx, y + dy, z + dz))) continue;
                    nearest = distance;
                    ax = dx;
                    ay = dy;
                    az = dz;
                }
            }
        }
        if (nearest == 100) {
            Echo.action(player, "echo.lens.empty");
            return false;
        }
        Echo.action(player, "echo.lens.hit", direction(ax, ay, az), (int) Math.ceil(Math.sqrt(nearest)));
        return true;
    }

    private static boolean tend(EntityPlayer player, World world, int x, int y, int z) {
        int changed = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int bx = x + dx;
                int bz = z + dz;
                if (changed >= 12 || !world.blockExists(bx, y, bz) || !world.canMineBlock(player, bx, y, bz)) continue;
                int age = world.getBlockMetadata(bx, y, bz);
                if (world.getBlock(bx, y, bz) instanceof BlockCrops && age < 7) {
                    world.setBlockMetadataWithNotify(bx, y, bz, Math.min(7, age + 2), 3);
                    changed++;
                }
            }
        }
        return changed > 0;
    }

    private static boolean weave(EntityPlayer player, World world, int x, int y, int z, int side,
                                 float hitX, float hitY, float hitZ) {
        int slot = (player.inventory.currentItem + 1) % 9;
        ItemStack material = player.inventory.mainInventory[slot];
        if (material == null || !(material.getItem() instanceof ItemBlock)) return false;
        Block block = Block.getBlockFromItem(material.getItem());
        if (block != Blocks.cobblestone && block != Blocks.planks && block != Blocks.stonebrick
                && block != Blocks.stone && block != Blocks.sandstone && block != Blocks.glass
                && block != Blocks.quartz_block && block != Blocks.nether_brick && block != Blocks.wool) return false;

        ForgeDirection direction = ForgeDirection.getOrientation(side);
        int placed = 0;
        while (placed < 5 && material.stackSize > 0) {
            int bx = x + direction.offsetX;
            int by = y + direction.offsetY;
            int bz = z + direction.offsetZ;
            if (!world.blockExists(bx, by, bz) || !world.isAirBlock(bx, by, bz) || !world.canMineBlock(player, bx, by, bz)) break;
            ItemStack used = player.capabilities.isCreativeMode ? material.copy() : material;
            if (!used.tryPlaceItemIntoWorld(player, world, x, y, z, side, hitX, hitY, hitZ)) break;
            if (world.getBlock(bx, by, bz) != block) break;
            x = bx;
            y = by;
            z = bz;
            placed++;
        }
        if (material.stackSize == 0) player.inventory.setInventorySlotContents(slot, null);
        return placed > 0;
    }

    private static net.minecraft.util.ChatComponentTranslation direction(int x, int y, int z) {
        int dx = Math.abs(x), dy = Math.abs(y), dz = Math.abs(z);
        String word = dy > dx && dy > dz ? (y > 0 ? "up" : "down")
                : dx >= dz ? (x > 0 ? "east" : "west") : (z > 0 ? "south" : "north");
        return new net.minecraft.util.ChatComponentTranslation("echo.direction." + word);
    }

    private static NBTTagCompound tags(ItemStack stack) {
        if (!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
        return stack.getTagCompound();
    }
}

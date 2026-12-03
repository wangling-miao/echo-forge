package dev.surprise2;

import java.util.Collections;

import net.minecraft.block.Block;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockNetherWart;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityGuardian;
import net.minecraft.entity.monster.EntityShulker;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.end.DragonFightManager;
import net.minecraft.world.WorldProviderEnd;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import static dev.surprise2.Relics.Route;

public final class Chronicle {
    @SubscribeEvent
    public void onCraft(PlayerEvent.ItemCraftedEvent event) {
        if (!eligible(event.player)) return;
        Item item = event.crafting.getItem();
        if (item == Item.getItemFromBlock(Blocks.CRAFTING_TABLE)) {
            journal(event.player);
        } else if (item == Relics.JOURNAL && !data(event.player).getBoolean("journal")) {
            data(event.player).setBoolean("journal", true);
            Milestones.award(event.player, "journal");
            event.player.sendMessage(new TextComponentTranslation("s12.journal.introduction"));
        }
        for (Route route : Route.values()) {
            if (item != route.tool) continue;

            NBTTagCompound progress = data(event.player);
            if (!progress.getBoolean(route.key + "_crafted")) {
                progress.setBoolean(route.key + "_crafted", true);
                Milestones.award(event.player, "journal");
                event.player.sendMessage(new TextComponentTranslation("s12.journal.crafted",
                        new TextComponentTranslation("s12.journal." + route.key + ".use")));
            }
            break;
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.PlayerTickEvent event) {
        EntityPlayer player = event.player;
        if (event.phase != TickEvent.Phase.END || player.ticksExisted % 40 != 0 || !eligible(player)) return;

        if (player.ticksExisted >= 440) journal(player);
        if (player.dimension == 0 && player.onGround && player.world.canSeeSky(player.getPosition().up())) {
            visitTrail(player);
        }
        if (player.world.provider instanceof WorldProviderEnd) {
            DragonFightManager fight = ((WorldProviderEnd) player.world.provider).getDragonFightManager();
            if (fight != null && fight.hasPreviouslyKilledDragon()) dragon(player);
        }
        if (player.dimension == 0 && player.isInWater() && player.posY < 55) {
            BlockPos pos = player.getPosition();
            NBTTagCompound data = data(player);
            long cell = new BlockPos(pos.getX() >> 3, pos.getY() >> 3, pos.getZ() >> 3).toLong();
            if (!data.hasKey("dive") || data.getLong("dive") != cell) {
                data.setLong("dive", cell);
                advance(player, Route.TIDE, 1);
            }
        }
    }

    private static void visitTrail(EntityPlayer player) {
        BlockPos pos = player.getPosition();
        long square = (long) (pos.getX() >> 7) << 32 | (pos.getZ() >> 7) & 0xffffffffL;
        NBTTagCompound progress = data(player);
        if (progress.hasKey("trail_last") && progress.getLong("trail_last") == square) return;

        progress.setLong("trail_last", square);
        NBTTagList visited = progress.getTagList("trail_squares", Constants.NBT.TAG_LONG);
        NBTTagLong entry = new NBTTagLong(square);
        for (int i = 0; i < visited.tagCount(); i++) {
            if (entry.equals(visited.get(i))) return;
        }
        visited.appendTag(entry);
        progress.setTag("trail_squares", visited);
        advance(player, Route.TRAIL, 1);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBreak(BlockEvent.BreakEvent event) {
        EntityPlayer player = event.getPlayer();
        if (!eligible(player)) return;

        IBlockState state = event.getState();
        Block block = state.getBlock();
        if (player.dimension == 0 && event.getPos().getY() < 64 && isOre(block)
                && EnchantmentHelper.getEnchantmentLevel(Enchantments.SILK_TOUCH, player.getHeldItemMainhand()) == 0) {
            advance(player, Route.VEIN, block == Blocks.DIAMOND_ORE || block == Blocks.EMERALD_ORE ? 3 : 1);
        } else if (player.dimension == 0 && (block instanceof BlockCrops && ((BlockCrops) block).isMaxAge(state)
                || block == Blocks.PUMPKIN || block == Blocks.MELON_BLOCK
                || block == Blocks.NETHER_WART && state.getValue(BlockNetherWart.AGE) == 3)) {
            advance(player, Route.LEAF, 1);
        } else if (player.dimension == -1 && (block == Blocks.QUARTZ_ORE || block == Blocks.GLOWSTONE)) {
            advance(player, Route.EMBER, 1);
        } else if (player.dimension == 1 && block == Blocks.CHORUS_FLOWER) {
            advance(player, Route.VOID, 1);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onFish(ItemFishedEvent event) {
        if (eligible(event.getEntityPlayer())) {
            advance(event.getEntityPlayer(), Route.TIDE, 1);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDeath(LivingDeathEvent event) {
        Entity victim = event.getEntityLiving();
        if (victim.world.isRemote) return;

        Entity killer = event.getSource().getTrueSource();
        if (victim instanceof EntityDragon && victim.dimension == 1) {
            for (EntityPlayer player : victim.world.playerEntities) {
                if (eligible(player) && player.getDistanceSq(victim) < 160 * 160) {
                    dragon(player);
                }
            }
        } else if (killer instanceof EntityPlayer && eligible((EntityPlayer) killer)) {
            EntityPlayer player = (EntityPlayer) killer;
            if (Twilight.recordDefeat(player, event.getEntityLiving())) {
                return;
            }
            if (victim instanceof EntityBlaze && player.dimension == -1) {
                advance(player, Route.EMBER, 3);
            } else if (victim instanceof EntityGuardian && player.dimension == 0) {
                advance(player, Route.TIDE, 2);
            } else if (player.dimension == 1 && (victim instanceof EntityEnderman || victim instanceof EntityShulker)) {
                advance(player, Route.VOID, victim instanceof EntityShulker ? 4 : 2);
            } else if (victim instanceof EntityWither) {
                advance(player, Route.EMBER, Route.EMBER.threshold * 3);
            }
        }
    }

    static boolean isOre(Block block) {
        return block == Blocks.COAL_ORE || block == Blocks.IRON_ORE || block == Blocks.GOLD_ORE
                || block == Blocks.LAPIS_ORE || block == Blocks.DIAMOND_ORE || block == Blocks.EMERALD_ORE
                || block == Blocks.REDSTONE_ORE || block == Blocks.LIT_REDSTONE_ORE;
    }

    private static void dragon(EntityPlayer player) {
        NBTTagCompound data = data(player);
        if (data.getBoolean("dragon")) return;

        data.setBoolean("dragon", true);
        advance(player, Route.VOID, Route.VOID.threshold * 3);
    }

    private static boolean eligible(EntityPlayer player) {
        return !player.world.isRemote && !(player instanceof FakePlayer) && player.isEntityAlive()
                && !player.isSpectator() && !player.isCreative();
    }

    static NBTTagCompound data(EntityPlayer player) {
        NBTTagCompound entityData = player.getEntityData();
        NBTTagCompound persistent = entityData.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        NBTTagCompound journal = persistent.getCompoundTag(Surprise.ID);
        entityData.setTag(EntityPlayer.PERSISTED_NBT_TAG, persistent);
        persistent.setTag(Surprise.ID, journal);
        return journal;
    }

    static void journal(EntityPlayer player) {
        NBTTagCompound data = data(player);
        if (data.getBoolean("journal")) return;

        data.setBoolean("journal", true);
        if (!player.inventory.hasItemStack(new ItemStack(Relics.JOURNAL))) {
            give(player, new ItemStack(Relics.JOURNAL));
        }
        unlock(player, "journal");
        player.sendStatusMessage(new TextComponentTranslation("s12.journal.discovered"), true);
        player.sendMessage(new TextComponentTranslation("s12.journal.introduction"));
        Milestones.award(player, "journal");
    }

    static void advance(EntityPlayer player, Route route, int amount) {
        NBTTagCompound data = data(player);
        int value = data.getInteger(route.key) + amount;
        data.setInteger(route.key, value % route.threshold);
        int echoes = value / route.threshold;
        if (echoes == 0) return;

        journal(player);
        boolean first = !data.getBoolean(route.key + "_seen");
        data.setBoolean(route.key + "_seen", true);
        ItemStack reward = new ItemStack(route.echo, echoes);
        give(player, reward.copy());
        unlock(player, route.recipe);
        if (route == Route.VOID) unlock(player, "spindle_city");
        player.sendStatusMessage(new TextComponentTranslation("s12.echo.found", reward.getTextComponent()), true);
        if (first) {
            Milestones.award(player, "journal");
            Milestones.award(player, "first_echo");
            player.sendMessage(new TextComponentTranslation("s12.journal." + route.key + ".unlocked"));
            player.world.playSound(null, player.posX, player.posY, player.posZ, SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE,
                    SoundCategory.PLAYERS, 0.4F, 1.2F);
        }
    }

    static void complete(EntityPlayer player, Route route) {
        if (!eligible(player)) return;

        NBTTagCompound progress = data(player);
        if (progress.getBoolean(route.key + "_completed")) return;

        progress.setBoolean(route.key + "_completed", true);
        Milestones.award(player, "journal");
        Milestones.award(player, "first_echo");
        Milestones.award(player, route.key);
        if (Milestones.allCorePages(player)) Milestones.award(player, "complete");
        player.sendMessage(new TextComponentTranslation("s12.journal.completed",
                new TextComponentTranslation("s12.journal." + route.key + ".title")));
    }

    private static void unlock(EntityPlayer player, String recipe) {
        IRecipe result = CraftingManager.getRecipe(Surprise.id(recipe));
        if (result != null) player.unlockRecipes(Collections.singletonList(result));
    }

    private static void give(EntityPlayer player, ItemStack stack) {
        if (player.inventory.addItemStackToInventory(stack)) return;

        EntityItem dropped = player.dropItem(stack, false);
        if (dropped != null) dropped.setOwner(player.getName());
    }
}

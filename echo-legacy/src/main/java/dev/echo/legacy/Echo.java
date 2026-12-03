package dev.echo.legacy;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.block.Block;
import net.minecraft.block.BlockCrops;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.stats.Achievement;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.common.AchievementPage;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.world.BlockEvent;

@Mod(modid = Echo.ID, name = "Echo", version = "2.0.0", acceptedMinecraftVersions = "[1.7.10]",
        dependencies = "required-after:Forge@[10.13.4.1614,)")
public final class Echo {
    static final String ID = "echo";
    static final Item JOURNAL = named("journal", new Relic(null));
    private Achievement introduction;
    private Achievement firstEcho;
    private Achievement allPages;
    private static Echo instance;

    enum Route {
        VEIN("vein", "lens", 6), LEAF("leaf", "grove", 8), TIDE("tide", "talisman", 3),
        EMBER("ember", "vessel", 5), VOID("void", "spindle", 4), TRAIL("trail", "wayfinder", 3);

        final String key;
        final String instrument;
        final int threshold;
        final Item echo;
        final Item tool;
        Achievement achievement;

        Route(String key, String instrument, int threshold) {
            this.key = key;
            this.instrument = instrument;
            this.threshold = threshold;
            echo = named(key + "_echo", new Item());
            tool = named(instrument, new Relic(this));
        }
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        instance = this;
        GameRegistry.registerItem(JOURNAL, "journal");
        for (Route route : Route.values()) {
            GameRegistry.registerItem(route.echo, route.key + "_echo");
            GameRegistry.registerItem(route.tool, route.instrument);
        }
        GameRegistry.addShapelessRecipe(new ItemStack(JOURNAL), Items.book, Items.paper);
        GameRegistry.addRecipe(new ItemStack(Route.VEIN.tool), " G ", "IEI", " S ",
                'G', Blocks.glass_pane, 'I', Items.iron_ingot, 'E', Route.VEIN.echo, 'S', Items.stick);
        GameRegistry.addRecipe(new ItemStack(Route.LEAF.tool), "SS ", "LEL", " I ",
                'S', Items.wheat_seeds, 'L', Blocks.leaves, 'E', Route.LEAF.echo, 'I', Items.gold_ingot);
        GameRegistry.addRecipe(new ItemStack(Route.TIDE.tool), " S ", "GEG", " P ",
                'S', Items.string, 'G', Blocks.glass, 'E', Route.TIDE.echo, 'P', Items.gold_ingot);
        GameRegistry.addRecipe(new ItemStack(Route.EMBER.tool), " I ", "GEG", " O ",
                'I', Items.iron_ingot, 'G', Blocks.glass, 'E', Route.EMBER.echo, 'O', Blocks.obsidian);
        GameRegistry.addRecipe(new ItemStack(Route.VOID.tool), "EPC", " R ", "CPE",
                'E', Route.VOID.echo, 'P', Items.ender_pearl, 'C', Blocks.end_stone, 'R', Items.emerald);
        GameRegistry.addRecipe(new ItemStack(Route.TRAIL.tool), " I ", "CEC", " R ",
                'I', Items.iron_ingot, 'C', Items.compass, 'E', Route.TRAIL.echo, 'R', Items.redstone);

        introduction = award("journal", JOURNAL, null, 0, 0);
        firstEcho = award("first_echo", Route.VEIN.echo, introduction, 0, -2);
        Achievement[] entries = new Achievement[Route.values().length + 3];
        entries[0] = introduction;
        entries[1] = firstEcho;
        int index = 2;
        for (Route route : Route.values()) {
            route.achievement = award(route.key, route.tool, firstEcho, (index - 2) * 2 - 5, -4);
            entries[index++] = route.achievement;
        }
        allPages = award("complete", JOURNAL, firstEcho, 0, -6);
        entries[index] = allPages;
        AchievementPage.registerAchievementPage(new AchievementPage("Echo / 回响", entries));
        FMLCommonHandler.instance().bus().register(this);
        MinecraftForge.EVENT_BUS.register(this);
        GameRegistry.registerWorldGenerator(new Cairns(), 5);
    }

    private static Item named(String name, Item item) {
        return item.setUnlocalizedName(ID + "." + name).setTextureName(ID + ":" + name).setCreativeTab(CreativeTabs.tabTools);
    }

    private static Achievement award(String key, Item item, Achievement parent, int x, int y) {
        return new Achievement("achievement.echo." + key, "echo." + key, x, y, item, parent).registerStat();
    }

    @SubscribeEvent
    public void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!eligible(event.player)) return;
        Item item = event.crafting.getItem();
        if (item == Item.getItemFromBlock(Blocks.crafting_table)) discover(event.player);
        if (item == JOURNAL && !data(event.player).getBoolean("journal")) introduce(event.player);
        for (Route route : Route.values()) {
            if (item != route.tool || data(event.player).getBoolean(route.key + "_crafted")) continue;
            data(event.player).setBoolean(route.key + "_crafted", true);
            say(event.player, "echo.journal.crafted", tip(route, "use"));
        }
    }

    @SubscribeEvent
    public void ticks(TickEvent.PlayerTickEvent event) {
        EntityPlayer player = event.player;
        if (event.phase != TickEvent.Phase.END || player.ticksExisted % 40 != 0 || !eligible(player)) return;
        if (player.ticksExisted >= 440) discover(player);
        int x = MathHelper.floor_double(player.posX);
        int y = MathHelper.floor_double(player.posY);
        int z = MathHelper.floor_double(player.posZ);
        if (player.dimension == 0 && player.onGround && player.worldObj.canBlockSeeTheSky(x, y + 1, z)) {
            NBTTagCompound progress = data(player);
            NBTTagCompound crossed = progress.getCompoundTag("trail_regions");
            String area = (x >> 7) + "," + (z >> 7);
            if (!crossed.getBoolean(area)) {
                crossed.setBoolean(area, true);
                progress.setTag("trail_regions", crossed);
                advance(player, Route.TRAIL, 1);
            }
        }
        if (player.dimension == 0 && player.isInWater() && y < 55) {
            String water = (x >> 3) + "," + (y >> 3) + "," + (z >> 3);
            NBTTagCompound progress = data(player);
            if (!water.equals(progress.getString("last_dive"))) {
                progress.setString("last_dive", water);
                advance(player, Route.TIDE, 1);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void broke(BlockEvent.BreakEvent event) {
        EntityPlayer player = event.getPlayer();
        if (!eligible(player)) return;
        Block block = event.block;
        if (player.dimension == 0 && event.y < 64 && ore(block)) {
            advance(player, Route.VEIN, block == Blocks.diamond_ore || block == Blocks.emerald_ore ? 3 : 1);
        } else if (player.dimension == 0 && (block instanceof BlockCrops && event.blockMetadata >= 7
                || block == Blocks.pumpkin || block == Blocks.melon_block)) {
            advance(player, Route.LEAF, 1);
        } else if (player.dimension == -1 && (block == Blocks.quartz_ore || block == Blocks.glowstone)) {
            advance(player, Route.EMBER, 1);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void killed(LivingDeathEvent event) {
        Entity killer = event.source.getEntity();
        if (!(killer instanceof EntityPlayer) || !eligible((EntityPlayer) killer)) return;
        EntityPlayer player = (EntityPlayer) killer;
        if (player.dimension == -1 && event.entityLiving instanceof EntityBlaze) advance(player, Route.EMBER, 3);
        else if (event.entityLiving instanceof EntityWither) advance(player, Route.EMBER, 15);
        else if (player.dimension == 1 && event.entityLiving instanceof EntityEnderman) advance(player, Route.VOID, 2);
    }

    static NBTTagCompound data(EntityPlayer player) {
        NBTTagCompound entity = player.getEntityData();
        NBTTagCompound persistent = entity.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        NBTTagCompound progress = persistent.getCompoundTag(ID);
        persistent.setTag(ID, progress);
        entity.setTag(EntityPlayer.PERSISTED_NBT_TAG, persistent);
        return progress;
    }

    private static boolean eligible(EntityPlayer player) {
        return !player.worldObj.isRemote && !player.isDead && !(player instanceof FakePlayer) && !player.capabilities.isCreativeMode;
    }

    private static void discover(EntityPlayer player) {
        if (data(player).getBoolean("journal")) return;
        if (!player.inventory.hasItemStack(new ItemStack(JOURNAL))) give(player, new ItemStack(JOURNAL));
        introduce(player);
    }

    private static void introduce(EntityPlayer player) {
        data(player).setBoolean("journal", true);
        player.triggerAchievement(instance.introduction);
        say(player, "echo.journal.introduction");
    }

    static void advance(EntityPlayer player, Route route, int points) {
        NBTTagCompound progress = data(player);
        int total = progress.getInteger(route.key) + points;
        progress.setInteger(route.key, total % route.threshold);
        if (total < route.threshold) return;

        discover(player);
        ItemStack reward = new ItemStack(route.echo, total / route.threshold);
        give(player, reward);
        if (!progress.getBoolean(route.key + "_seen")) {
            progress.setBoolean(route.key + "_seen", true);
            player.triggerAchievement(instance.firstEcho);
            say(player, "echo.journal.stage.craft", new ChatComponentTranslation(route.tool.getUnlocalizedName() + ".name"));
            say(player, "echo.legacy.recipe", tip(route, "use"));
        }
    }

    static void complete(EntityPlayer player, Route route) {
        if (!eligible(player)) return;
        NBTTagCompound progress = data(player);
        if (progress.getBoolean(route.key + "_completed")) return;

        progress.setBoolean(route.key + "_completed", true);
        player.triggerAchievement(instance.introduction);
        player.triggerAchievement(instance.firstEcho);
        player.triggerAchievement(route.achievement);
        say(player, "echo.journal.completed", tip(route, "title"));
        for (Route entry : Route.values()) if (!progress.getBoolean(entry.key + "_completed")) return;
        player.triggerAchievement(instance.allPages);
    }

    private static void give(EntityPlayer player, ItemStack stack) {
        if (!player.inventory.addItemStackToInventory(stack) && stack.stackSize > 0) player.dropPlayerItemWithRandomChoice(stack, false);
    }

    static boolean ore(Block block) {
        return block == Blocks.coal_ore || block == Blocks.iron_ore || block == Blocks.gold_ore
                || block == Blocks.lapis_ore || block == Blocks.diamond_ore || block == Blocks.emerald_ore
                || block == Blocks.redstone_ore || block == Blocks.lit_redstone_ore;
    }

    static ChatComponentTranslation tip(Route route, String action) {
        String key = route == Route.VOID && (action.equals("hint") || action.equals("use")) ? "echo.legacy.void." : "echo.journal." + route.key + ".";
        return new ChatComponentTranslation(key + action);
    }

    static void say(EntityPlayer player, String key, Object... values) {
        player.addChatMessage(new ChatComponentTranslation(key, values));
    }

    static void action(EntityPlayer player, String key, Object... values) {
        if (player instanceof net.minecraft.entity.player.EntityPlayerMP) {
            ((net.minecraft.entity.player.EntityPlayerMP) player).playerNetServerHandler.sendPacket(
                    new S02PacketChat(new ChatComponentTranslation(key, values), true));
        }
    }
}

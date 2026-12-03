package dev.echo.bridge16;

import dev.echo.shared.Journey;
import net.minecraft.advancements.Advancement;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.block.CropsBlock;
import net.minecraft.block.NetherWartBlock;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.Feature;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.fml.RegistryObject;

@Mod(Echo.ID)
public final class Echo {
    static final String ID = "surprise2";
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, ID);
    static final RegistryObject<Item> JOURNAL = ITEMS.register("journal", () -> new Relic(null));
    static final RegistryObject<Cairn> CAIRN = FEATURES.register("cairn", Cairn::new);

    enum Route {
        VEIN(Journey.VEIN), LEAF(Journey.LEAF), TIDE(Journey.TIDE), EMBER(Journey.EMBER), VOID(Journey.VOID), TRAIL(Journey.TRAIL);

        final Journey journey;
        final String key;
        final String recipe;
        final int threshold;
        final RegistryObject<Item> echo;
        final RegistryObject<Item> tool;

        Route(Journey journey) {
            this.journey = journey;
            key = journey.key;
            recipe = journey.recipe;
            threshold = journey.threshold;
            echo = ITEMS.register(key + "_echo", () -> new Item(new Item.Properties().tab(ItemGroup.TAB_MISC)));
            tool = ITEMS.register(recipe, () -> new Relic(this));
        }
    }

    public Echo() {
        Route.values();
        ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        FEATURES.register(FMLJavaModLoadingContext.get().getModEventBus());
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::setup);
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, Cairn::addToBiome);
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(Cairn::configure);
    }

    static ResourceLocation id(String path) {
        return new ResourceLocation(ID, path);
    }

    @SubscribeEvent
    public void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity player = (ServerPlayerEntity) event.getPlayer();
        if (!eligible(player)) return;
        if (event.getCrafting().getItem() == Items.CRAFTING_TABLE) discover(player);
        if (event.getCrafting().getItem() == JOURNAL.get() && !data(player).getBoolean("journal")) introduce(player);
        for (Route route : Route.values()) {
            if (event.getCrafting().getItem() != route.tool.get() || data(player).getBoolean(route.key + "_crafted")) continue;
            data(player).putBoolean(route.key + "_crafted", true);
            say(player, "s12.journal.crafted", tip(route, "use"));
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity player = (ServerPlayerEntity) event.player;
        if (player.tickCount % 40 != 0 || !eligible(player)) return;
        if (player.tickCount >= 440) discover(player);
        if (!player.getLevel().dimension().equals(World.OVERWORLD)) return;

        BlockPos pos = player.blockPosition();
        CompoundNBT progress = data(player);
        if (player.isOnGround() && player.getLevel().canSeeSky(pos.above())) {
            CompoundNBT explored = progress.getCompound("trail_regions");
            String region = Journey.region(pos.getX(), pos.getZ());
            if (!explored.getBoolean(region)) {
                explored.putBoolean(region, true);
                progress.put("trail_regions", explored);
                advance(player, Route.TRAIL, 1);
            }
        }
        if (player.isInWater() && pos.getY() < 55) {
            String cell = (pos.getX() >> 3) + "," + (pos.getY() >> 3) + "," + (pos.getZ() >> 3);
            if (!cell.equals(progress.getString("last_dive"))) {
                progress.putString("last_dive", cell);
                advance(player, Route.TIDE, 1);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void broke(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity player = (ServerPlayerEntity) event.getPlayer();
        if (!eligible(player)) return;
        BlockState state = event.getState();
        net.minecraft.block.Block block = state.getBlock();
        net.minecraft.util.RegistryKey<World> dimension = player.getLevel().dimension();
        if (dimension.equals(World.OVERWORLD) && event.getPos().getY() < player.getLevel().getSeaLevel() && ore(state)) {
            if (EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SILK_TOUCH, player.getMainHandItem()) == 0) {
                advance(player, Route.VEIN, block == Blocks.DIAMOND_ORE || block == Blocks.EMERALD_ORE ? 3 : 1);
            }
        } else if (dimension.equals(World.OVERWORLD) && (block instanceof CropsBlock && ((CropsBlock) block).isMaxAge(state)
                || block == Blocks.PUMPKIN || block == Blocks.MELON
                || block == Blocks.NETHER_WART && state.getValue(NetherWartBlock.AGE) == 3)) {
            advance(player, Route.LEAF, 1);
        } else if (dimension.equals(World.NETHER) && (block == Blocks.NETHER_QUARTZ_ORE || block == Blocks.GLOWSTONE || block == Blocks.NETHER_GOLD_ORE)) {
            advance(player, Route.EMBER, 1);
        } else if (dimension.equals(World.END) && block == Blocks.CHORUS_FLOWER) {
            advance(player, Route.VOID, 1);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void fished(ItemFishedEvent event) {
        if (event.getPlayer() instanceof ServerPlayerEntity && eligible((ServerPlayerEntity) event.getPlayer())) {
            advance((ServerPlayerEntity) event.getPlayer(), Route.TIDE, 1);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void killed(LivingDeathEvent event) {
        Entity victim = event.getEntityLiving();
        Entity killer = event.getSource().getEntity();
        if (!(killer instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity player = (ServerPlayerEntity) killer;
        if (!eligible(player)) return;
        EntityType<?> type = victim.getType();
        net.minecraft.util.RegistryKey<World> dimension = player.getLevel().dimension();
        if (type == EntityType.ENDER_DRAGON && dimension.equals(World.END) && !data(player).getBoolean("dragon")) {
            data(player).putBoolean("dragon", true);
            advance(player, Route.VOID, 12);
        } else if (type == EntityType.BLAZE && dimension.equals(World.NETHER)) {
            advance(player, Route.EMBER, 3);
        } else if ((type == EntityType.GUARDIAN || type == EntityType.ELDER_GUARDIAN) && dimension.equals(World.OVERWORLD)) {
            advance(player, Route.TIDE, 2);
        } else if (dimension.equals(World.END) && (type == EntityType.ENDERMAN || type == EntityType.SHULKER)) {
            advance(player, Route.VOID, type == EntityType.SHULKER ? 4 : 2);
        } else if (type == EntityType.WITHER) {
            advance(player, Route.EMBER, 15);
        }
    }

    static boolean ore(BlockState state) {
        return state.is(Blocks.COAL_ORE) || state.is(Blocks.IRON_ORE) || state.is(Blocks.GOLD_ORE)
                || state.is(Blocks.REDSTONE_ORE) || state.is(Blocks.LAPIS_ORE)
                || state.is(Blocks.EMERALD_ORE) || state.is(Blocks.DIAMOND_ORE);
    }

    private static boolean eligible(ServerPlayerEntity player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator() && !(player instanceof FakePlayer);
    }

    static CompoundNBT data(PlayerEntity player) {
        CompoundNBT entity = player.getPersistentData();
        CompoundNBT persistent = entity.getCompound(PlayerEntity.PERSISTED_NBT_TAG);
        CompoundNBT progress = persistent.getCompound(ID);
        entity.put(PlayerEntity.PERSISTED_NBT_TAG, persistent);
        persistent.put(ID, progress);
        return progress;
    }

    private static void discover(ServerPlayerEntity player) {
        if (data(player).getBoolean("journal")) return;
        if (!player.inventory.contains(new ItemStack(JOURNAL.get()))) give(player, new ItemStack(JOURNAL.get()));
        introduce(player);
    }

    private static void introduce(ServerPlayerEntity player) {
        data(player).putBoolean("journal", true);
        unlock(player, "journal");
        award(player, "journal");
        say(player, "s12.journal.introduction");
    }

    static void advance(ServerPlayerEntity player, Route route, int amount) {
        CompoundNBT progress = data(player);
        int total = progress.getInt(route.key) + amount;
        progress.putInt(route.key, total % route.threshold);
        if (total < route.threshold) return;
        discover(player);
        ItemStack reward = new ItemStack(route.echo.get(), total / route.threshold);
        give(player, reward.copy());
        action(player, "s12.echo.found", reward.getDisplayName());
        if (!progress.getBoolean(route.key + "_seen")) {
            progress.putBoolean(route.key + "_seen", true);
            unlock(player, route.recipe);
            if (route == Route.VOID) unlock(player, "spindle_city");
            award(player, "first_echo");
            say(player, route.journey.translation("unlocked"));
        }
    }

    static void complete(ServerPlayerEntity player, Route route) {
        if (!eligible(player)) return;
        CompoundNBT progress = data(player);
        if (progress.getBoolean(route.key + "_completed")) return;
        progress.putBoolean(route.key + "_completed", true);
        award(player, "journal");
        award(player, "first_echo");
        award(player, route.key);
        say(player, "s12.journal.completed", tip(route, "title"));
        for (Route page : Route.values()) if (!progress.getBoolean(page.key + "_completed")) return;
        award(player, "complete");
    }

    private static void give(ServerPlayerEntity player, ItemStack stack) {
        if (!player.inventory.add(stack) && !stack.isEmpty()) player.drop(stack, false);
    }

    private static void unlock(ServerPlayerEntity player, String recipe) {
        player.awardRecipesByKey(new ResourceLocation[] {id(recipe)});
    }

    private static void award(ServerPlayerEntity player, String path) {
        Advancement goal = player.getLevel().getServer().getAdvancements().getAdvancement(id(path));
        if (goal != null) player.getAdvancements().award(goal, "earned");
    }

    static TranslationTextComponent tip(Route route, String message) {
        return new TranslationTextComponent(route.journey.translation(message));
    }

    static void say(ServerPlayerEntity player, String key, Object... args) {
        player.displayClientMessage(new TranslationTextComponent(key, args), false);
    }

    static void action(ServerPlayerEntity player, String key, Object... args) {
        player.displayClientMessage(new TranslationTextComponent(key, args), true);
    }
}

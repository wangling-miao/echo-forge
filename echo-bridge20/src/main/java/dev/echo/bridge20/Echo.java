package dev.echo.bridge20;

import dev.echo.shared.Journey;
import net.minecraft.advancements.Advancement;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(Echo.ID)
public final class Echo {
    static final String ID = "surprise2";
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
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
            echo = ITEMS.register(key + "_echo", () -> new Item(new Item.Properties()));
            tool = ITEMS.register(recipe, () -> new Relic(this));
        }
    }

    public Echo() {
        Route.values();
        ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        FEATURES.register(FMLJavaModLoadingContext.get().getModEventBus());
        TABS.register("echo", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.surprise2.echo"))
                .icon(() -> new ItemStack(JOURNAL.get()))
                .displayItems((parameters, output) -> {
                    output.accept(JOURNAL.get());
                    for (Route route : Route.values()) {
                        output.accept(route.echo.get());
                        output.accept(route.tool.get());
                    }
                }).build());
        TABS.register(FMLJavaModLoadingContext.get().getModEventBus());
        MinecraftForge.EVENT_BUS.register(this);
    }


    static ResourceLocation id(String path) {
        return new ResourceLocation(ID, path);
    }

    @SubscribeEvent
    public void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer)) return;
        ServerPlayer player = (ServerPlayer) event.getEntity();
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
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer)) return;
        ServerPlayer player = (ServerPlayer) event.player;
        if (player.tickCount % 40 != 0 || !eligible(player)) return;
        if (player.tickCount >= 440) discover(player);
        if (!player.serverLevel().dimension().equals(Level.OVERWORLD)) return;

        BlockPos pos = player.blockPosition();
        CompoundTag progress = data(player);
        if (player.onGround() && player.serverLevel().canSeeSky(pos.above())) {
            CompoundTag explored = progress.getCompound("trail_regions");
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
        if (!(event.getPlayer() instanceof ServerPlayer)) return;
        ServerPlayer player = (ServerPlayer) event.getPlayer();
        if (!eligible(player)) return;
        BlockState state = event.getState();
        net.minecraft.world.level.block.Block block = state.getBlock();
        net.minecraft.resources.ResourceKey<Level> dimension = player.serverLevel().dimension();
        if (dimension.equals(Level.OVERWORLD) && event.getPos().getY() < player.serverLevel().getSeaLevel() && ore(state)) {
            if (EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SILK_TOUCH, player.getMainHandItem()) == 0) {
                advance(player, Route.VEIN, block == Blocks.DIAMOND_ORE || block == Blocks.EMERALD_ORE
                        || block == Blocks.DEEPSLATE_DIAMOND_ORE || block == Blocks.DEEPSLATE_EMERALD_ORE ? 3 : 1);
            }
        } else if (dimension.equals(Level.OVERWORLD) && (block instanceof CropBlock && ((CropBlock) block).isMaxAge(state)
                || block == Blocks.PUMPKIN || block == Blocks.MELON
                || block == Blocks.NETHER_WART && state.getValue(NetherWartBlock.AGE) == 3)) {
            advance(player, Route.LEAF, 1);
        } else if (dimension.equals(Level.NETHER) && (block == Blocks.NETHER_QUARTZ_ORE || block == Blocks.GLOWSTONE || block == Blocks.NETHER_GOLD_ORE)) {
            advance(player, Route.EMBER, 1);
        } else if (dimension.equals(Level.END) && block == Blocks.CHORUS_FLOWER) {
            advance(player, Route.VOID, 1);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void fished(ItemFishedEvent event) {
        if (event.getEntity() instanceof ServerPlayer && eligible((ServerPlayer) event.getEntity())) {
            advance((ServerPlayer) event.getEntity(), Route.TIDE, 1);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void killed(LivingDeathEvent event) {
        Entity victim = event.getEntity();
        Entity killer = event.getSource().getEntity();
        if (!(killer instanceof ServerPlayer)) return;
        ServerPlayer player = (ServerPlayer) killer;
        if (!eligible(player)) return;
        EntityType<?> type = victim.getType();
        net.minecraft.resources.ResourceKey<Level> dimension = player.serverLevel().dimension();
        if (type == EntityType.ENDER_DRAGON && dimension.equals(Level.END) && !data(player).getBoolean("dragon")) {
            data(player).putBoolean("dragon", true);
            advance(player, Route.VOID, 12);
        } else if (type == EntityType.BLAZE && dimension.equals(Level.NETHER)) {
            advance(player, Route.EMBER, 3);
        } else if ((type == EntityType.GUARDIAN || type == EntityType.ELDER_GUARDIAN) && dimension.equals(Level.OVERWORLD)) {
            advance(player, Route.TIDE, 2);
        } else if (dimension.equals(Level.END) && (type == EntityType.ENDERMAN || type == EntityType.SHULKER)) {
            advance(player, Route.VOID, type == EntityType.SHULKER ? 4 : 2);
        } else if (type == EntityType.WITHER) {
            advance(player, Route.EMBER, 15);
        }
    }

    static boolean ore(BlockState state) {
        return state.is(Blocks.COAL_ORE) || state.is(Blocks.IRON_ORE) || state.is(Blocks.GOLD_ORE)
                || state.is(Blocks.REDSTONE_ORE) || state.is(Blocks.LAPIS_ORE)
                || state.is(Blocks.EMERALD_ORE) || state.is(Blocks.DIAMOND_ORE)
                || state.is(Blocks.COPPER_ORE) || state.is(Blocks.DEEPSLATE_COAL_ORE)
                || state.is(Blocks.DEEPSLATE_IRON_ORE) || state.is(Blocks.DEEPSLATE_COPPER_ORE)
                || state.is(Blocks.DEEPSLATE_GOLD_ORE) || state.is(Blocks.DEEPSLATE_REDSTONE_ORE)
                || state.is(Blocks.DEEPSLATE_LAPIS_ORE) || state.is(Blocks.DEEPSLATE_EMERALD_ORE)
                || state.is(Blocks.DEEPSLATE_DIAMOND_ORE);
    }

    private static boolean eligible(ServerPlayer player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator() && !(player instanceof FakePlayer);
    }

    static CompoundTag data(Player player) {
        CompoundTag entity = player.getPersistentData();
        CompoundTag persistent = entity.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag progress = persistent.getCompound(ID);
        entity.put(Player.PERSISTED_NBT_TAG, persistent);
        persistent.put(ID, progress);
        return progress;
    }

    private static void discover(ServerPlayer player) {
        if (data(player).getBoolean("journal")) return;
        if (!player.getInventory().contains(new ItemStack(JOURNAL.get()))) give(player, new ItemStack(JOURNAL.get()));
        introduce(player);
    }

    private static void introduce(ServerPlayer player) {
        data(player).putBoolean("journal", true);
        unlock(player, "journal");
        award(player, "journal");
        say(player, "s12.journal.introduction");
    }

    static void advance(ServerPlayer player, Route route, int amount) {
        CompoundTag progress = data(player);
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

    static void complete(ServerPlayer player, Route route) {
        if (!eligible(player)) return;
        CompoundTag progress = data(player);
        if (progress.getBoolean(route.key + "_completed")) return;
        progress.putBoolean(route.key + "_completed", true);
        award(player, "journal");
        award(player, "first_echo");
        award(player, route.key);
        say(player, "s12.journal.completed", tip(route, "title"));
        for (Route page : Route.values()) if (!progress.getBoolean(page.key + "_completed")) return;
        award(player, "complete");
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack) && !stack.isEmpty()) player.drop(stack, false);
    }

    private static void unlock(ServerPlayer player, String recipe) {
        player.awardRecipesByKey(new ResourceLocation[] {id(recipe)});
    }

    private static void award(ServerPlayer player, String path) {
        Advancement goal = player.serverLevel().getServer().getAdvancements().getAdvancement(id(path));
        if (goal != null) player.getAdvancements().award(goal, "earned");
    }

    static Component tip(Route route, String message) {
        return Component.translatable(route.journey.translation(message));
    }

    static void say(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args), false);
    }

    static void action(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args), true);
    }
}

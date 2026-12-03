package dev.echo.current;

import java.util.List;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(Echo.ID)
public final class Echo {
    static final String ID = "surprise2";
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    static final RegistryObject<Item> JOURNAL = ITEMS.register("journal", () -> new Relic("journal", null));

    enum Route {
        VEIN("vein", "lens", 6), LEAF("leaf", "grove", 8), TIDE("tide", "talisman", 3),
        EMBER("ember", "vessel", 5), VOID("void", "spindle", 4), TRAIL("trail", "wayfinder", 3);

        final String key;
        final String recipe;
        final int threshold;
        final RegistryObject<Item> echo;
        final RegistryObject<Item> tool;

        Route(String key, String recipe, int threshold) {
            this.key = key;
            this.recipe = recipe;
            this.threshold = threshold;
            String echoName = key + "_echo";
            echo = ITEMS.register(echoName, () -> new Item(properties(echoName)));
            tool = ITEMS.register(recipe, () -> new Relic(recipe, this));
        }
    }

    public Echo(FMLJavaModLoadingContext context) {
        Route.values();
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
        ITEMS.register(context.getModBusGroup());
        TABS.register(context.getModBusGroup());
        PlayerEvent.ItemCraftedEvent.BUS.addListener(Echo::crafted);
        TickEvent.PlayerTickEvent.Post.BUS.addListener(Echo::tick);
        BlockEvent.BreakEvent.BUS.addListener(Echo::broke);
        ItemFishedEvent.BUS.addListener(Echo::fished);
        LivingDeathEvent.BUS.addListener(Echo::killed);
        Cairns.register();
    }

    static Item.Properties properties(String name) {
        return new Item.Properties().setId(ITEMS.key(name));
    }

    static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath(ID, name);
    }

    private static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !eligible(player)) return;
        if (event.getCrafting().is(Items.CRAFTING_TABLE)) discover(player);
        if (event.getCrafting().is(JOURNAL.get()) && !data(player).getBooleanOr("journal", false)) introduce(player);
        for (Route route : Route.values()) {
            if (!event.getCrafting().is(route.tool.get()) || data(player).getBooleanOr(route.key + "_crafted", false)) continue;
            data(player).putBoolean(route.key + "_crafted", true);
            say(player, "s12.journal.crafted", tip(route, "use"));
        }
    }

    private static void tick(TickEvent.PlayerTickEvent.Post event) {
        if (!(event.player() instanceof ServerPlayer player) || player.tickCount % 40 != 0 || !eligible(player)) return;
        if (player.tickCount >= 440) discover(player);
        if (player.level().dimension() != Level.OVERWORLD) return;

        BlockPos pos = player.blockPosition();
        CompoundTag progress = data(player);
        if (player.onGround() && player.level().canSeeSky(pos.above())) {
            CompoundTag explored = progress.getCompoundOrEmpty("trail_regions");
            String region = (pos.getX() >> 7) + "," + (pos.getZ() >> 7);
            if (!explored.getBooleanOr(region, false)) {
                explored.putBoolean(region, true);
                progress.put("trail_regions", explored);
                advance(player, Route.TRAIL, 1);
            }
        }
        if (player.isInWater() && pos.getY() < 55) {
            String cell = (pos.getX() >> 3) + "," + (pos.getY() >> 3) + "," + (pos.getZ() >> 3);
            if (!cell.equals(progress.getStringOr("last_dive", ""))) {
                progress.putString("last_dive", cell);
                advance(player, Route.TIDE, 1);
            }
        }
    }

    private static void broke(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !eligible(player)) return;
        BlockState state = event.getState();
        Block block = state.getBlock();
        var dimension = player.level().dimension();
        if (dimension == Level.OVERWORLD && event.getPos().getY() < player.level().getSeaLevel() && ore(state)) {
            var enchantments = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
            if (EnchantmentHelper.getItemEnchantmentLevel(enchantments.getOrThrow(Enchantments.SILK_TOUCH), player.getMainHandItem()) == 0) {
                boolean gem = block == Blocks.DIAMOND_ORE || block == Blocks.DEEPSLATE_DIAMOND_ORE
                        || block == Blocks.EMERALD_ORE || block == Blocks.DEEPSLATE_EMERALD_ORE;
                advance(player, Route.VEIN, gem ? 3 : 1);
            }
        } else if (dimension == Level.OVERWORLD && (block instanceof CropBlock crop && crop.isMaxAge(state)
                || block == Blocks.PUMPKIN || block == Blocks.MELON
                || block == Blocks.NETHER_WART && state.getValue(NetherWartBlock.AGE) == 3)) {
            advance(player, Route.LEAF, 1);
        } else if (dimension == Level.NETHER && (block == Blocks.NETHER_QUARTZ_ORE || block == Blocks.GLOWSTONE || block == Blocks.NETHER_GOLD_ORE)) {
            advance(player, Route.EMBER, 1);
        } else if (dimension == Level.END && block == Blocks.CHORUS_FLOWER) {
            advance(player, Route.VOID, 1);
        }
    }

    private static void fished(ItemFishedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && eligible(player)) advance(player, Route.TIDE, 1);
    }

    private static void killed(LivingDeathEvent event) {
        var victim = event.getEntity();
        if (victim instanceof EnderDragon && victim.level().dimension() == Level.END && !victim.level().isClientSide()) {
            for (Player p : victim.level().players()) {
                if (p instanceof ServerPlayer player && eligible(player) && player.distanceToSqr(victim) < 160 * 160
                        && !data(player).getBooleanOr("dragon", false)) {
                    data(player).putBoolean("dragon", true);
                    advance(player, Route.VOID, 12);
                }
            }
        } else if (event.getSource().getEntity() instanceof ServerPlayer player && eligible(player)) {
            if (victim instanceof Blaze && player.level().dimension() == Level.NETHER) advance(player, Route.EMBER, 3);
            else if (victim instanceof Guardian && player.level().dimension() == Level.OVERWORLD) advance(player, Route.TIDE, 2);
            else if (player.level().dimension() == Level.END && (victim instanceof Enderman || victim instanceof Shulker)) {
                advance(player, Route.VOID, victim instanceof Shulker ? 4 : 2);
            } else if (victim instanceof WitherBoss) advance(player, Route.EMBER, 15);
        }
    }

    static boolean ore(BlockState state) {
        Block block = state.getBlock();
        return block == Blocks.COAL_ORE || block == Blocks.DEEPSLATE_COAL_ORE
                || block == Blocks.IRON_ORE || block == Blocks.DEEPSLATE_IRON_ORE
                || block == Blocks.COPPER_ORE || block == Blocks.DEEPSLATE_COPPER_ORE
                || block == Blocks.GOLD_ORE || block == Blocks.DEEPSLATE_GOLD_ORE
                || block == Blocks.REDSTONE_ORE || block == Blocks.DEEPSLATE_REDSTONE_ORE
                || block == Blocks.LAPIS_ORE || block == Blocks.DEEPSLATE_LAPIS_ORE
                || block == Blocks.EMERALD_ORE || block == Blocks.DEEPSLATE_EMERALD_ORE
                || block == Blocks.DIAMOND_ORE || block == Blocks.DEEPSLATE_DIAMOND_ORE;
    }

    private static boolean eligible(ServerPlayer player) {
        return player.connection != null && player.isAlive() && !player.isCreative() && !player.isSpectator();
    }

    static CompoundTag data(Player player) {
        CompoundTag entity = player.getPersistentData();
        CompoundTag persistent = entity.getCompoundOrEmpty(ServerPlayer.PERSISTED_NBT_TAG);
        CompoundTag progress = persistent.getCompoundOrEmpty(ID);
        entity.put(ServerPlayer.PERSISTED_NBT_TAG, persistent);
        persistent.put(ID, progress);
        return progress;
    }

    private static void discover(ServerPlayer player) {
        if (data(player).getBooleanOr("journal", false)) return;
        if (!player.getInventory().contains(stack -> stack.is(JOURNAL.get()))) give(player, new ItemStack(JOURNAL.get()));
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
        int total = progress.getIntOr(route.key, 0) + amount;
        progress.putInt(route.key, total % route.threshold);
        if (total < route.threshold) return;

        discover(player);
        ItemStack reward = new ItemStack(route.echo.get(), total / route.threshold);
        give(player, reward.copy());
        action(player, "s12.echo.found", reward.getDisplayName());
        if (!progress.getBooleanOr(route.key + "_seen", false)) {
            progress.putBoolean(route.key + "_seen", true);
            unlock(player, route.recipe);
            if (route == Route.VOID) unlock(player, "spindle_city");
            award(player, "first_echo");
            say(player, "s12.journal." + route.key + ".unlocked");
        }
    }

    static void complete(ServerPlayer player, Route route) {
        if (!eligible(player)) return;
        CompoundTag progress = data(player);
        if (progress.getBooleanOr(route.key + "_completed", false)) return;

        progress.putBoolean(route.key + "_completed", true);
        award(player, "journal");
        award(player, "first_echo");
        award(player, route.key);
        say(player, "s12.journal.completed", tip(route, "title"));
        for (Route page : Route.values()) if (!progress.getBooleanOr(page.key + "_completed", false)) return;
        award(player, "complete");
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.addItem(stack) && !stack.isEmpty()) {
            player.spawnAtLocation(player.level(), stack);
        }
    }

    private static void unlock(ServerPlayer player, String recipe) {
        player.awardRecipesByKey(List.of(ResourceKey.create(Registries.RECIPE, id(recipe))));
    }

    private static void award(ServerPlayer player, String path) {
        AdvancementHolder goal = player.level().getServer().getAdvancements().get(id(path));
        if (goal != null) player.getAdvancements().award(goal, "earned");
    }

    static Component tip(Route route, String message) {
        return Component.translatable("s12.journal." + route.key + "." + message);
    }

    static void say(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable(key, args));
    }

    static void action(ServerPlayer player, String key, Object... args) {
        player.connection.send(new ClientboundSetActionBarTextPacket(Component.translatable(key, args)));
    }
}

package dev.echo.current;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraftforge.event.ForgeEventFactory;

import static dev.echo.current.Echo.Route;

final class Relic extends Item {
    private final Route route;

    Relic(String name, Route route) {
        super(Echo.properties(name).stacksTo(1));
        this.route = route;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (route == Route.LEAF || route == Route.VOID) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;

        ItemStack stack = player.getItemInHand(hand);
        if (route == null) {
            journal(server, stack);
            return InteractionResult.SUCCESS;
        }
        if (route == Route.TRAIL) {
            navigate(server, stack);
            return InteractionResult.SUCCESS;
        }
        if (!canUse(server)) return InteractionResult.FAIL;

        switch (route) {
            case VEIN -> {
                if (!survey(server)) return InteractionResult.FAIL;
            }
            case TIDE -> {
                if (!server.isInWater()) {
                    Echo.action(server, "echo.talisman.dry");
                    return InteractionResult.FAIL;
                }
                server.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 1300));
                server.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 1300));
            }
            case EMBER -> {
                server.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 900));
                server.addEffect(new MobEffectInstance(MobEffects.HASTE, 600, 1));
            }
            default -> { return InteractionResult.PASS; }
        }
        finish(server, stack);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (route != Route.LEAF && route != Route.VOID) return InteractionResult.PASS;
        if (!(context.getPlayer() instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
        if (!canUse(server)) return InteractionResult.FAIL;

        boolean used = route == Route.LEAF ? tend(server, context) : weave(server, context);
        if (!used) {
            Echo.action(server, route == Route.LEAF ? "echo.grove.empty" : "echo.spindle.empty");
            return InteractionResult.FAIL;
        }
        finish(server, context.getItemInHand());
        return InteractionResult.SUCCESS;
    }

    private static void journal(ServerPlayer player, ItemStack stack) {
        Route[] routes = Route.values();
        int page = Math.floorMod(tag(stack).getIntOr("section", 0), routes.length);
        if (player.isShiftKeyDown()) {
            page = (page + 1) % routes.length;
            int selected = page;
            CustomData.update(DataComponents.CUSTOM_DATA, stack, state -> state.putInt("section", selected));
            Echo.action(player, "echo.journal.turned", page + 1, routes.length);
        }
        Route section = routes[page];
        CompoundTag progress = Echo.data(player);
        Echo.say(player, "echo.journal.heading", page + 1, routes.length, Echo.tip(section, "title"));
        if (progress.getBooleanOr(section.key + "_completed", false)) {
            Echo.say(player, "echo.journal.stage.done");
            player.sendSystemMessage(Echo.tip(section, "use"));
        } else if (player.getInventory().contains(item -> item.is(section.tool.get()))) {
            Echo.say(player, "echo.journal.stage.use");
            player.sendSystemMessage(Echo.tip(section, "use"));
        } else if (progress.getBooleanOr(section.key + "_seen", false) || player.getInventory().contains(item -> item.is(section.echo.get()))) {
            Echo.say(player, "echo.journal.stage.craft", new ItemStack(section.tool.get()).getDisplayName());
            player.sendSystemMessage(Echo.tip(section, "unlocked"));
        } else {
            Echo.say(player, "echo.journal.stage.find");
            player.sendSystemMessage(Echo.tip(section, "hint"));
        }
        Echo.say(player, "echo.journal.progress", progress.getIntOr(section.key, 0), section.threshold);
        Echo.say(player, "echo.journal.navigation", (page + 1) % routes.length + 1);
    }

    private boolean canUse(ServerPlayer player) {
        if (player.isSpectator()) return false;
        if (player.isCreative() || player.getInventory().contains(item -> item.is(route.echo.get()))) return true;
        Echo.action(player, "echo.tool.empty", new ItemStack(route.echo.get()).getDisplayName());
        return false;
    }

    private void finish(ServerPlayer player, ItemStack tool) {
        if (!player.isCreative()) {
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                ItemStack stack = player.getInventory().getItem(slot);
                if (!stack.is(route.echo.get())) continue;
                stack.shrink(1);
                break;
            }
        }
        player.getCooldowns().addCooldown(tool, 24);
        Echo.complete(player, route);
    }

    private static void navigate(ServerPlayer player, ItemStack stack) {
        if (player.isSpectator()) return;
        String dimension = player.level().dimension().identifier().toString();
        BlockPos position = player.blockPosition();
        if (player.isShiftKeyDown()) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, state -> {
                state.putLong("waymark", position.asLong());
                state.putString("waymark_dimension", dimension);
            });
            Echo.action(player, "echo.wayfinder.bound");
            return;
        }
        CompoundTag state = tag(stack);
        if (!state.contains("waymark")) {
            Echo.action(player, "echo.wayfinder.unbound");
            return;
        }
        if (!dimension.equals(state.getStringOr("waymark_dimension", ""))) {
            Echo.action(player, "echo.wayfinder.dimension");
            return;
        }
        BlockPos delta = BlockPos.of(state.getLongOr("waymark", 0)).subtract(position);
        double distance = Math.sqrt(delta.distSqr(BlockPos.ZERO));
        if (distance < 4) {
            Echo.action(player, "echo.wayfinder.arrived");
            return;
        }
        Echo.action(player, "echo.wayfinder.direction", direction(delta), (int) Math.ceil(distance));
        Echo.complete(player, Route.TRAIL);
    }

    private static boolean survey(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos center = player.blockPosition().above();
        BlockPos best = null;
        double closest = 100;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-8, -7, -8), center.offset(8, 7, 8))) {
            double distance = pos.distSqr(center);
            if (distance >= closest || !level.hasChunkAt(pos)) continue;

            var state = level.getBlockState(pos);
            if (Echo.ore(state) || state.is(Blocks.NETHER_QUARTZ_ORE)) {
                closest = distance;
                best = pos.immutable();
            }
        }
        if (best == null) {
            Echo.action(player, "echo.lens.empty");
            return false;
        }
        Echo.action(player, "echo.lens.hit", direction(best.subtract(center)), (int) Math.ceil(Math.sqrt(closest)));
        return true;
    }

    private static boolean tend(ServerPlayer player, UseOnContext context) {
        ServerLevel level = player.level();
        BlockPos origin = context.getClickedPos();
        int grown = 0;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-2, -1, -2), origin.offset(2, 1, 2))) {
            if (grown >= 12) break;
            if (!level.hasChunkAt(pos) || !player.mayInteract(level, pos)) continue;

            var state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof CropBlock crop) || crop.isMaxAge(state)) continue;
            int allowed = ForgeEventFactory.onApplyBonemeal(player, level, pos, state, ItemStack.EMPTY);
            if (allowed < 0) continue;
            if (allowed == 0 && level.getBlockState(pos) == state) crop.growCrops(level, pos, state);
            if (level.getBlockState(pos) != state) {
                grown++;
                level.levelEvent(2005, pos, 0);
            }
        }
        return grown > 0;
    }

    private static boolean weave(ServerPlayer player, UseOnContext context) {
        ItemStack material = player.getOffhandItem();
        if (context.getHand() != InteractionHand.MAIN_HAND || !(material.getItem() instanceof BlockItem blockItem)) return false;

        Block block = blockItem.getBlock();
        if (block != Blocks.COBBLESTONE && block != Blocks.STONE && block != Blocks.STONE_BRICKS
                && block != Blocks.OAK_PLANKS && block != Blocks.SPRUCE_PLANKS && block != Blocks.BIRCH_PLANKS
                && block != Blocks.GLASS && block != Blocks.NETHER_BRICKS && block != Blocks.END_STONE_BRICKS
                && block != Blocks.PURPUR_BLOCK && block != Blocks.QUARTZ_BLOCK && block != Blocks.SANDSTONE) return false;

        ServerLevel level = player.level();
        BlockPos previous = context.getClickedPos();
        Direction face = context.getClickedFace();
        if (level.getBlockState(previous).canBeReplaced()) return false;
        int count = 0;
        while (!material.isEmpty() && count < 5) {
            BlockPos pos = previous.relative(face);
            if (!level.hasChunkAt(pos) || !level.isEmptyBlock(pos) || !player.mayInteract(level, pos)) break;
            var location = net.minecraft.world.phys.Vec3.atCenterOf(previous).add(face.getStepX() * .5, face.getStepY() * .5, face.getStepZ() * .5);
            var click = new net.minecraft.world.phys.BlockHitResult(location, face, previous, false);
            var placement = new UseOnContext(player, InteractionHand.OFF_HAND, click);
            if (!material.useOn(placement).consumesAction() || !level.getBlockState(pos).is(block)) break;
            previous = pos;
            count++;
        }
        return count > 0;
    }

    private static CompoundTag tag(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    private static Component direction(BlockPos delta) {
        return Component.translatable("echo.direction." + Direction.getNearest(delta, Direction.NORTH).getName());
    }
}

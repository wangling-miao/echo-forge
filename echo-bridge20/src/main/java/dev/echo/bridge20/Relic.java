package dev.echo.bridge20;

import java.util.List;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.event.ForgeEventFactory;

import static dev.echo.bridge20.Echo.Route;

final class Relic extends Item {
    private final Route route;

    Relic(Route route) {
        super(new Item.Properties().stacksTo(1));
        this.route = route;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag tooltipFlag) {
        lines.add(Component.translatable(getDescriptionId() + ".tip"));
        if (route != null && route != Route.TRAIL) {
            lines.add(Component.translatable("echo.tool.cost", new ItemStack(route.echo.get()).getHoverName()));
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (route == Route.LEAF || route == Route.VOID) return InteractionResultHolder.pass(stack);
        if (!(player instanceof ServerPlayer)) return InteractionResultHolder.success(stack);
        ServerPlayer server = (ServerPlayer) player;

        if (route == null) {
            journal(server, stack);
            return InteractionResultHolder.success(stack);
        }
        if (route == Route.TRAIL) {
            navigate(server, stack);
            return InteractionResultHolder.success(stack);
        }
        if (!canUse(server)) return InteractionResultHolder.fail(stack);

        switch (route) {
            case VEIN:
                if (!survey(server)) return InteractionResultHolder.fail(stack);
                break;
            case TIDE:
                if (!server.isInWater()) {
                    Echo.action(server, "echo.talisman.dry");
                    return InteractionResultHolder.fail(stack);
                }
                server.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 1300));
                server.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 1300));
                break;
            case EMBER:
                server.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 900));
                server.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 600, 1));
                break;
            default:
                return InteractionResultHolder.pass(stack);
        }
        finish(server);
        return InteractionResultHolder.success(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (route != Route.LEAF && route != Route.VOID) return InteractionResult.PASS;
        if (!(context.getPlayer() instanceof ServerPlayer)) return InteractionResult.SUCCESS;
        ServerPlayer server = (ServerPlayer) context.getPlayer();
        if (!canUse(server)) return InteractionResult.FAIL;
        boolean used = route == Route.LEAF ? tend(server, context) : weave(server, context);
        if (!used) {
            Echo.action(server, route == Route.LEAF ? "echo.grove.empty" : "echo.spindle.empty");
            return InteractionResult.FAIL;
        }
        finish(server);
        return InteractionResult.SUCCESS;
    }

    private static void journal(ServerPlayer player, ItemStack stack) {
        Route[] routes = Route.values();
        CompoundTag tag = stack.getOrCreateTag();
        int page = Math.floorMod(tag.getInt("section"), routes.length);
        if (player.isShiftKeyDown()) {
            page = (page + 1) % routes.length;
            tag.putInt("section", page);
            Echo.action(player, "echo.journal.turned", page + 1, routes.length);
        }
        Route section = routes[page];
        CompoundTag progress = Echo.data(player);
        Echo.say(player, "echo.journal.heading", page + 1, routes.length, Echo.tip(section, "title"));
        if (progress.getBoolean(section.key + "_completed")) {
            Echo.say(player, "echo.journal.stage.done");
            player.displayClientMessage(Echo.tip(section, "use"), false);
        } else if (player.getInventory().contains(new ItemStack(section.tool.get()))) {
            Echo.say(player, "echo.journal.stage.use");
            player.displayClientMessage(Echo.tip(section, "use"), false);
        } else if (progress.getBoolean(section.key + "_seen") || player.getInventory().contains(new ItemStack(section.echo.get()))) {
            Echo.say(player, "echo.journal.stage.craft", new ItemStack(section.tool.get()).getHoverName());
            player.displayClientMessage(Echo.tip(section, "unlocked"), false);
        } else {
            Echo.say(player, "echo.journal.stage.find");
            player.displayClientMessage(Echo.tip(section, "hint"), false);
        }
        Echo.say(player, "echo.journal.progress", progress.getInt(section.key), section.threshold);
        Echo.say(player, "echo.journal.navigation", (page + 1) % routes.length + 1);
    }

    private boolean canUse(ServerPlayer player) {
        if (player.isSpectator()) return false;
        if (player.isCreative() || player.getInventory().contains(new ItemStack(route.echo.get()))) return true;
        Echo.action(player, "echo.tool.empty", new ItemStack(route.echo.get()).getHoverName());
        return false;
    }

    private void finish(ServerPlayer player) {
        if (!player.isCreative()) {
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                ItemStack stack = player.getInventory().getItem(slot);
                if (stack.getItem() != route.echo.get()) continue;
                stack.shrink(1);
                break;
            }
        }
        player.getCooldowns().addCooldown(this, 24);
        Echo.complete(player, route);
    }

    private static void navigate(ServerPlayer player, ItemStack stack) {
        if (player.isSpectator()) return;
        CompoundTag tag = stack.getOrCreateTag();
        String dimension = player.serverLevel().dimension().location().toString();
        BlockPos position = player.blockPosition();
        if (player.isShiftKeyDown()) {
            tag.putLong("waymark", position.asLong());
            tag.putString("waymark_dimension", dimension);
            Echo.action(player, "echo.wayfinder.bound");
            return;
        }
        if (!tag.contains("waymark")) {
            Echo.action(player, "echo.wayfinder.unbound");
            return;
        }
        if (!dimension.equals(tag.getString("waymark_dimension"))) {
            Echo.action(player, "echo.wayfinder.dimension");
            return;
        }
        BlockPos delta = BlockPos.of(tag.getLong("waymark")).subtract(position);
        double distance = Math.sqrt(delta.distSqr(BlockPos.ZERO));
        if (distance < 4) {
            Echo.action(player, "echo.wayfinder.arrived");
            return;
        }
        Echo.action(player, "echo.wayfinder.direction", direction(delta), (int) Math.ceil(distance));
        Echo.complete(player, Route.TRAIL);
    }

    private static boolean survey(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos center = player.blockPosition().above();
        BlockPos best = null;
        double closest = 100;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-8, -7, -8), center.offset(8, 7, 8))) {
            double distance = pos.distSqr(center);
            if (distance >= closest || !level.hasChunkAt(pos)) continue;
            net.minecraft.world.level.block.state.BlockState state = level.getBlockState(pos);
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
        ServerLevel level = player.serverLevel();
        BlockPos origin = context.getClickedPos();
        int grown = 0;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-2, -1, -2), origin.offset(2, 1, 2))) {
            if (grown >= 12) break;
            if (!level.hasChunkAt(pos) || !player.mayInteract(level, pos)) continue;

            net.minecraft.world.level.block.state.BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof CropBlock)) continue;
            CropBlock crop = (CropBlock) state.getBlock();
            if (crop.isMaxAge(state)) continue;
            int allowed = ForgeEventFactory.onApplyBonemeal(player, level, pos, state, ItemStack.EMPTY);
            if (allowed < 0) continue;
            if (allowed == 0 && level.getBlockState(pos) == state) crop.performBonemeal(level, level.getRandom(), pos, state);
            if (level.getBlockState(pos) != state) {
                grown++;
                level.levelEvent(2005, pos, 0);
            }
        }
        return grown > 0;
    }

    private static boolean weave(ServerPlayer player, UseOnContext context) {
        ItemStack material = player.getOffhandItem();
        if (context.getHand() != InteractionHand.MAIN_HAND || !(material.getItem() instanceof BlockItem)) return false;
        Block block = ((BlockItem) material.getItem()).getBlock();
        if (block != Blocks.COBBLESTONE && block != Blocks.STONE && block != Blocks.STONE_BRICKS
                && block != Blocks.OAK_PLANKS && block != Blocks.SPRUCE_PLANKS && block != Blocks.BIRCH_PLANKS
                && block != Blocks.GLASS && block != Blocks.NETHER_BRICKS && block != Blocks.END_STONE_BRICKS
                && block != Blocks.PURPUR_BLOCK && block != Blocks.QUARTZ_BLOCK && block != Blocks.SANDSTONE) return false;

        ServerLevel level = player.serverLevel();
        BlockPos previous = context.getClickedPos();
        Direction face = context.getClickedFace();
        if (level.getBlockState(previous).canBeReplaced()) return false;
        int count = 0;
        while (!material.isEmpty() && count < 5) {
            BlockPos pos = previous.relative(face);
            if (!level.hasChunkAt(pos) || !level.isEmptyBlock(pos) || !player.mayInteract(level, pos)) break;
            Vec3 location = Vec3.atCenterOf(previous).add(face.getStepX() * .5, face.getStepY() * .5, face.getStepZ() * .5);
            UseOnContext placement = new UseOnContext(player, InteractionHand.OFF_HAND, new BlockHitResult(location, face, previous, false));
            ItemStack placedStack = player.isCreative() ? material.copy() : material;
            if (!placedStack.useOn(placement).consumesAction() || !level.getBlockState(pos).is(block)) break;
            previous = pos;
            count++;
        }
        return count > 0;
    }

    private static Component direction(BlockPos delta) {
        return Component.translatable("echo.direction." + Direction.getNearest(delta.getX(), delta.getY(), delta.getZ()).getName());
    }
}

package dev.echo.bridge16;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropsBlock;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUseContext;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.util.ActionResult;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.event.ForgeEventFactory;

import static dev.echo.bridge16.Echo.Route;

final class Relic extends Item {
    private final Route route;

    Relic(Route route) {
        super(new Item.Properties().stacksTo(1).tab(ItemGroup.TAB_TOOLS));
        this.route = route;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack stack, World level, List<ITextComponent> lines, ITooltipFlag tooltipFlag) {
        lines.add(new TranslationTextComponent(getDescriptionId() + ".tip"));
        if (route != null && route != Route.TRAIL) {
            lines.add(new TranslationTextComponent("echo.tool.cost", new ItemStack(route.echo.get()).getHoverName()));
        }
    }

    @Override
    public ActionResult<ItemStack> use(World level, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (route == Route.LEAF || route == Route.VOID) return ActionResult.pass(stack);
        if (!(player instanceof ServerPlayerEntity)) return ActionResult.success(stack);
        ServerPlayerEntity server = (ServerPlayerEntity) player;

        if (route == null) {
            journal(server, stack);
            return ActionResult.success(stack);
        }
        if (route == Route.TRAIL) {
            navigate(server, stack);
            return ActionResult.success(stack);
        }
        if (!canUse(server)) return ActionResult.fail(stack);

        switch (route) {
            case VEIN:
                if (!survey(server)) return ActionResult.fail(stack);
                break;
            case TIDE:
                if (!server.isInWater()) {
                    Echo.action(server, "echo.talisman.dry");
                    return ActionResult.fail(stack);
                }
                server.addEffect(new EffectInstance(Effects.WATER_BREATHING, 1300));
                server.addEffect(new EffectInstance(Effects.NIGHT_VISION, 1300));
                break;
            case EMBER:
                server.addEffect(new EffectInstance(Effects.FIRE_RESISTANCE, 900));
                server.addEffect(new EffectInstance(Effects.DIG_SPEED, 600, 1));
                break;
            default:
                return ActionResult.pass(stack);
        }
        finish(server);
        return ActionResult.success(stack);
    }

    @Override
    public ActionResultType useOn(ItemUseContext context) {
        if (route != Route.LEAF && route != Route.VOID) return ActionResultType.PASS;
        if (!(context.getPlayer() instanceof ServerPlayerEntity)) return ActionResultType.SUCCESS;
        ServerPlayerEntity server = (ServerPlayerEntity) context.getPlayer();
        if (!canUse(server)) return ActionResultType.FAIL;
        boolean used = route == Route.LEAF ? tend(server, context) : weave(server, context);
        if (!used) {
            Echo.action(server, route == Route.LEAF ? "echo.grove.empty" : "echo.spindle.empty");
            return ActionResultType.FAIL;
        }
        finish(server);
        return ActionResultType.SUCCESS;
    }

    private static void journal(ServerPlayerEntity player, ItemStack stack) {
        Route[] routes = Route.values();
        CompoundNBT tag = stack.getOrCreateTag();
        int page = Math.floorMod(tag.getInt("section"), routes.length);
        if (player.isShiftKeyDown()) {
            page = (page + 1) % routes.length;
            tag.putInt("section", page);
            Echo.action(player, "echo.journal.turned", page + 1, routes.length);
        }
        Route section = routes[page];
        CompoundNBT progress = Echo.data(player);
        Echo.say(player, "echo.journal.heading", page + 1, routes.length, Echo.tip(section, "title"));
        if (progress.getBoolean(section.key + "_completed")) {
            Echo.say(player, "echo.journal.stage.done");
            player.displayClientMessage(Echo.tip(section, "use"), false);
        } else if (player.inventory.contains(new ItemStack(section.tool.get()))) {
            Echo.say(player, "echo.journal.stage.use");
            player.displayClientMessage(Echo.tip(section, "use"), false);
        } else if (progress.getBoolean(section.key + "_seen") || player.inventory.contains(new ItemStack(section.echo.get()))) {
            Echo.say(player, "echo.journal.stage.craft", new ItemStack(section.tool.get()).getHoverName());
            player.displayClientMessage(Echo.tip(section, "unlocked"), false);
        } else {
            Echo.say(player, "echo.journal.stage.find");
            player.displayClientMessage(Echo.tip(section, "hint"), false);
        }
        Echo.say(player, "echo.journal.progress", progress.getInt(section.key), section.threshold);
        Echo.say(player, "echo.journal.navigation", (page + 1) % routes.length + 1);
    }

    private boolean canUse(ServerPlayerEntity player) {
        if (player.isSpectator()) return false;
        if (player.isCreative() || player.inventory.contains(new ItemStack(route.echo.get()))) return true;
        Echo.action(player, "echo.tool.empty", new ItemStack(route.echo.get()).getHoverName());
        return false;
    }

    private void finish(ServerPlayerEntity player) {
        if (!player.isCreative()) {
            for (int slot = 0; slot < player.inventory.getContainerSize(); slot++) {
                ItemStack stack = player.inventory.getItem(slot);
                if (stack.getItem() != route.echo.get()) continue;
                stack.shrink(1);
                break;
            }
        }
        player.getCooldowns().addCooldown(this, 24);
        Echo.complete(player, route);
    }

    private static void navigate(ServerPlayerEntity player, ItemStack stack) {
        if (player.isSpectator()) return;
        CompoundNBT tag = stack.getOrCreateTag();
        String dimension = player.getLevel().dimension().location().toString();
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

    private static boolean survey(ServerPlayerEntity player) {
        ServerWorld level = player.getLevel();
        BlockPos center = player.blockPosition().above();
        BlockPos best = null;
        double closest = 100;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-8, -7, -8), center.offset(8, 7, 8))) {
            double distance = pos.distSqr(center);
            if (distance >= closest || !level.hasChunkAt(pos)) continue;
            net.minecraft.block.BlockState state = level.getBlockState(pos);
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

    private static boolean tend(ServerPlayerEntity player, ItemUseContext context) {
        ServerWorld level = player.getLevel();
        BlockPos origin = context.getClickedPos();
        int grown = 0;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-2, -1, -2), origin.offset(2, 1, 2))) {
            if (grown >= 12) break;
            if (!level.hasChunkAt(pos) || !level.mayInteract(player, pos)) continue;

            net.minecraft.block.BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof CropsBlock)) continue;
            CropsBlock crop = (CropsBlock) state.getBlock();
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

    private static boolean weave(ServerPlayerEntity player, ItemUseContext context) {
        ItemStack material = player.getOffhandItem();
        if (context.getHand() != Hand.MAIN_HAND || !(material.getItem() instanceof BlockItem)) return false;
        Block block = ((BlockItem) material.getItem()).getBlock();
        if (block != Blocks.COBBLESTONE && block != Blocks.STONE && block != Blocks.STONE_BRICKS
                && block != Blocks.OAK_PLANKS && block != Blocks.SPRUCE_PLANKS && block != Blocks.BIRCH_PLANKS
                && block != Blocks.GLASS && block != Blocks.NETHER_BRICKS && block != Blocks.END_STONE_BRICKS
                && block != Blocks.PURPUR_BLOCK && block != Blocks.QUARTZ_BLOCK && block != Blocks.SANDSTONE) return false;

        ServerWorld level = player.getLevel();
        BlockPos previous = context.getClickedPos();
        Direction face = context.getClickedFace();
        if (level.getBlockState(previous).getMaterial().isReplaceable()) return false;
        int count = 0;
        while (!material.isEmpty() && count < 5) {
            BlockPos pos = previous.relative(face);
            if (!level.hasChunkAt(pos) || !level.isEmptyBlock(pos) || !level.mayInteract(player, pos)) break;
            Vector3d location = Vector3d.atCenterOf(previous).add(face.getStepX() * .5, face.getStepY() * .5, face.getStepZ() * .5);
            ItemUseContext placement = new ItemUseContext(player, Hand.OFF_HAND, new BlockRayTraceResult(location, face, previous, false));
            ItemStack placedStack = player.isCreative() ? material.copy() : material;
            if (!placedStack.useOn(placement).consumesAction() || !level.getBlockState(pos).is(block)) break;
            previous = pos;
            count++;
        }
        return count > 0;
    }

    private static ITextComponent direction(BlockPos delta) {
        return new TranslationTextComponent("echo.direction." + Direction.getNearest(delta.getX(), delta.getY(), delta.getZ()).getName());
    }
}

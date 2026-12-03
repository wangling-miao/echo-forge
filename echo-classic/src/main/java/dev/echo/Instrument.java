package dev.echo;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import static dev.echo.Relics.Route;

final class Instrument extends Item {
    private final Route route;

    Instrument(@Nullable Route route) {
        this.route = route;
        setMaxStackSize(1);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format(getUnlocalizedName() + ".tip"));
        if (route != null && route != Route.TRAIL) {
            tooltip.add(I18n.format("echo.tool.cost", I18n.format(route.echo.getUnlocalizedName() + ".name")));
        }
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (route == Route.LEAF || route == Route.VOID) return new ActionResult<>(EnumActionResult.PASS, stack);
        if (world.isRemote) return new ActionResult<>(EnumActionResult.SUCCESS, stack);

        if (route == null) {
            openJournal(player, stack);
        } else if (route == Route.TRAIL) {
            navigate(player, stack);
        } else if (canUse(player)) {
            switch (route) {
                case VEIN:
                    if (survey((WorldServer) world, player)) finish(player, 36, EnumParticleTypes.ENCHANTMENT_TABLE);
                    break;
                case TIDE:
                    if (player.isInWater()) {
                        player.addPotionEffect(new PotionEffect(MobEffects.WATER_BREATHING, 1300));
                        player.addPotionEffect(new PotionEffect(MobEffects.NIGHT_VISION, 1300));
                        finish(player, 80, EnumParticleTypes.WATER_BUBBLE);
                    } else {
                        status(player, "echo.talisman.dry");
                    }
                    break;
                case EMBER:
                    player.addPotionEffect(new PotionEffect(MobEffects.FIRE_RESISTANCE, 900));
                    player.addPotionEffect(new PotionEffect(MobEffects.HASTE, 600, 1));
                    finish(player, 80, EnumParticleTypes.FLAME);
                    break;
                case DUSK:
                    if (lightHostiles(player)) finish(player, 200, EnumParticleTypes.END_ROD);
                    break;
                default:
                    break;
            }
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
                                      EnumFacing face, float hitX, float hitY, float hitZ) {
        if (route != Route.LEAF && route != Route.VOID) return EnumActionResult.PASS;
        if (world.isRemote) return EnumActionResult.SUCCESS;
        if (!canUse(player)) return EnumActionResult.FAIL;

        WorldServer server = (WorldServer) world;
        if (route == Route.LEAF) {
            int grown = tend(server, player, pos, hand);
            if (grown == 0) {
                status(player, "echo.grove.empty");
                return EnumActionResult.FAIL;
            }
            finish(player, 24, EnumParticleTypes.VILLAGER_HAPPY);
        } else {
            int placed = hand == EnumHand.MAIN_HAND ? weave(server, player, pos, face, hitX, hitY, hitZ) : 0;
            if (placed == 0) {
                status(player, "echo.spindle.empty");
                return EnumActionResult.FAIL;
            }
            finish(player, 15, EnumParticleTypes.PORTAL);
        }
        return EnumActionResult.SUCCESS;
    }

    private static void openJournal(EntityPlayer player, ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }

        List<Route> routes = Route.journalPages();
        int sections = routes.size();
        int page = Math.floorMod(tag.getInteger("section"), sections);
        boolean turned = player.isSneaking();
        if (turned) {
            page = (page + 1) % sections;
            tag.setInteger("section", page);
        }
        Route section = routes.get(page);
        NBTTagCompound progress = Chronicle.data(player);
        if (turned) player.sendStatusMessage(new TextComponentTranslation("echo.journal.turned", page + 1, sections), true);
        player.sendMessage(new TextComponentTranslation("echo.journal.heading", page + 1, sections,
                new TextComponentTranslation("echo.journal." + section.key + ".title")));
        ItemStack instrument = new ItemStack(section.tool);
        if (progress.getBoolean(section.key + "_completed")) {
            player.sendMessage(new TextComponentTranslation("echo.journal.stage.done"));
            player.sendMessage(new TextComponentTranslation("echo.journal." + section.key + ".use"));
        } else if (player.inventory.hasItemStack(instrument)) {
            player.sendMessage(new TextComponentTranslation("echo.journal.stage.use"));
            player.sendMessage(new TextComponentTranslation("echo.journal." + section.key + ".use"));
        } else if (progress.getBoolean(section.key + "_seen") || player.inventory.hasItemStack(new ItemStack(section.echo))) {
            player.sendMessage(new TextComponentTranslation("echo.journal.stage.craft", instrument.getTextComponent()));
            player.sendMessage(new TextComponentTranslation("echo.journal." + section.key + ".unlocked"));
        } else {
            player.sendMessage(new TextComponentTranslation("echo.journal.stage.find"));
            player.sendMessage(new TextComponentTranslation("echo.journal." + section.key + ".hint"));
        }
        if (section != Route.TRAIL || !progress.getBoolean(section.key + "_completed")) {
            player.sendMessage(new TextComponentTranslation("echo.journal.progress", progress.getInteger(section.key), section.threshold));
        }
        if (section == Route.DUSK) {
            player.sendMessage(new TextComponentTranslation("echo.journal.dusk.stamps", Twilight.stamps(player), Twilight.BOSSES.size()));
        }
        int nextPage = (page + 1) % sections + 1;
        player.sendMessage(new TextComponentTranslation("echo.journal.navigation", nextPage));
    }

    private boolean canUse(EntityPlayer player) {
        if (!route.available()) return false;
        if (player.isSpectator() || player.getCooldownTracker().hasCooldown(this)) return false;
        if (player.isCreative() || player.inventory.hasItemStack(new ItemStack(route.echo))) return true;

        status(player, "echo.tool.empty", new TextComponentTranslation(route.echo.getUnlocalizedName() + ".name"));
        return false;
    }

    private void finish(EntityPlayer player, int cooldown, EnumParticleTypes particles) {
        if (!player.isCreative()) {
            player.inventory.clearMatchingItems(route.echo, -1, 1, null);
        }
        player.getCooldownTracker().setCooldown(this, cooldown);
        WorldServer world = (WorldServer) player.world;
        world.spawnParticle(particles, player.posX, player.posY + 0.8, player.posZ, 9, 0.35, 0.4, 0.35, 0.025);
        world.playSound(null, player.posX, player.posY, player.posZ, SoundEvents.BLOCK_NOTE_CHIME, SoundCategory.PLAYERS, 0.42F, 0.95F);
        Chronicle.complete(player, route);
    }

    private static void navigate(EntityPlayer player, ItemStack tool) {
        if (player.isSpectator()) return;

        NBTTagCompound marker = tool.getTagCompound();
        BlockPos pos = player.getPosition();
        if (player.isSneaking()) {
            if (marker == null) {
                marker = new NBTTagCompound();
                tool.setTagCompound(marker);
            }
            marker.setLong("waymark", pos.toLong());
            marker.setInteger("waymark_dimension", player.dimension);
            status(player, "echo.wayfinder.bound");
            return;
        }
        if (marker == null || !marker.hasKey("waymark")) {
            status(player, "echo.wayfinder.unbound");
            return;
        }
        if (marker.getInteger("waymark_dimension") != player.dimension) {
            status(player, "echo.wayfinder.dimension");
            return;
        }

        BlockPos delta = BlockPos.fromLong(marker.getLong("waymark")).subtract(pos);
        double distance = Math.sqrt(delta.distanceSq(BlockPos.ORIGIN));
        if (distance < 4) {
            status(player, "echo.wayfinder.arrived");
            return;
        }
        EnumFacing direction = EnumFacing.getFacingFromVector(delta.getX(), delta.getY(), delta.getZ());
        status(player, "echo.wayfinder.direction", new TextComponentTranslation("echo.direction." + direction.getName()), (int) Math.ceil(distance));
        Chronicle.complete(player, Route.TRAIL);
    }

    private static boolean survey(WorldServer world, EntityPlayer player) {
        BlockPos origin = new BlockPos(player.posX, player.posY + 1, player.posZ);
        BlockPos nearest = null;
        double closest = 100;
        for (BlockPos candidate : BlockPos.getAllInBoxMutable(origin.add(-8, -7, -8), origin.add(8, 7, 8))) {
            double distance = candidate.distanceSq(origin);
            if (distance >= closest || !world.isBlockLoaded(candidate)) continue;

            Block block = world.getBlockState(candidate).getBlock();
            if (Chronicle.isOre(block) || block == Blocks.QUARTZ_ORE) {
                nearest = candidate.toImmutable();
                closest = distance;
            }
        }
        if (nearest == null) {
            status(player, "echo.lens.empty");
            return false;
        }

        BlockPos delta = nearest.subtract(origin);
        EnumFacing direction = EnumFacing.getFacingFromVector(delta.getX(), delta.getY(), delta.getZ());
        status(player, "echo.lens.hit", new TextComponentTranslation("echo.direction." + direction.getName()), (int) Math.ceil(Math.sqrt(closest)));
        return true;
    }

    private static boolean lightHostiles(EntityPlayer player) {
        if (!Twilight.inForest(player.world)) {
            status(player, "echo.dusk.outside");
            return false;
        }

        List<EntityLiving> mobs = player.world.getEntitiesWithinAABB(EntityLiving.class,
                player.getEntityBoundingBox().grow(13, 8, 13), entity -> entity instanceof IMob && entity.isEntityAlive());
        if (mobs.isEmpty()) {
            status(player, "echo.dusk.quiet");
            return false;
        }

        for (EntityLiving mob : mobs) {
            mob.addPotionEffect(new PotionEffect(MobEffects.GLOWING, 160, 0, true, false));
        }
        status(player, "echo.dusk.found", mobs.size());
        return true;
    }

    private static int tend(WorldServer world, EntityPlayer player, BlockPos origin, EnumHand hand) {
        int grown = 0;
        for (BlockPos pos : BlockPos.getAllInBoxMutable(origin.add(-2, -1, -2), origin.add(2, 1, 2))) {
            if (grown >= 12) break;
            if (!world.isBlockLoaded(pos) || !world.isBlockModifiable(player, pos)) continue;

            IBlockState state = world.getBlockState(pos);
            if (!(state.getBlock() instanceof BlockCrops)) continue;

            BlockCrops crop = (BlockCrops) state.getBlock();
            if (crop.isMaxAge(state)) continue;
            int eventResult = ForgeEventFactory.onApplyBonemeal(player, world, pos, state, ItemStack.EMPTY, hand);
            if (eventResult < 0) continue;

            if (eventResult == 0 && world.getBlockState(pos) == state) crop.grow(world, world.rand, pos, state);
            if (world.getBlockState(pos) != state) {
                grown++;
                world.playEvent(2005, pos, 0);
            }
        }
        return grown;
    }

    private static int weave(WorldServer world, EntityPlayer player, BlockPos origin, EnumFacing face,
                             float hitX, float hitY, float hitZ) {
        ItemStack blocks = player.getHeldItemOffhand();
        if (!(blocks.getItem() instanceof ItemBlock)) return 0;

        Block material = ((ItemBlock) blocks.getItem()).getBlock();
        if (!weavable(material) || world.getBlockState(origin).getMaterial().isReplaceable()) return 0;

        int placed = 0;
        BlockPos against = origin;
        while (placed < 5 && !blocks.isEmpty()) {
            BlockPos next = against.offset(face);
            if (!world.isBlockLoaded(next) || !world.isAirBlock(next) || !world.isBlockModifiable(player, next)) break;

            ItemStack placement = player.isCreative() ? blocks.copy() : blocks;
            EnumActionResult result = placement.onItemUse(player, world, against, EnumHand.OFF_HAND, face, hitX, hitY, hitZ);
            if (result != EnumActionResult.SUCCESS || world.getBlockState(next).getBlock() != material) break;

            placed++;
            against = next;
        }
        return placed;
    }

    private static boolean weavable(Block block) {
        return block == Blocks.COBBLESTONE || block == Blocks.PLANKS || block == Blocks.STONEBRICK
                || block == Blocks.STONE || block == Blocks.SANDSTONE || block == Blocks.RED_SANDSTONE
                || block == Blocks.GLASS || block == Blocks.STAINED_GLASS || block == Blocks.QUARTZ_BLOCK
                || block == Blocks.NETHER_BRICK || block == Blocks.END_BRICKS || block == Blocks.PURPUR_BLOCK
                || block == Blocks.CONCRETE || block == Blocks.WOOL || block == Blocks.HARDENED_CLAY
                || block == Blocks.STAINED_HARDENED_CLAY || block == Blocks.OBSIDIAN;
    }

    private static void status(EntityPlayer player, String key, Object... args) {
        player.sendStatusMessage(new TextComponentTranslation(key, args), true);
    }
}

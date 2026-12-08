package dev.dollanith.waterlogged.common.command;

import dev.dollanith.waterlogged.api.WaterloggedBlockApi;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.NumberInvalidException;
import net.minecraft.command.WrongUsageException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;

/**
 * Fills a block region with a waterlogged host block.
 *
 * <p>WorldEdit's {@code //set} cannot express a contained fluid: a {@code BaseBlock} carries only a
 * block id and four metadata bits, while the wet flag and the fluid record live outside the
 * block state. This command writes the host state and the side records together through
 * {@link WaterloggedBlockApi#setContainedFluid}, so the result survives a chunk reload.
 *
 * <p>Usage: {@code /waterlogged fill <fromX> <fromY> <fromZ> <toX> <toY> <toZ> <block> [meta] [fluid]}
 */
public final class CommandWaterloggedFill extends CommandBase {

    /** Keeps a single command invocation from stalling a dedicated server tick. */
    private static final long MAX_VOLUME = 32768L;

    @Override
    public String getName() {
        return "waterlogged";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "commands.waterlogged.usage";
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args)
            throws CommandException {
        if (args.length < 8 || !"fill".equals(args[0])) {
            throw new WrongUsageException("commands.waterlogged.usage");
        }

        BlockPos from = parseBlockPos(sender, args, 1, false);
        BlockPos to = parseBlockPos(sender, args, 4, false);
        Block block = Block.getBlockFromName(args[7]);
        if (block == null) {
            throw new CommandException("commands.waterlogged.unknownBlock", args[7]);
        }

        int meta = 0;
        if (args.length > 8) {
            try {
                meta = parseInt(args[8], 0, 15);
            } catch (NumberInvalidException invalid) {
                throw new CommandException("commands.waterlogged.badMeta", args[8]);
            }
        }

        Fluid fluid = FluidRegistry.WATER;
        if (args.length > 9) {
            fluid = FluidRegistry.getFluid(args[9]);
            if (fluid == null) {
                throw new CommandException("commands.waterlogged.unknownFluid", args[9]);
            }
        }

        World world = sender.getEntityWorld();
        if (world == null || world.isRemote) {
            throw new CommandException("commands.waterlogged.serverOnly");
        }

        BlockPos min = new BlockPos(Math.min(from.getX(), to.getX()),
                Math.min(from.getY(), to.getY()), Math.min(from.getZ(), to.getZ()));
        BlockPos max = new BlockPos(Math.max(from.getX(), to.getX()),
                Math.max(from.getY(), to.getY()), Math.max(from.getZ(), to.getZ()));
        long sizeX = (long) max.getX() - min.getX() + 1L;
        long sizeY = (long) max.getY() - min.getY() + 1L;
        long sizeZ = (long) max.getZ() - min.getZ() + 1L;
        // Check before multiplying so even full int-coordinate ranges cannot wrap.
        if (sizeX > MAX_VOLUME || sizeY > MAX_VOLUME / sizeX) {
            throw new CommandException("commands.waterlogged.tooLarge", MAX_VOLUME + 1L, MAX_VOLUME);
        }
        long sizeXY = sizeX * sizeY;
        if (sizeZ > MAX_VOLUME / sizeXY) {
            throw new CommandException("commands.waterlogged.tooLarge", MAX_VOLUME + 1L, MAX_VOLUME);
        }

        IBlockState hostState = block.getStateFromMeta(meta);
        int filled = 0;
        int skipped = 0;
        for (long x = min.getX(); x <= max.getX(); x++) {
            for (long z = min.getZ(); z <= max.getZ(); z++) {
                for (long y = min.getY(); y <= max.getY(); y++) {
                    if (y < 0 || y >= world.getHeight()) {
                        skipped++;
                        continue;
                    }
                    BlockPos pos = new BlockPos((int) x, (int) y, (int) z);
                    if (!world.isBlockLoaded(pos)
                            || !WaterloggedBlockApi.setContainedFluid(world, pos, hostState, fluid, 3)) {
                        skipped++;
                        continue;
                    }
                    filled++;
                }
            }
        }

        sender.sendMessage(new TextComponentTranslation(
                "commands.waterlogged.fill.success", filled, skipped));
    }
}

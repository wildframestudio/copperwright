package dev.copperworks.registry;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.copperworks.block.Oxidation;
import dev.copperworks.entity.CleanerRobot;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/** /copperworks limpiar | encerar | desencerar [radio]: actúa sobre las piezas y robots del mod que estén cargados. */
public final class ModCommands {
	private ModCommands() {
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> register(dispatcher));
	}

	private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("copperworks")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(action("limpiar", "cleaned", Action.CLEAN))
				.then(action("encerar", "waxed", Action.WAX))
				.then(action("desencerar", "unwaxed", Action.UNWAX)));
	}

	private enum Action { CLEAN, WAX, UNWAX }

	private static LiteralArgumentBuilder<CommandSourceStack> action(String name, String message, Action action) {
		return Commands.literal(name)
				.executes(ctx -> run(ctx.getSource(), action, message, -1))
				.then(Commands.argument("radio", IntegerArgumentType.integer(1, 256))
						.executes(ctx -> run(ctx.getSource(), action, message, IntegerArgumentType.getInteger(ctx, "radio"))));
	}

	/** Sin radio: todo lo cargado alrededor de los jugadores y de quien lanza el comando. */
	private static int run(CommandSourceStack source, Action action, String message, int radius) {
		ServerLevel level = source.getLevel();
		Vec3 origin = source.getPosition();
		BlockPos centre = BlockPos.containing(origin);
		int view = source.getServer().getPlayerList().getViewDistance();

		Set<Long> chunks = new LinkedHashSet<>();
		if (radius < 0) {
			addSquare(chunks, centre, view);
			level.players().forEach(player -> addSquare(chunks, player.blockPosition(), view));
		} else {
			addSquare(chunks, centre, (radius >> 4) + 1);
		}
		Predicate<BlockPos> inside = pos -> radius < 0 || pos.distSqr(centre) <= (double) radius * radius;

		UnaryOperator<BlockState> change = state -> switch (action) {
			case CLEAN -> state.setValue(Oxidation.STAGE, 0);
			case WAX -> state.setValue(Oxidation.WAXED, true);
			case UNWAX -> state.setValue(Oxidation.WAXED, false);
		};
		int changed = 0;
		for (long packed : chunks) {
			LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(packed), ChunkPos.getZ(packed));
			if (chunk == null) {
				continue;
			}
			for (BlockPos pos : find(chunk, inside)) {
				BlockState state = level.getBlockState(pos);
				BlockState next = change.apply(state);
				if (next != state) {
					level.setBlock(pos, next, Block.UPDATE_ALL);
					if (action == Action.WAX) {
						level.levelEvent(3003, pos, 0);
					}
					changed++;
				}
			}
		}

		int robots = 0;
		List<CleanerRobot> found = new java.util.ArrayList<>();
		for (dev.copperworks.block.RobotType type : dev.copperworks.block.RobotType.values()) {
			found.addAll(level.getEntities(type.entity(), robot -> inside.test(robot.blockPosition())));
		}
		for (CleanerRobot robot : found) {
			int stage = action == Action.CLEAN ? 0 : robot.getStage();
			boolean waxed = action == Action.CLEAN ? robot.isWaxed() : action == Action.WAX;
			if (stage != robot.getStage() || waxed != robot.isWaxed()) {
				robot.setOxidation(stage, waxed);
				robots++;
			}
		}

		int blocks = changed;
		int robotCount = robots;
		source.sendSuccess(() -> Component.translatable("commands.copperworks." + message, blocks, robotCount), true);
		return blocks + robotCount;
	}

	private static void addSquare(Set<Long> chunks, BlockPos centre, int reach) {
		for (int x = -reach; x <= reach; x++) {
			for (int z = -reach; z <= reach; z++) {
				chunks.add(ChunkPos.pack((centre.getX() >> 4) + x, (centre.getZ() >> 4) + z));
			}
		}
	}

	/** Solo las piezas de Copperwright: el cobre normal del juego no se toca. */
	private static boolean isOurs(BlockState state) {
		return state.hasProperty(Oxidation.STAGE) && state.hasProperty(Oxidation.WAXED);
	}

	private static List<BlockPos> find(LevelChunk chunk, Predicate<BlockPos> inside) {
		List<BlockPos> found = new ArrayList<>();
		LevelChunkSection[] sections = chunk.getSections();
		for (int i = 0; i < sections.length; i++) {
			LevelChunkSection section = sections[i];
			if (!section.maybeHas(ModCommands::isOurs)) {
				continue;
			}
			int baseY = chunk.getSectionYFromSectionIndex(i) << 4;
			for (int x = 0; x < 16; x++) {
				for (int y = 0; y < 16; y++) {
					for (int z = 0; z < 16; z++) {
						if (isOurs(section.getBlockState(x, y, z))) {
							BlockPos pos = new BlockPos(chunk.getPos().getMinBlockX() + x, baseY + y, chunk.getPos().getMinBlockZ() + z);
							if (inside.test(pos)) {
								found.add(pos);
							}
						}
					}
				}
			}
		}
		return found;
	}
}

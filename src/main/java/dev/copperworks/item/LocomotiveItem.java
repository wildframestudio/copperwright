package dev.copperworks.item;

import java.util.ArrayList;
import java.util.List;

import dev.copperworks.entity.Locomotive;
import dev.copperworks.registry.ModEntities;
import dev.copperworks.train.CarGeometry;
import dev.copperworks.train.Track;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;

/** Pone la locomotora sobre la vía, mirando hacia donde mira quien la coloca. */
public class LocomotiveItem extends Item {
	public LocomotiveItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		BlockState state = level.getBlockState(pos);
		if (!BaseRailBlock.isRail(state)) {
			return InteractionResult.PASS;
		}
		Player player = context.getPlayer();
		if (!(level instanceof ServerLevel server) || player == null) {
			return InteractionResult.SUCCESS;
		}
		Track.Segment cell = facing(server, pos, state, player);
		Track path = new Track(List.of(cell));
		// El raíl pulsado queda en el centro de la locomotora; el ténder, detrás.
		double center = cell.length() / 2;
		double head = center + CarGeometry.LOCO_LENGTH / 2;
		if (!path.extendHead(server, head) || !path.extendTail(server, head - CarGeometry.trainLength(0))) {
			player.sendOverlayMessage(Component.translatable("message.copperworks.train.no_room"));
			return InteractionResult.FAIL;
		}
		if (path.anyBetween(head - CarGeometry.trainLength(0), head, p -> Locomotive.on(server, p) != null)) {
			player.sendOverlayMessage(Component.translatable("message.copperworks.train.occupied"));
			return InteractionResult.FAIL;
		}
		CustomData data = context.getItemInHand().get(DataComponents.CUSTOM_DATA);
		int air = data == null ? 0 : data.copyTag().getIntOr("Air", 0);
		Locomotive loco = ModEntities.TRAIN_LOCO.create(server, EntitySpawnReason.SPAWN_ITEM_USE);
		if (loco == null) {
			return InteractionResult.FAIL;
		}
		loco.start(path, head, air);
		server.addFreshEntity(loco);
		if (!player.hasInfiniteMaterials()) {
			context.getItemInHand().shrink(1);
		}
		server.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5f, 1.2f);
		return InteractionResult.SUCCESS;
	}

	/** El raíl pulsado, orientado hacia donde mira el jugador. */
	private static Track.Segment facing(ServerLevel level, BlockPos pos, BlockState state, Player player) {
		RailShape shape = state.getValue(((BaseRailBlock) state.getBlock()).getShapeProperty());
		Direction[] exits = Track.exits(shape);
		List<Track.Segment> both = new ArrayList<>();
		for (Direction in : exits) {
			Track.Segment segment = Track.enter(level, pos, in, Track.up(shape) == in);
			if (segment != null) {
				both.add(segment);
			}
		}
		float look = (float) Math.toRadians(player.getYRot());
		double x = -Math.sin(look);
		double z = Math.cos(look);
		both.sort((a, b) -> Double.compare(b.out().getStepX() * x + b.out().getStepZ() * z, a.out().getStepX() * x + a.out().getStepZ() * z));
		return both.getFirst();
	}
}

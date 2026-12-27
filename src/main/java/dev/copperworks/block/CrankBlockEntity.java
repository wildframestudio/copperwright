package dev.copperworks.block;

import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Lleva la cuenta de cuándo se le dio por última vez: si el jugador suelta, se para. */
public class CrankBlockEntity extends BlockEntity {
	/** Con el clic mantenido llega un toque cada 4 ticks; con este margen no se para entre medias. */
	private static final int HOLD_TICKS = 6;
	/** Cansancio por toque: en unos 7 segundos girando se va medio muslito. */
	private static final float EXHAUSTION = 0.12f;

	private long lastTurn = Long.MIN_VALUE / 2;
	private long lastCharge = Long.MIN_VALUE / 2;
	/*
	 * Solo para el dibujo (cliente), como la animación "toque" hecha en Blockbench: cada toque suma 45 grados desde donde
	 * esté el mango, frenando suave durante 0,45 s. Así nunca salta.
	 */
	private static final float STEP = 45f;
	private static final float EASE_TICKS = 9f;
	private float start, target;
	private long stepTick = Long.MIN_VALUE / 2;
	private long ownTap = Long.MIN_VALUE / 2;

	public CrankBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.CRANK, pos, state);
	}

	public void turn(Player player) {
		long time = level.getGameTime();
		lastTurn = time;
		// Hacer clic muy deprisa no cansa más.
		if (time - lastCharge >= 4) {
			lastCharge = time;
			player.causeFoodExhaustion(EXHAUSTION);
		}
		if (!getBlockState().getValue(CrankBlock.TURNING)) {
			set(level, worldPosition, getBlockState(), true);
		}
	}

	/** El jugador de este cliente acaba de darle: el mango responde sin esperar al servidor. */
	public void tap() {
		ownTap = level.getGameTime();
		step();
	}

	private void step() {
		long time = level.getGameTime();
		if (time == stepTick) {
			return;
		}
		start = getAngle(0f);
		target += STEP;
		if (start >= 360f) {
			start -= 360f;
			target -= 360f;
		}
		stepTick = time;
	}

	/** Si la gira otro jugador, este cliente no ve sus toques: se dan al mismo ritmo que con el clic mantenido. */
	public static void clientTick(Level level, BlockPos pos, BlockState state, CrankBlockEntity crank) {
		long time = level.getGameTime();
		if (state.getValue(CrankBlock.TURNING) && time - crank.ownTap > 20 && time - crank.stepTick >= 4) {
			crank.step();
		}
	}

	public float getAngle(float partialTick) {
		float u = Math.clamp((level.getGameTime() - stepTick + partialTick) / EASE_TICKS, 0f, 1f);
		float left = 1f - u;
		return start + (target - start) * (1f - left * left * left);
	}

	private static void set(Level level, BlockPos pos, BlockState state, boolean turning) {
		if (turning && level instanceof net.minecraft.server.level.ServerLevel server) {
			dev.copperworks.guide.Guide.near(server, pos, "crank");
		}
		level.setBlock(pos, state.setValue(CrankBlock.TURNING, turning), Block.UPDATE_ALL);
		KineticNetwork.sync(level, pos);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, CrankBlockEntity crank) {
		if (!state.getValue(CrankBlock.TURNING)) {
			return;
		}
		if (level.getGameTime() - crank.lastTurn > HOLD_TICKS) {
			set(level, pos, state, false);
		} else if (level.getGameTime() % 8 == 0) {
			level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.25f, 0.7f + level.getRandom().nextFloat() * 0.2f);
		}
	}
}

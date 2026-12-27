package dev.copperworks.block;

import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.kinetic.Spin;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Lo que guarda el volante: fuerza en SU·segundo y la velocidad a la que giraba la red al cargarse. Cada medio segundo
 * mira su red y decide si se carga con lo que sobra, pone lo que falta o, sin fuentes, mueve la red él solo.
 */
public class FlywheelBlockEntity extends BlockEntity {
	/** SU·segundo que caben: con 256 SU de gasto aguanta algo más de un minuto. */
	public static final float CAPACITY = 20000f;
	/** SU que puede dar de golpe. */
	public static final int PEAK = 1024;
	/** Lo que pierde por rozamiento cada segundo girando solo; cada fase de óxido lo suma otra vez. */
	private static final float FRICTION = 32f;
	/** Cada cuántos ticks mira la red. */
	private static final int PERIOD = 10;

	public enum Mode {
		IDLE, CHARGING, FULL, ASSISTING, RELEASING
	}

	private float charge;
	private int speed;
	private Mode mode = Mode.IDLE;
	/** SU que está cogiendo o dando ahora. */
	private int flow;

	public FlywheelBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.FLYWHEEL, pos, state);
	}

	public float charge() {
		return charge;
	}

	public int percent() {
		return Math.round(100f * charge / CAPACITY);
	}

	public Mode mode() {
		return mode;
	}

	public int flow() {
		return flow;
	}

	/** Suelta a la velocidad con la que se cargó; en el último cuarto va frenando hasta pararse. */
	public int coastRpm() {
		if (charge <= 0f || speed <= 0) {
			return 0;
		}
		float left = Math.clamp(charge / (CAPACITY * 0.25f), 0.25f, 1f);
		return Math.max(1, Math.round(speed * left));
	}

	public float getAngle(float partialTick) {
		return Spin.angle(this, partialTick);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, FlywheelBlockEntity wheel) {
		if (level.getGameTime() % PERIOD != 0) {
			return;
		}
		KineticNetwork.Result net = KineticNetwork.analyze(level, pos);
		int sharing = Math.max(1, net.stores().size());
		float seconds = PERIOD / 20f;
		float before = wheel.charge;
		Mode mode = Mode.IDLE;
		float flow = 0f;
		if (net.coasting()) {
			if (!net.overloaded()) {
				int stage = state.getValue(Oxidation.STAGE);
				flow = net.stress() / sharing;
				wheel.charge -= (flow + FRICTION * (1 + stage)) * seconds;
				mode = Mode.RELEASING;
			}
		} else if (net.driven() > 0 && !net.overloaded() && net.rpmAt(pos) > 0) {
			float spare = (net.driven() - net.stress()) / sharing;
			if (spare >= 0f) {
				wheel.speed = net.rpmAt(pos);
				wheel.charge = Math.min(CAPACITY, wheel.charge + spare * seconds);
				mode = wheel.charge >= CAPACITY ? Mode.FULL : spare > 0f ? Mode.CHARGING : Mode.IDLE;
				flow = mode == Mode.CHARGING ? spare : 0f;
			} else {
				wheel.charge += spare * seconds;
				mode = Mode.ASSISTING;
				flow = -spare;
			}
		}
		if (wheel.charge <= 0f) {
			wheel.charge = 0f;
			wheel.speed = 0;
		}
		if (wheel.charge != before || mode != wheel.mode || Math.round(flow) != wheel.flow) {
			wheel.mode = mode;
			wheel.flow = Math.round(flow);
			wheel.setChanged();
			level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
			level.updateNeighbourForOutputSignal(pos, state.getBlock());
		}
		// Pone la red al día: al cambiar lo que da, cambia la velocidad de todo lo que mueve.
		KineticNetwork.sync(level, pos);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putFloat("Charge", charge);
		output.putInt("Speed", speed);
		output.putInt("Mode", mode.ordinal());
		output.putInt("Flow", flow);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		charge = input.getFloatOr("Charge", 0f);
		speed = input.getIntOr("Speed", 0);
		mode = Mode.values()[Math.clamp(input.getIntOr("Mode", 0), 0, Mode.values().length - 1)];
		flow = input.getIntOr("Flow", 0);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}
}

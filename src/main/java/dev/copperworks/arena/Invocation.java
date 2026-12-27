package dev.copperworks.arena;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.copperworks.block.KnightPortalBlock;
import dev.copperworks.entity.StuckSword;
import dev.copperworks.net.KnightAcceptPayload;
import dev.copperworks.net.KnightChallengePayload;
import dev.copperworks.net.KnightEffectPayload;
import dev.copperworks.registry.ModBlocks;
import dev.copperworks.registry.ModEntities;
import dev.copperworks.registry.ModItems;
import dev.copperworks.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * El ritual del pedestal: la espada rota flota, se carga, se clava y se queda ahí esperando. Al pulsarla sale el aviso
 * del reto, y quien lo acepta va a la sala del trono. Si algo interrumpe el ritual, la espada vuelve a su dueño.
 */
public final class Invocation {
	/** Cuánto dura y en qué tick se clava la espada. */
	public static final int LENGTH = 64, STAB = 44;
	/** A qué altura sobre el bloque está la ranura donde se clava. */
	public static final float SLOT_Y = 25f / 16f;

	private static final class Rite {
		final UUID player;
		final boolean spent;
		int age;

		Rite(UUID player, boolean spent) {
			this.player = player;
			this.spent = spent;
		}
	}

	private static final Map<GlobalPos, Rite> RITES = new HashMap<>();

	private Invocation() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Invocation::tick);
		// Al cerrar a medias, la espada se queda en el pedestal como objeto.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			RITES.forEach((where, rite) -> giveBack(server, where, rite));
			RITES.clear();
		});
		ServerPlayNetworking.registerGlobalReceiver(KnightAcceptPayload.TYPE,
				(payload, context) -> accept(context.player(), payload.pedestal()));
	}

	/**
	 * Alguien pulsa el pedestal (o la espada) cuando no hay nada que empezar: sale el aviso del reto, o, agachado y con la
	 * mano vacía, se arranca la espada.
	 */
	public static void use(ServerPlayer player, BlockPos pos) {
		ServerLevel level = player.level();
		StuckSword sword = StuckSword.at(level, pos);
		if (sword == null) {
			// Si la espada ha desaparecido por otro lado, el pedestal no se queda encendido.
			if (!RITES.containsKey(GlobalPos.of(level.dimension(), pos.immutable()))) {
				light(level, pos, false);
			}
			return;
		}
		if (player.isSpectator() || level.dimension().equals(KnightArena.DIMENSION)) {
			return;
		}
		if (player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
			sword.discard();
			light(level, pos, false);
			if (!player.isCreative()) {
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BROKEN_SWORD));
			}
			sound(level, Vec3.atBottomCenterOf(pos), ModSounds.KNIGHT_BLOCK, 1f, 0.8f);
			return;
		}
		if (!busy(player, pos)) {
			ServerPlayNetworking.send(player, new KnightChallengePayload(pos, KnightArena.wins(player)));
		}
	}

	/** Acepta el reto: la espada desaparece y el jugador va a la sala del trono. */
	private static void accept(ServerPlayer player, BlockPos pos) {
		ServerLevel level = player.level();
		if (!player.isAlive() || player.isSpectator() || level.dimension().equals(KnightArena.DIMENSION)
				|| player.position().distanceToSqr(Vec3.atBottomCenterOf(pos)) > 8 * 8) {
			return;
		}
		StuckSword sword = StuckSword.at(level, pos);
		if (sword == null || !level.getBlockState(pos).is(ModBlocks.KNIGHT_PORTAL) || busy(player, pos)) {
			return;
		}
		if (KnightArena.enter(player, pos)) {
			dev.copperworks.guide.Guide.award(player, "challenge");
			sword.discard();
			light(level, pos, false);
		}
	}

	/** Empieza el ritual; false si ese pedestal ya está en uno o este jugador ya espera en otro. */
	public static boolean start(ServerPlayer player, BlockPos pos, boolean spent) {
		ServerLevel level = player.level();
		GlobalPos where = GlobalPos.of(level.dimension(), pos.immutable());
		if (StuckSword.at(level, pos) != null || RITES.containsKey(where) || RITES.values().stream().anyMatch(r -> r.player.equals(player.getUUID()))) {
			return false;
		}
		if (busy(player, pos)) {
			return false;
		}
		RITES.put(where, new Rite(player.getUUID(), spent));
		light(level, pos, true);
		Vec3 base = Vec3.atBottomCenterOf(pos);
		effect(level, KnightEffectPayload.INVOKE, base, LENGTH);
		sound(level, base, ModSounds.KNIGHT_CHARGE, 3f, 0.7f);
		return true;
	}

	/** Con alguien ya dentro, el portal no admite a nadie más: se le avisa. */
	private static boolean busy(ServerPlayer player, BlockPos pos) {
		if (!KnightArena.occupied(player.level(), pos, player)) {
			return false;
		}
		player.sendOverlayMessage(Component.translatable("message.copperworks.knight.occupied"));
		return true;
	}

	private static void tick(MinecraftServer server) {
		for (var it = RITES.entrySet().iterator(); it.hasNext();) {
			var entry = it.next();
			GlobalPos where = entry.getKey();
			Rite rite = entry.getValue();
			ServerLevel level = server.getLevel(where.dimension());
			ServerPlayer player = server.getPlayerList().getPlayer(rite.player);
			Vec3 base = Vec3.atBottomCenterOf(where.pos());
			if (level == null || player == null || !player.isAlive() || player.level() != level || player.position().distanceTo(base) > 16) {
				giveBack(server, where, rite);
				it.remove();
				continue;
			}
			int age = ++rite.age;
			if (age < STAB) {
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, base.x, base.y + SLOT_Y + 1.2, base.z, 2 + age / 8, 0.6, 0.6, 0.6, 0.15);
			}
			if (age == 14 || age == 26 || age == 35) {
				// Caen rayos alrededor, cada vez más seguidos.
				double a = age * 1.9;
				Vec3 at = base.add(Math.cos(a) * 2.4, 0, Math.sin(a) * 2.4);
				effect(level, KnightEffectPayload.STRIKE, at, 0.8f);
				effect(level, KnightEffectPayload.CRACK, at, 1.6f);
				effect(level, KnightEffectPayload.SHAKE, at, 0.5f);
				sound(level, at, ModSounds.KNIGHT_THUNDER, 2f, 1.3f);
			}
			if (age == STAB) {
				Vec3 slot = base.add(0, SLOT_Y, 0);
				effect(level, KnightEffectPayload.STRIKE, slot, 1.6f);
				effect(level, KnightEffectPayload.SHOCKWAVE, base, 9f);
				effect(level, KnightEffectPayload.BURST, slot, 1.8f);
				effect(level, KnightEffectPayload.PILLAR, base, 0.9f);
				effect(level, KnightEffectPayload.CRACK, base, 5f);
				effect(level, KnightEffectPayload.SHAKE, base, 1.8f);
				sound(level, base, ModSounds.KNIGHT_SLAM, 4f, 0.8f);
				sound(level, base, ModSounds.KNIGHT_THUNDER, 4f, 0.8f);
				sound(level, base, ModSounds.KNIGHT_SUMMON, 3f, 0.8f);
			}
			if (age >= LENGTH) {
				it.remove();
				StuckSword sword = ModEntities.STUCK_SWORD.create(level, EntitySpawnReason.TRIGGERED);
				if (sword == null) {
					giveBack(server, where, rite);
					continue;
				}
				sword.snapTo(StuckSword.slot(where.pos()));
				level.addFreshEntity(sword);
				player.sendOverlayMessage(Component.translatable("message.copperworks.knight.waiting"));
			}
		}
	}

	private static void giveBack(MinecraftServer server, GlobalPos where, Rite rite) {
		ServerLevel level = server.getLevel(where.dimension());
		if (level != null) {
			light(level, where.pos(), false);
		}
		if (rite.spent && level != null) {
			Vec3 at = Vec3.atBottomCenterOf(where.pos()).add(0, SLOT_Y + 0.2, 0);
			level.addFreshEntity(new ItemEntity(level, at.x, at.y, at.z, new ItemStack(ModItems.BROKEN_SWORD), 0, 0.1, 0));
		}
	}

	/** Enciende o apaga las runas del pedestal, si sigue ahí. */
	private static void light(ServerLevel level, BlockPos pos, boolean on) {
		BlockState state = level.getBlockState(pos);
		if (state.is(ModBlocks.KNIGHT_PORTAL)) {
			level.setBlock(pos, state.setValue(KnightPortalBlock.ACTIVE, on), 3);
		}
	}

	private static void effect(ServerLevel level, int kind, Vec3 at, float size) {
		KnightEffectPayload payload = new KnightEffectPayload(KnightEffectPayload.BLUE, kind, at.x, at.y, at.z,
				level.getRandom().nextFloat() * 360f, size);
		for (ServerPlayer player : level.players()) {
			if (player.position().distanceToSqr(at) < 64 * 64) {
				ServerPlayNetworking.send(player, payload);
			}
		}
	}

	private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
	}
}

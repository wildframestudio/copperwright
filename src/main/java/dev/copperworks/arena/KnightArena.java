package dev.copperworks.arena;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import dev.copperworks.CopperWorks;
import dev.copperworks.block.KnightPortalBlock;
import dev.copperworks.entity.CopperKnight;
import dev.copperworks.entity.PhantomSword;
import dev.copperworks.registry.ModBlocks;
import dev.copperworks.registry.ModEntities;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * La sala del trono vive en una dimensión aparte. Entrar es aceptar un reto: quien muere dentro antes de vencer pierde
 * la espada rota y sus gotas, pero conserva el inventario. Cada jugador tiene la suya (separadas 512 bloques), así que dentro
 * solo está él: el portal no deja pasar nada más. Se reconstruye cada vez que entra.
 */
public final class KnightArena {
	public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, CopperWorks.id("knight_arena"));
	/** A dónde volver: el portal de las ruinas por el que se entró. */
	private static final AttachmentType<GlobalPos> RETURN = AttachmentRegistry.createPersistent(CopperWorks.id("knight_return"), GlobalPos.CODEC);
	private static final AttachmentType<Integer> SLOT = AttachmentRegistry.create(CopperWorks.id("knight_slot"),
			builder -> builder.persistent(com.mojang.serialization.Codec.INT).copyOnDeath());
	/** El siguiente hueco libre, guardado en la dimensión: cada jugador recibe el suyo y no se repiten. */
	private static final AttachmentType<Integer> NEXT_SLOT = AttachmentRegistry.createPersistent(CopperWorks.id("knight_next_slot"),
			com.mojang.serialization.Codec.INT);
	/** Los huecos de antes salían del identificador del jugador y llegaban hasta aquí: los nuevos empiezan después. */
	private static final int FIRST_FREE_SLOT = 4096;
	/** Puesto mientras el reto sigue abierto: se quita al vencer o al salir. */
	private static final AttachmentType<Boolean> CHALLENGE = AttachmentRegistry.createPersistent(CopperWorks.id("knight_challenge"),
			com.mojang.serialization.Codec.BOOL);
	/**
	 * Cuántas veces le ha vencido cada jugador (sus gotas): cada una lo hace más fuerte, solo para él. Solo se pierden
	 * si muere dentro de la sala. Se le envían a su cliente para pintarlas.
	 */
	private static final AttachmentType<Integer> WINS = AttachmentRegistry.create(CopperWorks.id("knight_wins"),
			builder -> builder.persistent(com.mojang.serialization.Codec.INT).copyOnDeath()
					.syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));
	private static final int SPACING = 512;

	/** El combate de cada jugador: el Caballero que le espera. */
	private static final Map<UUID, CopperKnight> FIGHTS = new HashMap<>();

	private KnightArena() {
	}

	public static void init() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(KnightArena::tick);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> FIGHTS.clear());
		// En la sala no se rompe ni se pone nada, tampoco en creativo.
		net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.register(
				(level, player, pos, state, entity) -> !level.dimension().equals(DIMENSION));
		net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
				level.dimension().equals(DIMENSION) ? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) ->
				level.dimension().equals(DIMENSION) && builds(player.getItemInHand(hand))
						// El portal de vuelta se tiene que poder pulsar con cualquier cosa en la mano.
						&& !level.getBlockState(hit.getBlockPos()).is(ModBlocks.KNIGHT_PORTAL)
								? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
		// Los cubos también actúan sin apuntar a un bloque concreto.
		net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, level, hand) ->
				level.dimension().equals(DIMENSION) && player.getItemInHand(hand).getItem() instanceof net.minecraft.world.item.BucketItem
						? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
		// Con el reto abierto no cae nada (PlayerMixin). Ya vencido, lo que se le caiga le espera junto al portal de las
		// ruinas. En los dos casos, lo que hubiera tirado o dejado en la sala sale también.
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer player && player.level().dimension().equals(DIMENSION)) {
				boolean left = dropsHome(player);
				player.sendSystemMessage(Component.translatable(challenged(player) ? "message.copperworks.knight.lost"
						: "message.copperworks.knight.defeat" + (left ? "" : ".kept")));
				if (wins(player) > 0) {
					player.removeAttached(WINS);
					player.sendSystemMessage(Component.translatable("message.copperworks.knight.reset"));
				}
			}
		});
		// Si sale del juego en mitad del reto, al volver el combate empieza otra vez: no se escapa ni se queda encerrado.
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> server.execute(() -> {
			ServerPlayer player = handler.player;
			if (player.isAlive() && player.level().dimension().equals(DIMENSION) && challenged(player)) {
				fight(player);
			}
		}));
	}

	/** Lo que cambia bloques al usarlo sobre ellos. */
	private static boolean builds(ItemStack stack) {
		var item = stack.getItem();
		return item instanceof net.minecraft.world.item.BlockItem || item instanceof net.minecraft.world.item.BucketItem
				|| item instanceof net.minecraft.world.item.FlintAndSteelItem || item instanceof net.minecraft.world.item.FireChargeItem
				|| item instanceof net.minecraft.world.item.BoneMealItem || item instanceof net.minecraft.world.item.HoeItem
				|| item instanceof net.minecraft.world.item.ShovelItem || item instanceof net.minecraft.world.item.AxeItem
				|| item instanceof net.minecraft.world.item.HoneycombItem;
	}

	/** Si ese punto está dentro de la nave, a {@code margin} bloques de sus muros. Fuera de la sala del trono no hay nave. */
	public static boolean inside(Level level, Vec3 at, double margin) {
		if (!level.dimension().equals(DIMENSION)) {
			return true;
		}
		Vec3 middle = middle(at);
		double x = at.x - middle.x, z = at.z - 0.5;
		return Math.abs(x) <= ArenaHall.HALF_WIDTH - 0.5 - margin && z >= ArenaHall.BACK + 0.5 + margin && z <= ArenaHall.FRONT - 0.5 - margin
				&& at.y >= middle.y - 0.5 && at.y <= middle.y + ArenaHall.HEIGHT - 3;
	}

	/** El centro del pasillo de la sala en la que cae ese punto. */
	public static Vec3 middle(Vec3 near) {
		int slot = Math.floorDiv(net.minecraft.util.Mth.floor(near.x) + SPACING / 2, SPACING);
		return new Vec3(slot * SPACING + 0.5, 65.1, 0.5);
	}

	/** Las gotas de quien pelea contra este Caballero: de ellas depende qué esencia suelta. */
	public static int streak(CopperKnight knight) {
		for (var fight : FIGHTS.entrySet()) {
			if (fight.getValue() == knight && knight.level() instanceof ServerLevel level) {
				ServerPlayer player = level.getServer().getPlayerList().getPlayer(fight.getKey());
				return player == null ? 0 : wins(player);
			}
		}
		return 0;
	}

	public static int wins(net.minecraft.world.entity.player.Player player) {
		return player.getAttachedOrElse(WINS, 0);
	}

	/** Si alguien más está dentro habiendo entrado por ese portal: solo cabe una persona. */
	public static boolean occupied(ServerLevel level, BlockPos pos, ServerPlayer except) {
		GlobalPos portal = GlobalPos.of(level.dimension(), pos.immutable());
		for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
			if (player != except && player.level().dimension().equals(DIMENSION) && portal.equals(player.getAttached(RETURN))) {
				return true;
			}
		}
		return false;
	}

	private static boolean challenged(ServerPlayer player) {
		return !player.isCreative() && Boolean.TRUE.equals(player.getAttached(CHALLENGE));
	}

	/** Morir en mitad del reto no cuesta el inventario: lo preguntan los mixins al morir y al reaparecer. */
	public static boolean keepsInventory(ServerPlayer player) {
		return player.level().dimension().equals(DIMENSION) && challenged(player);
	}

	/** Entra en su sala: se reconstruye, el Caballero se sienta y el jugador aparece en la puerta. */
	public static boolean enter(ServerPlayer player, BlockPos portal) {
		MinecraftServer server = player.level().getServer();
		ServerLevel arena = server.getLevel(DIMENSION);
		if (arena == null) {
			return false;
		}
		player.setAttached(RETURN, GlobalPos.of(player.level().dimension(), portal));
		player.setAttached(CHALLENGE, true);
		fight(player);
		return true;
	}

	/** Reconstruye la sala, sienta al Caballero y pone al jugador en la puerta. */
	private static void fight(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		ServerLevel arena = server.getLevel(DIMENSION);
		if (arena == null) {
			return;
		}
		BlockPos origin = origin(server, player);
		// Se cargan los chunks antes de construir.
		for (int x = -2; x <= 2; x++) {
			for (int z = -1; z <= 4; z++) {
				arena.getChunk((origin.getX() >> 4) + x, (origin.getZ() >> 4) + z);
			}
		}
		clear(arena, origin);
		ArenaHall.build(arena, origin);
		Vec3 door = Vec3.atBottomCenterOf(origin.offset(0, 1, ArenaHall.DOOR));
		player.teleport(new TeleportTransition(arena, door, Vec3.ZERO, 180f, 0f, Set.of(), TeleportTransition.DO_NOTHING));
		CopperKnight knight = ModEntities.COPPER_KNIGHT.create(arena, EntitySpawnReason.TRIGGERED);
		if (knight != null) {
			knight.sitAt(Vec3.atBottomCenterOf(origin.offset(0, ArenaHall.THRONE_Y, ArenaHall.THRONE + 2)), 0f);
			knight.setVeterancy(wins(player));
			arena.addFreshEntity(knight);
			FIGHTS.put(player.getUUID(), knight);
		}
		arena.playSound(null, BlockPos.containing(door), SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.4f, 1.3f);
	}

	private static BlockPos origin(MinecraftServer server, ServerPlayer player) {
		Integer slot = player.getAttached(SLOT);
		if (slot == null) {
			ServerLevel arena = server.getLevel(DIMENSION);
			slot = arena.getAttachedOrElse(NEXT_SLOT, FIRST_FREE_SLOT);
			arena.setAttached(NEXT_SLOT, slot + 1);
			player.setAttached(SLOT, slot);
		}
		return new BlockPos(slot * SPACING, 64, 0);
	}

	private static void clear(ServerLevel arena, BlockPos origin) {
		AABB box = ArenaHall.box(origin);
		for (Entity entity : arena.getEntitiesOfClass(Entity.class, box,
				e -> e instanceof CopperKnight || e instanceof PhantomSword || e instanceof ItemEntity item && !item.getItem().is(dev.copperworks.registry.ModItems.KNIGHT_SWORD)
						&& !dev.copperworks.registry.ModItems.KNIGHT_ESSENCES.contains(item.getItem().getItem()))) {
			entity.discard();
		}
	}

	/** Vuelve a las ruinas. */
	public static void leave(ServerPlayer player) {
		player.removeAttached(CHALLENGE);
		MinecraftServer server = player.level().getServer();
		GlobalPos back = player.getAttached(RETURN);
		ServerLevel level = back == null ? null : server.getLevel(back.dimension());
		if (level == null) {
			player.teleport(TeleportTransition.createDefault(player, TeleportTransition.DO_NOTHING));
			return;
		}
		BlockPos pos = back.pos().above();
		player.teleport(new TeleportTransition(level, Vec3.atBottomCenterOf(pos), Vec3.ZERO, player.getYRot(), 0f, Set.of(),
				TeleportTransition.DO_NOTHING));
	}

	/** Saca de la sala lo que haya quedado en el suelo y lo deja junto al portal de las ruinas. Devuelve si había algo. */
	private static boolean dropsHome(ServerPlayer player) {
		GlobalPos back = player.getAttached(RETURN);
		ServerLevel home = back == null ? null : player.level().getServer().getLevel(back.dimension());
		if (home == null) {
			return false;
		}
		ServerLevel arena = player.level();
		Vec3 spot = new Vec3(back.pos().getX() + 0.5, back.pos().getY() + 1.2, back.pos().getZ() + 0.5);
		home.getChunk(back.pos());
		AABB around = ArenaHall.box(origin(arena.getServer(), player));
		boolean left = false;
		for (ItemEntity item : arena.getEntitiesOfClass(ItemEntity.class, around)) {
			ItemEntity copy = new ItemEntity(home, spot.x, spot.y, spot.z, item.getItem().copy(), 0, 0.1, 0);
			copy.setUnlimitedLifetime();
			home.addFreshEntity(copy);
			item.discard();
			left = true;
		}
		// Lo mismo la experiencia y la armadura mecánica, que se queda de pie donde muere.
		List<Entity> others = new ArrayList<>(arena.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, around));
		others.addAll(arena.getEntitiesOfClass(dev.copperworks.entity.MechSuit.class, around));
		for (Entity entity : others) {
			left |= entity.teleport(new TeleportTransition(home, spot, Vec3.ZERO, entity.getYRot(), 0f, Set.of(), TeleportTransition.DO_NOTHING)) != null;
		}
		return left;
	}

	/** El Caballero ha caído: aparece el portal de vuelta. */
	public static void victory(CopperKnight knight) {
		if (!(knight.level() instanceof ServerLevel arena) || !arena.dimension().equals(DIMENSION)) {
			return;
		}
		int slot = Math.floorDiv(knight.getBlockX() + SPACING / 2, SPACING);
		BlockPos origin = new BlockPos(slot * SPACING, 64, 0);
		arena.setBlock(origin.offset(0, 1, ArenaHall.EXIT),
				ModBlocks.KNIGHT_PORTAL.defaultBlockState().setValue(KnightPortalBlock.RETURN, true), 3);
		for (ServerPlayer player : arena.players()) {
			if (FIGHTS.get(player.getUUID()) == knight) {
				boolean spent = challenged(player);
				player.removeAttached(CHALLENGE);
				dev.copperworks.guide.Guide.award(player, "knight");
				int won = wins(player) + 1;
				player.setAttached(WINS, won);
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, new dev.copperworks.net.KnightEffectPayload(knight.getId(),
						dev.copperworks.net.KnightEffectPayload.VICTORY, knight.getX(), knight.getY(), knight.getZ(), 0f, won));
				player.sendSystemMessage(Component.translatable("message.copperworks.knight.victory"));
				player.sendSystemMessage(Component.translatable(
						"message.copperworks.knight.wins" + (won >= CopperKnight.MAX_VETERANCY ? ".max" : ""), won));
				if (spent) {
					giveSwordBack(player);
				}
			}
		}
	}

	/**
	 * Ganar devuelve la espada rota que se gastó al aceptar el reto, para repetirlo sin tener que encontrar otra. Con el
	 * inventario lleno espera junto al pedestal de las ruinas, porque en la sala se perdería.
	 */
	private static void giveSwordBack(ServerPlayer player) {
		ItemStack sword = new ItemStack(dev.copperworks.registry.ModItems.BROKEN_SWORD);
		if (player.getInventory().add(sword)) {
			player.sendSystemMessage(Component.translatable("message.copperworks.knight.sword_back"));
			return;
		}
		GlobalPos back = player.getAttached(RETURN);
		ServerLevel home = back == null ? null : player.level().getServer().getLevel(back.dimension());
		if (home == null) {
			player.drop(sword, false);
			player.sendSystemMessage(Component.translatable("message.copperworks.knight.sword_back"));
			return;
		}
		home.getChunk(back.pos());
		ItemEntity item = new ItemEntity(home, back.pos().getX() + 0.5, back.pos().getY() + 1.2, back.pos().getZ() + 0.5, sword, 0, 0.1, 0);
		item.setUnlimitedLifetime();
		home.addFreshEntity(item);
		player.sendSystemMessage(Component.translatable("message.copperworks.knight.sword_back.full"));
	}

	/** Si el jugador ya no está en su sala (ha muerto o ha salido), el Caballero desaparece. */
	private static void tick(MinecraftServer server) {
		for (Iterator<Map.Entry<UUID, CopperKnight>> it = FIGHTS.entrySet().iterator(); it.hasNext();) {
			var fight = it.next();
			CopperKnight knight = fight.getValue();
			ServerPlayer player = server.getPlayerList().getPlayer(fight.getKey());
			if (knight.isRemoved() && knight.getRemovalReason() == Entity.RemovalReason.KILLED) {
				it.remove();
			} else if (player == null || !player.isAlive() || player.level() != knight.level()) {
				knight.discard();
				it.remove();
			}
		}
	}
}

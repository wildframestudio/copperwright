package dev.copperworks.item;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import dev.copperworks.entity.CleanerRobot;
import dev.copperworks.net.KnightEffectPayload;
import dev.copperworks.registry.ModComponents;
import dev.copperworks.registry.ModSounds;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import dev.copperworks.registry.ModItems;
import dev.copperworks.CopperWorks;
import java.util.Optional;
import net.minecraft.world.item.component.UseCooldown;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * La espada del Caballero de Cobre. Clic derecho: embestida. Mantenido y soltado: un rayo donde miras que salta entre los
 * enemigos cercanos, en tres fases según cuánto se cargue (1, 3 y 5 segundos). Se oxida como el cobre (cada fase quita un punto de daño), se encera con un panal
 * en la mesa de trabajo y se raspa con Mayús y clic derecho en una afiladora.
 */
public class KnightSwordItem extends Item {
	/** Ticks manteniendo para que salga el rayo en vez de la embestida (fase 1), y para las fases 2 y 3. */
	public static final int CHARGE = 20, CHARGE_2 = 60, CHARGE_3 = 100;
	/** Lo que pega el rayo en cada fase (antes de restar el óxido), a qué distancia del golpe y a cuántos más salta. */
	private static final float[] BOLT_DAMAGE = { 12f, 20f, 32f };
	private static final double[] BOLT_REACH = { 2.5, 4.0, 6.0 };
	private static final int[] BOLT_JUMPS = { 4, 7, 10 };
	/** Lo que dura el fuego morado de la fase 3 y cada cuánto quema. */
	public static final int FIRE_TICKS = 80;
	private static final float FIRE_RADIUS = 5f, FIRE_DAMAGE = 4f;
	private static final int DASH_COOLDOWN = 60, BOLT_COOLDOWN = 200, DASH_TICKS = 8;
	/** Daño que suma la espada nueva (la de diamante suma 6). */
	private static final float DAMAGE = 8f, SPEED = -2.4f;
	/** Una fase de óxido cada media hora de media en el inventario. */
	private static final int OXIDIZE_CHANCE = 36000;

	private record Dash(int left, Set<UUID> hit, float damage, Vec3 was) {
	}

	/** Las réplicas y el fuego que siguen a un rayo de fase 3. */
	private static final class Aftermath {
		final ServerLevel level;
		final UUID player;
		final Vec3 at;
		final float damage;
		int age;

		Aftermath(ServerLevel level, UUID player, Vec3 at, float damage) {
			this.level = level;
			this.player = player;
			this.at = at;
			this.damage = damage;
		}
	}

	private static final List<Aftermath> AFTERMATHS = new ArrayList<>();
	private static final Map<UUID, Dash> DASHES = new HashMap<>();
	private static final Map<UUID, Long> DASH_READY = new HashMap<>();
	private static final Map<UUID, Long> BOLT_READY = new HashMap<>();
	/** El enfriamiento del rayo, apuntado también en el juego para que el cliente lo sepa. */
	private static final Identifier BOLT_GROUP = CopperWorks.id("knight_bolt");
	/** Quién empezó a mantener con el rayo recargando: ese gesto no carga nada. Cada lado apunta sus propios jugadores. */
	private static final Set<Player> COLD = java.util.Collections.synchronizedSet(java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>()));

	public KnightSwordItem(Properties properties) {
		super(properties);
	}

	/** En qué fase de carga va quien lleva tantos ticks manteniendo: 0 es que aún no hay rayo. */
	public static int stage(int used) {
		return used >= CHARGE_3 ? 3 : used >= CHARGE_2 ? 2 : used >= CHARGE ? 1 : 0;
	}

	public static void init() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(KnightSwordItem::tickDashes);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> tickAftermaths());
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			DASHES.clear();
			AFTERMATHS.clear();
			DASH_READY.clear();
			BOLT_READY.clear();
		});
		// Al reaparecer o volver a entrar, el juego olvida el enfriamiento: el mod también.
		net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((old, player, alive) -> {
			if (!alive) {
				BOLT_READY.remove(player.getUUID());
			}
		});
		net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.LEAVE.register(player -> BOLT_READY.remove(player.getUUID()));
		// Mayús + clic en una afiladora: quita primero la cera y luego una fase de óxido cada vez.
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			ItemStack stack = player.getItemInHand(hand);
			if (!(stack.getItem() instanceof KnightSwordItem || stack.getItem() instanceof KnightArmorItem || stack.getItem() instanceof LinkerItem) || !player.isShiftKeyDown() || !level.getBlockState(hit.getBlockPos()).is(Blocks.GRINDSTONE)
					|| !waxed(stack) && oxidation(stack) == 0) {
				return InteractionResult.PASS;
			}
			if (!level.isClientSide()) {
				if (waxed(stack)) {
					stack.remove(ModComponents.WAXED);
				} else {
					if (stack.getItem() instanceof KnightArmorItem || stack.getItem() instanceof LinkerItem) {
						stack.set(ModComponents.OXIDATION, oxidation(stack) - 1);
					} else {
						setOxidation(stack, oxidation(stack) - 1);
					}
				}
				level.playSound(null, hit.getBlockPos(), SoundEvents.AXE_SCRAPE, SoundSource.BLOCKS, 1f, 1f);
				((ServerLevel) level).sendParticles(ParticleTypes.SCRAPE, hit.getBlockPos().getX() + 0.5, hit.getBlockPos().getY() + 1.0,
						hit.getBlockPos().getZ() + 0.5, 20, 0.3, 0.3, 0.3, 0.5);
			}
			return InteractionResult.SUCCESS;
		});
	}

	// --- Óxido ---

	public static int oxidation(ItemStack stack) {
		return stack.getOrDefault(ModComponents.OXIDATION, 0);
	}

	public static boolean waxed(ItemStack stack) {
		return stack.getOrDefault(ModComponents.WAXED, false);
	}

	public static void setOxidation(ItemStack stack, int stage) {
		if (stage <= 0) {
			stack.remove(ModComponents.OXIDATION);
		} else {
			stack.set(ModComponents.OXIDATION, Math.min(3, stage));
		}
		stack.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder()
				.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, DAMAGE - Math.max(0, stage),
						AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, SPEED, AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.MAINHAND)
				.build());
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
		if (!waxed(stack) && oxidation(stack) < 3 && level.getRandom().nextInt(OXIDIZE_CHANCE) == 0) {
			setOxidation(stack, oxidation(stack) + 1);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable("item.copperworks.knight_sword.dash").withStyle(ChatFormatting.GOLD));
		lines.accept(Component.translatable("item.copperworks.knight_sword.bolt").withStyle(ChatFormatting.AQUA));
		if (oxidation(stack) > 0) {
			lines.accept(Component.translatable("item.copperworks.knight_sword.oxidation." + oxidation(stack)).withStyle(ChatFormatting.DARK_GREEN));
		}
		if (waxed(stack)) {
			lines.accept(Component.translatable("item.copperworks.knight_sword.waxed").withStyle(ChatFormatting.GRAY));
		}
	}

	// --- Los poderes ---

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (boltCooling(player)) {
			COLD.add(player);
		} else {
			COLD.remove(player);
		}
		player.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	private static boolean boltCooling(Player player) {
		ItemStack probe = new ItemStack(ModItems.KNIGHT_SWORD);
		probe.set(DataComponents.USE_COOLDOWN, new UseCooldown(1f, Optional.of(BOLT_GROUP)));
		return player.getCooldowns().isOnCooldown(probe);
	}

	/** Si este gesto empezó con el rayo recargando: ni sube el brazo ni salen círculo ni efectos. Soltar pronto embiste igual. */
	public static boolean cold(Player player) {
		return COLD.contains(player);
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity entity) {
		return 72000;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		// El brazo lo mueve el mod (PlayerPoser): con la pose del tridente se levantaba también mientras el rayo recarga.
		return ItemUseAnimation.NONE;
	}

	@Override
	public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
		int used = getUseDuration(stack, entity) - remaining;
		if (!(level instanceof ServerLevel server) || used < CHARGE / 2 || entity instanceof Player player && cold(player)) {
			return;
		}
		if (used == CHARGE) {
			server.playSound(null, entity.blockPosition(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1f, 1.6f);
		} else if (used == CHARGE_2) {
			server.playSound(null, entity.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.2f, 1.5f);
			server.playSound(null, entity.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.6f, 1.6f);
		} else if (used == CHARGE_3) {
			server.playSound(null, entity.blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 1.5f, 0.6f);
			server.playSound(null, entity.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.5f, 1.4f);
		}
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
		if (!(level instanceof ServerLevel server) || !(entity instanceof ServerPlayer player)) {
			return true;
		}
		int stage = stage(getUseDuration(stack, entity) - remaining);
		boolean charged = stage > 0;
		if (charged && cold(player)) {
			// Mantenido mientras recargaba: no sale nada, solo se avisa.
			long left = Math.max(0, BOLT_READY.getOrDefault(player.getUUID(), 0L) - server.getGameTime());
			player.sendOverlayMessage(Component.translatable("message.copperworks.sword.bolt", (left + 19) / 20));
			return false;
		}
		Map<UUID, Long> ready = charged ? BOLT_READY : DASH_READY;
		long wait = ready.getOrDefault(player.getUUID(), 0L) - server.getGameTime();
		if (wait > 0 && wait <= BOLT_COOLDOWN) {
			player.sendOverlayMessage(Component.translatable("message.copperworks.sword." + (charged ? "bolt" : "dash"), (wait + 19) / 20));
			return false;
		}
		if (charged ? bolt(server, player, stack, stage) : dash(server, player, stack)) {
			if (charged) {
				send(server, player.position(), new KnightEffectPayload(stageColor(stage), KnightEffectPayload.DISCHARGE, player.getX(), player.getY(),
						player.getZ(), 0f, 0f, player.getId(), 0f, 0f));
			}
			ready.put(player.getUUID(), server.getGameTime() + (charged ? BOLT_COOLDOWN : DASH_COOLDOWN));
			if (charged) {
				player.getCooldowns().addCooldown(BOLT_GROUP, BOLT_COOLDOWN);
			}
			return true;
		}
		return false;
	}

	private static boolean dash(ServerLevel level, ServerPlayer player, ItemStack stack) {
		Vec3 look = player.getLookAngle();
		Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
		player.setDeltaMovement(flat.x * 1.9, player.onGround() ? 0.25 : Math.max(player.getDeltaMovement().y, 0.1), flat.z * 1.9);
		player.hurtMarked = true;
		DASHES.put(player.getUUID(), new Dash(DASH_TICKS, new HashSet<>(), 10f - oxidation(stack), player.position()));
		int color = color(stack);
		effect(level, color, KnightEffectPayload.SHOCKWAVE, player.position(), 0f, 4f);
		effect(level, color, KnightEffectPayload.BURST, player.position().add(0, 1, 0).subtract(flat.scale(0.8)), 0f, 0.6f);
		effect(level, color, KnightEffectPayload.SHAKE, player.position(), 0f, 0.6f);
		level.playSound(null, player.blockPosition(), ModSounds.KNIGHT_LUNGE, SoundSource.PLAYERS, 1.2f, 1.15f);
		level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.PLAYERS, 0.8f, 0.9f);
		return true;
	}

	private static void tickDashes(MinecraftServer server) {
		for (var it = DASHES.entrySet().iterator(); it.hasNext();) {
			var entry = it.next();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			Dash dash = entry.getValue();
			if (player == null || !player.isAlive()) {
				it.remove();
				continue;
			}
			ServerLevel level = player.level();
			int color = color(player.getMainHandItem());
			if (dash.left() <= 0) {
				// Frena en seco: onda y grietas donde acaba.
				effect(level, color, KnightEffectPayload.SHOCKWAVE, player.position(), 0f, 5f);
				effect(level, color, KnightEffectPayload.CRACK, player.position(), player.getYRot(), 2.5f);
				effect(level, color, KnightEffectPayload.SHAKE, player.position(), 0f, 0.8f);
				level.playSound(null, player.blockPosition(), ModSounds.KNIGHT_SLASH, SoundSource.PLAYERS, 1.2f, 0.8f);
				it.remove();
				continue;
			}
			Vec3 now = player.position();
			Vec3 moved = now.subtract(dash.was());
			if (moved.lengthSqr() > 0.01 && moved.lengthSqr() < 36) {
				span(level, color, KnightEffectPayload.STREAK, dash.was().add(0, 1, 0), now.add(0, 1, 0));
			}
			if (dash.left() % 2 == 0) {
				effect(level, color, KnightEffectPayload.SLASH, now.add(player.getLookAngle().scale(1.2)).add(0, 1.1, 0), player.getYRot(),
						dash.left() % 4 == 0 ? 35f : -35f, 0.7f);
			}
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, now.x, now.y + 1.0, now.z, 8, 0.3, 0.5, 0.3, 0.2);
			level.sendParticles(ParticleTypes.CLOUD, now.x, now.y + 0.2, now.z, 3, 0.3, 0.1, 0.3, 0.01);
			for (LivingEntity target : targets(level, player, player.getBoundingBox().inflate(1.3, 0.3, 1.3))) {
				if (dash.hit().add(target.getUUID()) && target.hurtServer(level, level.damageSources().playerAttack(player), dash.damage())) {
					target.knockback(1.1, player.getX() - target.getX(), player.getZ() - target.getZ());
					strikeMark(level, color, target, 1.3f);
					effect(level, color, KnightEffectPayload.SHAKE, now, 0f, 0.9f);
				}
			}
			player.fallDistance = 0;
			entry.setValue(new Dash(dash.left() - 1, dash.hit(), dash.damage(), now));
		}
	}

	/** Los que pueden recibir el golpe: ni sus mascotas, ni aldeanos, ni los robots. */
	private static List<LivingEntity> targets(ServerLevel level, ServerPlayer player, AABB box) {
		return level.getEntitiesOfClass(LivingEntity.class, box, e -> target(player, e));
	}

	/** ¿Puede recibir un golpe de ese jugador? */
	public static boolean target(ServerPlayer player, Entity e) {
		return e != player && e instanceof LivingEntity living && living.isAlive() && !living.isSpectator() && !(e instanceof ArmorStand)
				&& !(e instanceof CleanerRobot) && !(e instanceof AbstractVillager)
				&& !(e instanceof TamableAnimal pet && pet.isTame()) && !(e instanceof Player other && !player.canHarmPlayer(other));
	}

	/** Los colores del Caballero: azul, verde de cardenillo y violeta. */
	private static int stageColor(int stage) {
		return stage >= 3 ? KnightEffectPayload.VIOLET : stage == 2 ? KnightEffectPayload.GREEN : KnightEffectPayload.BLUE;
	}

	private static boolean bolt(ServerLevel level, ServerPlayer player, ItemStack stack, int stage) {
		Vec3 eye = player.getEyePosition();
		HitResult block = player.pick(32, 1f, false);
		Vec3 end = block.getType() == HitResult.Type.MISS ? eye.add(player.getLookAngle().scale(32)) : block.getLocation();
		EntityHitResult entity = ProjectileUtil.getEntityHitResult(player, eye, end, new AABB(eye, end).inflate(1), e -> target(player, e),
				eye.distanceToSqr(end));
		if (entity == null && block.getType() == HitResult.Type.MISS) {
			return false;
		}
		Vec3 at = entity != null ? entity.getEntity().position() : end;
		int color = stageColor(stage);
		float big = stage == 1 ? 1f : stage == 2 ? 1.5f : 2f;
		// La descarga: de la hoja al blanco, el rayo del cielo, la onda, las grietas y la columna.
		Vec3 blade = player.getEyePosition().add(player.getLookAngle().scale(1.4)).add(0, 0.2, 0);
		span(level, color, KnightEffectPayload.ARC, blade, at.add(0, 0.8, 0));
		effect(level, color, KnightEffectPayload.BURST, blade, 0f, 0.7f);
		effect(level, color, KnightEffectPayload.STRIKE, at, 0f, 2f * big);
		for (int i = 0; i < 3; i++) {
			double a = Math.PI * 2 * i / 3 + level.getRandom().nextDouble();
			effect(level, color, KnightEffectPayload.STRIKE, at.add(Math.cos(a) * 2.4, 0, Math.sin(a) * 2.4), 0f, 0.8f);
		}
		effect(level, color, KnightEffectPayload.SHOCKWAVE, at, 0f, 8f * big);
		// Las grietas son azules: en la fase 3 las tapa el fuego morado.
		if (stage < 3) {
			effect(level, color, KnightEffectPayload.CRACK, at, level.getRandom().nextFloat() * 360f, 4.5f * big);
		}
		effect(level, color, KnightEffectPayload.BURST, at.add(0, 0.8, 0), 0f, 2f * big);
		effect(level, color, KnightEffectPayload.PILLAR, at, 0f, 0.7f * big);
		effect(level, color, KnightEffectPayload.SHAKE, at, 0f, 2f * big);
		if (stage >= 2) {
			// Cúpula de energía, remolino y una corona de rayos alrededor.
			effect(level, color, KnightEffectPayload.NOVA, at, 0f, (float) BOLT_REACH[stage - 1] + 1f);
			effect(level, color, KnightEffectPayload.VORTEX, at, 0f, 2.2f * big);
			ring(level, color, at, 6, 4.0, 1.2f);
			effect(level, color, KnightEffectPayload.SHOCKWAVE, at.add(0, 1.2, 0), 0f, 6f * big);
			level.playSound(null, at.x, at.y, at.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.2f, stage == 2 ? 1.3f : 0.8f);
		}
		if (stage == 3) {
			effect(level, color, KnightEffectPayload.FIRE, at, 0f, FIRE_RADIUS);
			level.playSound(null, at.x, at.y, at.z, SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 0.6f, 1.5f);
			AFTERMATHS.add(new Aftermath(level, player.getUUID(), at, BOLT_DAMAGE[2] - oxidation(stack)));
		}
		level.playSound(null, at.x, at.y, at.z, ModSounds.KNIGHT_THUNDER, SoundSource.PLAYERS, 2f, 1f);
		level.playSound(null, at.x, at.y, at.z, ModSounds.KNIGHT_SLAM, SoundSource.PLAYERS, 1.5f, 1.1f);
		LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
		if (bolt != null) {
			bolt.snapTo(at.x, at.y, at.z);
			bolt.setVisualOnly(true);
			level.addFreshEntity(bolt);
		}
		float damage = BOLT_DAMAGE[stage - 1] - oxidation(stack);
		double reach = BOLT_REACH[stage - 1];
		Set<LivingEntity> hit = new HashSet<>();
		List<LivingEntity> near = new ArrayList<>(targets(level, player, new AABB(at, at).inflate(reach, 2, reach)));
		for (LivingEntity target : near) {
			target.hurtServer(level, level.damageSources().playerAttack(player), damage);
			strikeMark(level, color, target, 1.6f);
			hit.add(target);
		}
		// Salta de uno a otro: cuatro, siete o diez más.
		Vec3 from = at.add(0, 1, 0);
		for (int jump = 0; jump < BOLT_JUMPS[stage - 1]; jump++) {
			Vec3 last = from;
			LivingEntity next = targets(level, player, new AABB(last, last).inflate(6)).stream()
					.filter(e -> !hit.contains(e) && e.position().distanceTo(last) < 7)
					.min(java.util.Comparator.comparingDouble(e -> e.position().distanceToSqr(last))).orElse(null);
			if (next == null) {
				break;
			}
			from = next.position().add(0, next.getBbHeight() / 2, 0);
			span(level, color, KnightEffectPayload.ARC, last, from);
			arc(level, last, from);
			strikeMark(level, color, next, 1.1f);
			next.hurtServer(level, level.damageSources().playerAttack(player), damage / 2);
			hit.add(next);
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.5, at.z, 40, 0.8, 0.5, 0.8, 0.6);
		level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 1.5f, 1.1f);
		return true;
	}

	/** Rayos repartidos en círculo. */
	private static void ring(ServerLevel level, int color, Vec3 at, int count, double radius, float size) {
		double turn = level.getRandom().nextDouble();
		for (int i = 0; i < count; i++) {
			double a = Math.PI * 2 * i / count + turn;
			effect(level, color, KnightEffectPayload.STRIKE, at.add(Math.cos(a) * radius, 0, Math.sin(a) * radius), 0f, size);
		}
	}

	/** Fase 3: dos réplicas cada vez más anchas y el fuego morado, que sigue quemando donde cayó. */
	private static void tickAftermaths() {
		for (var it = AFTERMATHS.iterator(); it.hasNext();) {
			Aftermath after = it.next();
			ServerLevel level = after.level;
			ServerPlayer player = level.getServer().getPlayerList().getPlayer(after.player);
			if (player == null || player.level() != level || ++after.age > FIRE_TICKS) {
				it.remove();
				continue;
			}
			int color = KnightEffectPayload.VIOLET;
			if (after.age == 6 || after.age == 13) {
				double radius = after.age == 6 ? 5.5 : 9.0;
				ring(level, color, after.at, after.age == 6 ? 8 : 12, radius, after.age == 6 ? 1.8f : 1.4f);
				effect(level, color, KnightEffectPayload.SHOCKWAVE, after.at, 0f, (float) radius * 2f);
				effect(level, color, KnightEffectPayload.SHAKE, after.at, 0f, 2.5f);
				for (int i = 0; i < 3; i++) {
					double a = Math.PI * 2 * i / 3 + after.age;
					LightningBolt flash = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
					if (flash != null) {
						flash.snapTo(after.at.x + Math.cos(a) * radius, after.at.y, after.at.z + Math.sin(a) * radius);
						flash.setVisualOnly(true);
						level.addFreshEntity(flash);
					}
				}
				level.playSound(null, after.at.x, after.at.y, after.at.z, ModSounds.KNIGHT_SLAM, SoundSource.PLAYERS, 1.5f, 0.8f);
				for (LivingEntity target : targets(level, player, new AABB(after.at, after.at).inflate(radius + 1, 3, radius + 1))) {
					target.hurtServer(level, level.damageSources().playerAttack(player), after.damage * 0.4f);
					strikeMark(level, color, target, 1.4f);
				}
			}
			if (after.age % 10 == 0) {
				for (LivingEntity target : targets(level, player, new AABB(after.at, after.at).inflate(FIRE_RADIUS, 2, FIRE_RADIUS))) {
					target.hurtServer(level, level.damageSources().indirectMagic(player, player), FIRE_DAMAGE);
				}
				level.playSound(null, after.at.x, after.at.y, after.at.z, SoundEvents.FIRE_AMBIENT, SoundSource.PLAYERS, 1.5f, 0.6f);
			}
		}
	}

	// --- Lo que se ve ---

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (attacker.level() instanceof ServerLevel level) {
			int color = color(stack);
			strikeMark(level, color, target, 1.1f);
			effect(level, color, KnightEffectPayload.SHAKE, target.position(), 0f, 0.3f);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 10, 0.2,
					0.3, 0.2, 0.4);
			level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.KNIGHT_IMPACT, SoundSource.PLAYERS, 0.7f, 1.2f);
		}
	}

	private static int color(ItemStack stack) {
		return oxidation(stack) >= 2 ? KnightEffectPayload.GREEN : KnightEffectPayload.BLUE;
	}

	/** La estrella de impacto sobre quien recibe el golpe. */
	static void strikeMark(ServerLevel level, int color, LivingEntity target, float size) {
		effect(level, color, KnightEffectPayload.HIT, target.position().add(0, target.getBbHeight() * 0.6, 0), 0f, size);
	}

	static void effect(ServerLevel level, int color, int kind, Vec3 at, float angle, float size) {
		send(level, at, new KnightEffectPayload(color, kind, at.x, at.y, at.z, angle, size));
	}

	/** Una media luna más pequeña que las del Caballero. */
	static void effect(ServerLevel level, int color, int kind, Vec3 at, float angle, float size, float scale) {
		send(level, at, new KnightEffectPayload(color, kind, at.x, at.y, at.z, angle, size, scale, 0f, 0f));
	}

	static void span(ServerLevel level, int color, int kind, Vec3 from, Vec3 to) {
		Vec3 reach = to.subtract(from);
		send(level, from, new KnightEffectPayload(color, kind, from.x, from.y, from.z, 0f, 1f, (float) reach.x, (float) reach.y, (float) reach.z));
	}

	private static void send(ServerLevel level, Vec3 at, KnightEffectPayload payload) {
		for (ServerPlayer player : level.players()) {
			if (player.position().distanceToSqr(at) < 64 * 64) {
				ServerPlayNetworking.send(player, payload);
			}
		}
	}

	private static void arc(ServerLevel level, Vec3 from, Vec3 to) {
		int steps = (int) Math.ceil(from.distanceTo(to) * 3);
		for (int i = 0; i <= steps; i++) {
			Vec3 p = from.lerp(to, i / (double) Math.max(1, steps));
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 2, 0.08, 0.08, 0.08, 0.02);
		}
	}
}

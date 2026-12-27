package dev.copperworks.book;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.mojang.serialization.Codec;
import dev.copperworks.CopperWorks;
import dev.copperworks.registry.ModComponents;
import dev.copperworks.registry.ModGameRules;
import dev.copperworks.registry.ModItems;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;

/**
 * El manual del mod: se regala la primera vez que alguien entra, se puede dejar en un atril (se ve abierto en 3D) y, si
 * no está encerado, sus tapas se van oxidando en el atril o en un marco.
 */
public final class Manual {
	/** Cada cuánto se mira si toca oxidar un manual puesto, y cuántas veces de cada tantas toca. */
	private static final int RUST_CHECK = 1200, RUST_ODDS = 30;

	private static final AttachmentType<Boolean> GIVEN = AttachmentRegistry.create(CopperWorks.id("manual_given"),
			builder -> builder.persistent(Codec.BOOL).copyOnDeath());
	public static final AttachmentType<ManualProgress> PROGRESS = AttachmentRegistry.create(CopperWorks.id("manual_progress"),
			builder -> builder.persistent(ManualProgress.CODEC).copyOnDeath()
					.syncWith(ManualProgress.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));
	/** Las notas que cada jugador escribe en su manual, página a página. */
	public static final AttachmentType<List<String>> NOTES = AttachmentRegistry.create(CopperWorks.id("manual_notes"),
			builder -> builder.persistent(Codec.STRING.listOf()).copyOnDeath()
					.syncWith(ByteBufCodecs.stringUtf8(ManualNotesPayload.PAGE_LENGTH).apply(ByteBufCodecs.list(ManualNotesPayload.PAGES)),
							AttachmentSyncPredicate.targetOnly()));
	/** En un atril con el manual: la fase de óxido de sus tapas. Se envía a los clientes para dibujarlo. */
	public static final AttachmentType<Integer> ON_LECTERN = AttachmentRegistry.create(CopperWorks.id("manual_lectern"),
			builder -> builder.persistent(Codec.INT).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	/** Atriles cargados con un manual, para oxidarlos. */
	private static final Set<LecternBlockEntity> LECTERNS = new HashSet<>();

	private Manual() {
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(OpenManualPayload.TYPE, OpenManualPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ManualProgressPayload.TYPE, ManualProgressPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ManualProgressPayload.TYPE,
				(payload, context) -> context.player().setAttached(PROGRESS, payload.progress()));
		PayloadTypeRegistry.serverboundPlay().register(ManualNotesPayload.TYPE, ManualNotesPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ManualNotesPayload.TYPE,
				(payload, context) -> context.player().setAttached(NOTES, List.copyOf(payload.pages())));
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> server.execute(() -> gift(handler.player)));
		UseBlockCallback.EVENT.register(Manual::useLectern);
		ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof LecternBlockEntity lectern && lectern.getAttached(ON_LECTERN) != null) {
				LECTERNS.add(lectern);
			}
		});
		ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((entity, level) -> {
			if (entity instanceof LecternBlockEntity lectern) {
				LECTERNS.remove(lectern);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(Manual::rust);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> LECTERNS.clear());
	}

	public static boolean is(ItemStack stack) {
		return stack.getItem() instanceof ManualItem;
	}

	public static int oxidation(ItemStack stack) {
		return stack.getOrDefault(ModComponents.OXIDATION, 0);
	}

	public static boolean waxed(ItemStack stack) {
		return stack.getOrDefault(ModComponents.WAXED, false);
	}

	static void open(ServerPlayer player, int oxidation, boolean lectern) {
		ServerPlayNetworking.send(player, new OpenManualPayload(oxidation, lectern));
	}

	/** Lo llama el atril (LecternBlockEntityMixin) cuando cambia lo que tiene encima. */
	public static void lecternChanged(LecternBlockEntity lectern) {
		if (lectern.getLevel() == null || lectern.getLevel().isClientSide()) {
			return;
		}
		ItemStack book = lectern.getBook();
		if (is(book)) {
			lectern.setAttached(ON_LECTERN, oxidation(book));
			LECTERNS.add(lectern);
		} else {
			lectern.removeAttached(ON_LECTERN);
			LECTERNS.remove(lectern);
		}
	}

	private static void gift(ServerPlayer player) {
		if (player.getAttachedOrElse(GIVEN, false) || !player.level().getGameRules().get(ModGameRules.GIVE_MANUAL)) {
			return;
		}
		player.setAttached(GIVEN, true);
		ItemStack manual = new ItemStack(ModItems.COPPER_MANUAL);
		if (!player.getInventory().add(manual)) {
			player.drop(manual, false);
		}
	}

	/**
	 * El atril con nuestro manual: clic derecho lo abre, Mayús con la mano vacía lo recoge, el panal encera sus tapas y el
	 * hacha quita la cera o el óxido.
	 */
	private static InteractionResult useLectern(Player player, Level level, InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
		BlockPos pos = hit.getBlockPos();
		if (player.isSpectator() || !(level.getBlockEntity(pos) instanceof LecternBlockEntity lectern) || lectern.getAttached(ON_LECTERN) == null) {
			return InteractionResult.PASS;
		}
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.SUCCESS;
		}
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer server)) {
			return InteractionResult.SUCCESS;
		}
		ItemStack held = player.getMainHandItem();
		ItemStack book = lectern.getBook();
		if (held.isEmpty() && player.isShiftKeyDown()) {
			ItemStack taken = book.copy();
			lectern.setBook(ItemStack.EMPTY);
			LecternBlock.resetBookState(player, level, pos, level.getBlockState(pos), false);
			if (!player.getInventory().add(taken)) {
				player.drop(taken, false);
			}
			level.playSound(null, pos, SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 1f, 1f);
		} else if (held.is(Items.HONEYCOMB) && !waxed(book)) {
			book.set(ModComponents.WAXED, true);
			touched(serverLevel, pos, lectern, ParticleTypes.WAX_ON, SoundEvents.HONEYCOMB_WAX_ON);
			held.consume(1, player);
		} else if (held.is(ItemTags.AXES) && (waxed(book) || oxidation(book) > 0)) {
			if (waxed(book)) {
				book.set(ModComponents.WAXED, false);
				touched(serverLevel, pos, lectern, ParticleTypes.WAX_OFF, SoundEvents.AXE_WAX_OFF);
			} else {
				book.set(ModComponents.OXIDATION, oxidation(book) - 1);
				touched(serverLevel, pos, lectern, ParticleTypes.SCRAPE, SoundEvents.AXE_SCRAPE);
			}
			held.hurtAndBreak(1, player, hand);
		} else {
			open(server, oxidation(book), true);
		}
		return InteractionResult.SUCCESS;
	}

	private static void touched(ServerLevel level, BlockPos pos, LecternBlockEntity lectern, net.minecraft.core.particles.SimpleParticleType particle,
			net.minecraft.sounds.SoundEvent sound) {
		lectern.setChanged();
		lecternChanged(lectern);
		level.playSound(null, pos, sound, SoundSource.BLOCKS, 1f, 1f);
		level.sendParticles(particle, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 12, 0.3, 0.15, 0.3, 0.05);
	}

	/** Los manuales puestos en un atril o en un marco se van oxidando, si no están encerados. */
	private static void rust(MinecraftServer server) {
		if (server.getTickCount() % RUST_CHECK != 0) {
			return;
		}
		List<LecternBlockEntity> lecterns = new ArrayList<>(LECTERNS);
		for (LecternBlockEntity lectern : lecterns) {
			if (!lectern.isRemoved() && lectern.getLevel() != null && rusts(lectern.getBook(), lectern.getLevel())) {
				lectern.getBook().set(ModComponents.OXIDATION, oxidation(lectern.getBook()) + 1);
				lectern.setChanged();
				lecternChanged(lectern);
			}
		}
		for (ServerLevel level : server.getAllLevels()) {
			for (ItemFrame frame : level.getEntities(EntityType.ITEM_FRAME, frame -> is(frame.getItem()))) {
				rustFrame(level, frame);
			}
			for (ItemFrame frame : level.getEntities(EntityType.GLOW_ITEM_FRAME, frame -> is(frame.getItem()))) {
				rustFrame(level, frame);
			}
		}
	}

	private static void rustFrame(ServerLevel level, ItemFrame frame) {
		if (rusts(frame.getItem(), level)) {
			ItemStack older = frame.getItem().copy();
			older.set(ModComponents.OXIDATION, oxidation(older) + 1);
			frame.setItem(older, false);
		}
	}

	private static boolean rusts(ItemStack book, Level level) {
		return is(book) && !waxed(book) && oxidation(book) < 3 && level.getRandom().nextInt(RUST_ODDS) == 0;
	}
}

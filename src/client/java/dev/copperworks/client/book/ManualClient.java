package dev.copperworks.client.book;

import com.mojang.blaze3d.platform.InputConstants;
import dev.copperworks.CopperWorks;
import dev.copperworks.book.Manual;
import dev.copperworks.book.OpenManualPayload;
import dev.copperworks.client.guide.ScenePip;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * El manual en el cliente: abrirlo cuando lo pide el servidor, y la tecla que abre directamente lo que habla del objeto
 * señalado (en el inventario, en la mano o el bloque que se mira).
 */
public final class ManualClient {
	private static KeyMapping key, previous, next;
	/** Lo que tiene el ratón encima en este fotograma, si el manual habla de ello. */
	private static ItemStack hovered = ItemStack.EMPTY;

	private ManualClient() {
	}

	public static void register(KeyMapping.Category category) {
		// M, porque la O la usan los shaders (Iris).
		key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.copperworks.manual_book", InputConstants.KEY_M, category));
		PictureInPictureRendererRegistry.register(context -> new ScenePip<>(context.bufferSource(), ManualScreen.LeftView.class));
		PictureInPictureRendererRegistry.register(context -> new ScenePip<>(context.bufferSource(), ManualScreen.RightView.class));

		previous = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.copperworks.manual_previous", InputConstants.KEY_LEFT, category));
		next = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.copperworks.manual_next", InputConstants.KEY_RIGHT, category));

		ClientPlayNetworking.registerGlobalReceiver(OpenManualPayload.TYPE, (payload, context) -> {
			// Abrir el libro en la mano recoge el de la esquina.
			ManualPin.unpin();
			context.client().setScreen(ManualScreen.open(null, payload.oxidation()));
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			ManualPin.unpin();
			ManualGhost.clear();
		});
		ManualPin.register();
		HudElementRegistry.addLast(CopperWorks.id("manual_corner"), ManualPin::hud);
		// Con el libro delante, sin la cruz en medio.
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, crosshair -> (g, delta) -> {
			if (!ManualHand.active()) {
				crosshair.extractRenderState(g, delta);
			}
		});

		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			// El buscador del creativo pide las descripciones desde otro hilo: ahí no se toca el manual.
			if (!Minecraft.getInstance().isSameThread() || Minecraft.getInstance().screen instanceof ManualScreen) {
				return;
			}
			if (ManualContent.current().of(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem())) != null) {
				hovered = stack;
				lines.add(Component.translatable("tooltip.copperworks.manual", key.getTranslatedKeyMessage())
						.withStyle(ChatFormatting.DARK_GRAY));
			}
		});
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			ScreenEvents.beforeExtract(screen).register((current, graphics, mouseX, mouseY, partialTick) -> hovered = ItemStack.EMPTY);
			ScreenKeyboardEvents.allowKeyPress(screen).register((current, event) -> {
				if (!hovered.isEmpty() && !(current instanceof ManualScreen) && key.matches(event)) {
					ManualScreen about = ManualScreen.about(current, hovered);
					if (about != null) {
						client.setScreen(about);
						return false;
					}
				}
				return true;
			});
		});
		ClientTickEvents.END_CLIENT_TICK.register(ManualClient::tick);
		LevelRenderEvents.COLLECT_SUBMITS.register(ManualGhost::render);
		HudElementRegistry.addLast(CopperWorks.id("manual_hologram_hint"), ManualClient::hint);
	}

	/** La tecla del manual, como se llame en este teclado. */
	static Component keyName() {
		return key.getTranslatedKeyMessage();
	}

	/** Mientras hay un holograma, se recuerda cómo moverlo o quitarlo. */
	private static void hint(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		if (!ManualGhost.active() || client.screen != null || client.options.hideGui) {
			return;
		}
		Component text = Component.translatable("manual.copperworks.ghost.hint", keyName());
		int x = (g.guiWidth() - client.font.width(text)) / 2;
		g.fill(x - 4, 3, x + client.font.width(text) + 4, 15, 0x90000000);
		g.text(client.font, text, x, 5, 0xFFF0D9B0, false);
	}

	private static void tick(Minecraft client) {
		ManualGhost.tick(client);
		while (previous.consumeClick()) {
			if (client.screen == null) {
				ManualPin.flip(-1);
			}
		}
		while (next.consumeClick()) {
			if (client.screen == null) {
				ManualPin.flip(1);
			}
		}
		while (key.consumeClick()) {
			if (client.player == null || client.level == null || client.screen != null) {
				continue;
			}
			if (ManualGhost.active()) {
				client.setScreen(new GhostScreen());
				continue;
			}
			// Con el libro en la esquina y el manual en la mano, vuelve el de la esquina.
			if (ManualPin.active() && Manual.is(client.player.getMainHandItem())) {
				ManualPin.reopen();
				continue;
			}
			ManualScreen about = null;
			if (client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
				about = ManualScreen.about(null, new ItemStack(client.level.getBlockState(hit.getBlockPos()).getBlock()));
			}
			if (about == null) {
				about = ManualScreen.about(null, client.player.getMainHandItem());
			}
			if (about != null) {
				client.setScreen(about);
			} else if (ManualPin.active()) {
				ManualPin.reopen();
			} else {
				client.player.sendOverlayMessage(Component.translatable("manual.copperworks.no_entry", key.getTranslatedKeyMessage()));
			}
		}
	}
}

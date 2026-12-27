package dev.copperworks.client.guide;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * La tecla de la guía: con el ratón encima de una cosa del mod en el inventario, o mirando un bloque en el mundo, abre su
 * escena.
 */
public final class GuideKeys {
	private static KeyMapping key;
	/** La escena de lo que tiene el ratón encima en este fotograma, o null. */
	private static Scene hovered;

	private GuideKeys() {
	}

	public static void register(KeyMapping.Category category) {
		key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.copperworks.scene", InputConstants.KEY_I, category));
		PictureInPictureRendererRegistry.register(context -> new ScenePip<>(context.bufferSource(), ScenePip.State.class));

		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			Scene scene = Scenes.of(stack.getItem());
			if (scene != null) {
				// El buscador del creativo también pide descripciones, pero desde otro hilo.
				if (Minecraft.getInstance().isSameThread()) {
					hovered = scene;
				}
				lines.add(Component.translatable("tooltip.copperworks.scene", key.getTranslatedKeyMessage())
						.withStyle(ChatFormatting.DARK_GRAY));
			}
		});
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			// Cada fotograma se empieza sin nada señalado: la descripción, si sale, lo vuelve a poner.
			ScreenEvents.beforeExtract(screen).register((current, graphics, mouseX, mouseY, partialTick) -> hovered = null);
			ScreenKeyboardEvents.allowKeyPress(screen).register((current, event) -> {
				if (hovered != null && !(current instanceof SceneScreen) && matches(event)) {
					client.setScreen(new SceneScreen(hovered, current));
					return false;
				}
				return true;
			});
		});
		ClientTickEvents.END_CLIENT_TICK.register(GuideKeys::tick);
	}

	static boolean matches(KeyEvent event) {
		return key.matches(event);
	}

	private static void tick(Minecraft client) {
		while (key.consumeClick()) {
			if (client.player == null || client.screen != null) {
				continue;
			}
			Scene scene = null;
			if (client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
				scene = Scenes.of(client.level.getBlockState(hit.getBlockPos()).getBlock().asItem());
			}
			if (scene == null) {
				scene = Scenes.of(client.player.getMainHandItem().getItem());
			}
			if (scene == null) {
				client.player.sendOverlayMessage(
						Component.translatable("message.copperworks.no_scene", key.getTranslatedKeyMessage()));
			} else {
				client.setScreen(new SceneScreen(scene, null));
			}
		}
	}
}

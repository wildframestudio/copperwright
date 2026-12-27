package dev.copperworks.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.copperworks.CopperWorks;
import dev.copperworks.item.KnightArmorItem;
import dev.copperworks.item.KnightPowers;
import dev.copperworks.item.KnightSwordItem;
import dev.copperworks.net.KnightPowerPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * Las teclas de los siete poderes del Caballero y su indicador: con la armadura completa salen en una columna a la derecha,
 * cada uno con su tecla y la sombra de la recarga bajando.
 */
public final class KnightPowersHud implements HudElement {
	private static final Identifier ICONS = CopperWorks.id("textures/gui/abilities.png");
	private static final Identifier SLOT = CopperWorks.id("textures/gui/ability_slot.png");
	private static final int[] KEYS = { InputConstants.KEY_Z, InputConstants.KEY_V, InputConstants.KEY_B, InputConstants.KEY_N,
			InputConstants.KEY_J, InputConstants.KEY_U, InputConstants.KEY_Y };

	private final KeyMapping[] keys = new KeyMapping[KnightPowers.Power.values().length];

	static void register(KeyMapping.Category category) {
		KnightPowersHud hud = new KnightPowersHud();
		for (var power : KnightPowers.Power.values()) {
			// Las espadas fantasma iban en la K, que usan los shaders: con otro nombre, nadie se queda con la tecla vieja.
			String name = power == KnightPowers.Power.PHANTOM ? "ghost_swords" : power.name().toLowerCase(java.util.Locale.ROOT);
			hud.keys[power.ordinal()] = KeyMappingHelper.registerKeyMapping(new KeyMapping(
					"key.copperworks.power_" + name, KEYS[power.ordinal()], category));
		}
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			for (int i = 0; i < hud.keys.length; i++) {
				while (hud.keys[i].consumeClick()) {
					if (client.player != null && KnightArmorItem.wearing(client.player)) {
						ClientPlayNetworking.send(new KnightPowerPayload(i));
					}
				}
			}
		});
		HudElementRegistry.addLast(CopperWorks.id("knight_powers"), hud);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui || mc.player.isSpectator() || !KnightArmorItem.wearing(mc.player)) {
			return;
		}
		boolean armed = mc.player.getMainHandItem().getItem() instanceof KnightSwordItem;
		int x = graphics.guiWidth() - 26;
		int y = graphics.guiHeight() / 2 - keys.length * 23 / 2;
		for (var power : KnightPowers.Power.values()) {
			graphics.blit(RenderPipelines.GUI_TEXTURED, SLOT, x, y, 0, 0, 22, 22, 22, 22);
			graphics.blit(RenderPipelines.GUI_TEXTURED, ICONS, x + 3, y + 3, power.ordinal() * 16, 0, 16, 16, 112, 16);
			float left = mc.player.getCooldowns().getCooldownPercent(KnightPowers.probe(power), delta.getGameTimeDeltaPartialTick(false));
			if (!armed) {
				graphics.fill(x + 3, y + 3, x + 19, y + 19, 0xA0101018);
			}
			if (left > 0) {
				graphics.fill(x + 3, y + 19 - (int) Math.ceil(16 * left), x + 19, y + 19, 0xB0000000);
			}
			String key = keys[power.ordinal()].getTranslatedKeyMessage().getString();
			graphics.text(mc.font, key, x - mc.font.width(key) - 3, y + 7, left > 0 || !armed ? 0xFF808080 : 0xFFFFFFFF, true);
			y += 23;
		}
	}
}

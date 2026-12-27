package dev.copperworks.client.link;

import dev.copperworks.CopperWorks;
import dev.copperworks.item.LinkerItem;
import dev.copperworks.link.Linking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Junto a la mira: enchufe si se puede, cruz si no, candado si está lejos; y qué toca elegir. */
public final class LinkerHud implements HudElement {
	private static final int SIZE = 15;

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (!LinkerOverlay.holding(mc) || mc.options.hideGui || mc.screen != null) {
			return;
		}
		BlockPos aimed = LinkerOverlay.aimed(mc);
		Linking.Pending pending = Linking.pending(mc.player.getMainHandItem(), mc.level);
		String cursor = null;
		if (pending != null) {
			Linking.Check check = aimed == null || aimed.equals(pending.from()) ? Linking.Check.WRONG
					: Linking.check(mc.level, pending.option(), pending.from(), aimed);
			cursor = check == Linking.Check.OK ? "cursor_plug" : check == Linking.Check.TOO_FAR ? "cursor_lock" : "cursor_cross";
			Component hint = Component.translatable(pending.option().key() + ".next");
			graphics.centeredText(mc.font, hint, graphics.guiWidth() / 2, graphics.guiHeight() / 2 + 24, pending.option().color());
			graphics.centeredText(mc.font, Component.translatable("linker.copperworks.cancel_hint"), graphics.guiWidth() / 2,
					graphics.guiHeight() / 2 + 35, 0xFFB0A090);
		} else if (aimed != null && (Linking.configurable(mc.level, aimed) || LinkerItem.clientKnows.test(aimed))) {
			cursor = "cursor_plug";
		}
		if (cursor != null) {
			graphics.blit(RenderPipelines.GUI_TEXTURED, CopperWorks.id("textures/gui/linker/" + cursor + ".png"),
					graphics.guiWidth() / 2 + 5, graphics.guiHeight() / 2 + 4, 0, 0, SIZE, SIZE, SIZE, SIZE);
		}
	}
}

package dev.copperworks.client;

import java.util.List;

import dev.copperworks.CopperWorks;
import dev.copperworks.block.BeltFilterItemMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/** La pantalla del filtro de cinta. */
public class BeltFilterItemScreen extends AbstractContainerScreen<BeltFilterItemMenu> {
	private static final Identifier BACKGROUND = CopperWorks.id("textures/gui/belt_filter_gui.png");
	private static final int LIGHT = 0xFFEAF4FF;

	public BeltFilterItemScreen(BeltFilterItemMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, 166);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0f, 0f, 176, 166, 256, 256);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		// Sin el rótulo de "Inventario": ahí va la banda remachada del dibujo.
		g.text(font, title, 8, 4, LIGHT, false);
	}

	@Override
	protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		super.extractTooltip(g, mouseX, mouseY);
		if (hoveredSlot != null && hoveredSlot.index < BeltFilterItemMenu.SIZE && !hoveredSlot.hasItem() && menu.getCarried().isEmpty()) {
			g.setComponentTooltipForNextFrame(font, List.of(Component.translatable("gui.copperworks.belt.slot")), mouseX, mouseY);
		}
	}
}

package dev.copperworks.client;

import dev.copperworks.CopperWorks;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;

/** La ventana de cobre de la caja y el barril: 27 huecos. */
public class StorageCrateScreen extends AbstractContainerScreen<ChestMenu> {
	private static final Identifier BACKGROUND = CopperWorks.id("textures/gui/storage_crate.png");
	private static final int LIGHT = 0xFFEAF4FF;
	private static final int SOFT = 0xFFE0A582;

	public StorageCrateScreen(ChestMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, 168);
		inventoryLabelY = 74;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0f, 0f, 176, 168, 256, 256);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		g.text(font, title, 88 - font.width(title) / 2, 6, LIGHT, true);
		g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, SOFT, false);
	}
}

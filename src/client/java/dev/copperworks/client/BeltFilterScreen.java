package dev.copperworks.client;

import java.util.List;

import dev.copperworks.CopperWorks;
import dev.copperworks.block.BeltFilterMenu;
import dev.copperworks.block.BeltJunctionBlockEntity;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;

/** El divisor inteligente: por cada salida, un hueco con el objeto de filtro y un botón con lo que deja pasar. */
public class BeltFilterScreen extends AbstractContainerScreen<BeltFilterMenu> {
	private static final Identifier BACKGROUND = CopperWorks.id("textures/gui/smart_splitter_gui.png");
	private static final Identifier WIDGETS = CopperWorks.id("textures/gui/smart_splitter_widgets.png");
	private static final int LIGHT = 0xFFEAF4FF;
	private static final int DARK = 0xFF3B1D10;
	private static final int BUTTON_X = 80, BUTTON_W = 86, BUTTON_H = 18;
	private static final String[] SIDES = { "left", "front", "right" };

	public BeltFilterScreen(BeltFilterMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, 200);
		inventoryLabelX = 8;
		inventoryLabelY = 106;
	}

	private int buttonY(int output) {
		return BeltFilterMenu.FIRST_Y + output * BeltFilterMenu.ROW;
	}

	private int buttonAt(double mouseX, double mouseY) {
		for (int i = 0; i < 3; i++) {
			if (mouseX >= leftPos + BUTTON_X && mouseX < leftPos + BUTTON_X + BUTTON_W
					&& mouseY >= topPos + buttonY(i) && mouseY < topPos + buttonY(i) + BUTTON_H) {
				return i;
			}
		}
		return -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int button = buttonAt(event.x(), event.y());
		if (event.button() == 0 && button >= 0) {
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
			minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0f, 0f, 176, 200, 256, 256);
		for (int i = 0; i < 3; i++) {
			g.blit(RenderPipelines.GUI_TEXTURED, WIDGETS, leftPos + BUTTON_X, topPos + buttonY(i), 0f,
					buttonAt(mouseX, mouseY) == i ? BUTTON_H : 0f, BUTTON_W, BUTTON_H, 128, 64);
		}
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		g.text(font, title, 88 - font.width(title) / 2, 6, LIGHT, false);
		g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, DARK, false);
		for (int i = 0; i < 3; i++) {
			int y = BeltFilterMenu.FIRST_Y + i * BeltFilterMenu.ROW + 5;
			// "Izquierda" no cabe a tamaño normal en su recuadro: se encoge lo justo.
			Component side = Component.translatable("gui.copperworks.belt." + SIDES[i]);
			float scale = Math.min(1f, 45f / font.width(side));
			g.pose().pushMatrix();
			g.pose().translate(10f, y + 4f * (1f - scale));
			g.pose().scale(scale, scale);
			g.text(font, side, 0, 0, LIGHT, false);
			g.pose().popMatrix();
			// Con un filtro de 9 puesto, el botón lo dice.
			boolean many = menu.mode(i) == BeltJunctionBlockEntity.Filter.ITEM && menu.getSlot(i).getItem().getItem() instanceof dev.copperworks.item.BeltFilterItem;
			Component mode = Component.translatable("gui.copperworks.belt.mode." + (many ? "filter" : name(menu.mode(i))));
			g.text(font, mode, BUTTON_X + (BUTTON_W - font.width(mode)) / 2, y, LIGHT, true);
		}
	}

	private static String name(BeltJunctionBlockEntity.Filter filter) {
		return filter.name().toLowerCase(java.util.Locale.ROOT);
	}

	@Override
	protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		super.extractTooltip(g, mouseX, mouseY);
		int button = buttonAt(mouseX, mouseY);
		if (button >= 0) {
			g.setTooltipForNextFrame(font, Component.translatable("gui.copperworks.belt.help." + name(menu.mode(button))), mouseX, mouseY);
		} else if (hoveredSlot != null && hoveredSlot.index < 3 && !hoveredSlot.hasItem()) {
			g.setComponentTooltipForNextFrame(font, List.of(Component.translatable("gui.copperworks.belt.slot")), mouseX, mouseY);
		}
	}
}

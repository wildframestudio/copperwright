package dev.copperworks.client;

import dev.copperworks.CopperWorks;
import dev.copperworks.block.CompressorBlockEntity;
import dev.copperworks.block.CompressorMenu;
import dev.copperworks.item.AirTankItem;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Ventana del compresor (diseño de Blockbench: fondo 256x256 y piezas sueltas 256x64). */
public class CompressorScreen extends AbstractContainerScreen<CompressorMenu> {
	private static final Identifier BACKGROUND = CopperWorks.id("textures/gui/compressor_gui.png");
	private static final Identifier WIDGETS = CopperWorks.id("textures/gui/compressor_widgets.png");
	private static final int TITLE = 0xFFFFE08A, VALUE = 0xFFE8DFC6, BAD = 0xFFFF7A5C, GOOD = 0xFF7CE07C;
	/** Los dos tubos de cristal. */
	private static final int TUBE_Y = 30, TUBE_W = 14, TUBE_H = 52, WATER_X = 16, AIR_X = 170;

	public CompressorScreen(CompressorMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 200, 196);
		inventoryLabelY = -1000;
	}

	/** Cuánto está lleno el depósito de agua del compresor. */
	private float waterFraction() {
		return (float) menu.water() / CompressorBlockEntity.WATER_CAPACITY;
	}

	/** Cubos que hay, contando el que está a medio gastar. */
	private int buckets() {
		return Math.ceilDiv(menu.water(), CompressorBlockEntity.TICKS_PER_BUCKET);
	}

	private float airFraction() {
		ItemStack tank = menu.slots.get(0).getItem();
		return tank.getItem() instanceof AirTankItem ? (float) AirTankItem.air(tank) / AirTankItem.CAPACITY : 0f;
	}

	private void widget(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
		g.blit(RenderPipelines.GUI_TEXTURED, WIDGETS, leftPos + x, topPos + y, (float) u, (float) v, w, h, 256, 64);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0f, 0f, 200, 196, 256, 256);
		long now = System.currentTimeMillis();
		tube(g, WATER_X, 0, waterFraction());
		// Sobrecalentado, el tubo de aire se pone rojo y sale el aviso.
		tube(g, AIR_X, menu.overheated() ? 32 : 16, menu.overheated() ? Math.max(airFraction(), 0.25f) : airFraction());
		if (menu.overheated() && now / 400 % 2 == 0) {
			widget(g, 94, 25, 144, 0, 12, 12);
		}
		// Comprimiendo: el pistón sube y baja y por las tuberías corren el agua y el aire.
		int frame = menu.running() ? (int) (now / 120 % 4) : 0;
		widget(g, 88, 72, 48 + 24 * frame, 0, 24, 18);
		if (menu.running()) {
			flow(g, 30, 84, 8 * frame);
			flow(g, 116, 170, 32 + 8 * frame);
		}
		if (over(mouseX, mouseY, WATER_X, TUBE_Y, TUBE_W, TUBE_H)) {
			Component line = Component.translatable("gui.copperworks.compressor.water", buckets(), CompressorBlockEntity.TANK_BUCKETS);
			g.setTooltipForNextFrame(font, line, mouseX, mouseY);
		} else if (over(mouseX, mouseY, AIR_X, TUBE_Y, TUBE_W, TUBE_H)) {
			g.setTooltipForNextFrame(font, Component.translatable("gui.copperworks.compressor.air", Math.round(airFraction() * 100)), mouseX, mouseY);
		}
	}

	private boolean over(int mouseX, int mouseY, int x, int y, int width, int height) {
		return mouseX >= leftPos + x && mouseX < leftPos + x + width && mouseY >= topPos + y && mouseY < topPos + y + height;
	}

	/** Rellena un tubo de abajo arriba. */
	private void tube(GuiGraphicsExtractor g, int x, int u, float fraction) {
		int height = Math.round(TUBE_H * Math.clamp(fraction, 0f, 1f));
		if (height > 0) {
			widget(g, x, TUBE_Y + TUBE_H - height, u, TUBE_H - height, TUBE_W, height);
		}
	}

	/** Un tramo de tubería lleno de fichas de 8 píxeles (la última, recortada). */
	private void flow(GuiGraphicsExtractor g, int from, int to, int u) {
		for (int x = from; x < to; x += 8) {
			widget(g, x, 51, u, 56, Math.min(8, to - x), 6);
		}
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		GuiText.fitted(g, font, title, 100, 8, 136, TITLE);
		String status;
		if (menu.overheated()) {
			status = "hot";
		} else if (menu.running()) {
			status = "working";
		} else if (menu.slots.get(0).getItem().isEmpty()) {
			status = "no_tank";
		} else if (airFraction() >= 1f) {
			status = "full";
		} else {
			status = menu.power() == 0 ? "no_power" : "stopped";
		}
		int color = status.equals("hot") || status.equals("no_power") ? BAD : status.equals("working") || status.equals("full") ? GOOD : VALUE;
		GuiText.fitted(g, font, Component.translatable("gui.copperworks.compressor." + status), 100, 95, 166, color);
		Component water = Component.literal(buckets() + "/" + CompressorBlockEntity.TANK_BUCKETS);
		GuiText.fitted(g, font, water, 56, 32, 40, VALUE);
		GuiText.fitted(g, font, Component.literal(Math.round(airFraction() * 100) + "%"), 144, 32, 40, VALUE);
		GuiText.fitted(g, font, Component.translatable("gui.copperworks.compressor.label_water"), 56, 70, 40, VALUE);
		GuiText.fitted(g, font, Component.translatable("gui.copperworks.compressor.label_air"), 144, 70, 40, VALUE);
	}
}

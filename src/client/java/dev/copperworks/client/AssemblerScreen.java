package dev.copperworks.client;

import dev.copperworks.CopperWorks;
import dev.copperworks.block.AssemblerMenu;
import dev.copperworks.block.AssemblerPanelBlock;
import dev.copperworks.block.AssemblerPanelBlockEntity;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;

/** Terminal de la ensambladora. */
public class AssemblerScreen extends AbstractContainerScreen<AssemblerMenu> {
	private static final Identifier BACKGROUND = CopperWorks.id("textures/gui/assembler_gui.png");
	private static final Identifier WIDGETS = CopperWorks.id("textures/gui/assembler_widgets.png");
	private static final Identifier STORE = CopperWorks.id("textures/gui/assembler_store.png");
	/** El panel del almacén, pegado a la derecha de la terminal. */
	private static final int STORE_X = AssemblerMenu.STORE_X - 7, STORE_Y = AssemblerMenu.STORE_Y - 20, STORE_W = 66, STORE_H = 80;
	private static final int TEXT = 0xFF3B1D10;
	private static final int LIGHT = 0xFFE8DFC6;
	private static final int BAD = 0xFFFF8A70;
	private static final int GOOD = 0xFF8CE88C;

	/** Dónde caen los seis ingredientes (la ranura dibujada, de 18x18). */
	private static final int[][] NEED = { { 37, 22 }, { 64, 22 }, { 91, 22 }, { 37, 53 }, { 64, 53 }, { 91, 53 } };
	/** Botones: x, y, ancho, alto, número. */
	private static final int[][] BUTTONS = { { 30, 90, 12, 12, 4 }, { 74, 90, 12, 12, 5 }, { 90, 90, 12, 12, 6 }, { 108, 88, 60, 16, 7 } };

	public AssemblerScreen(AssemblerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, 228);
		inventoryLabelX = 8;
		inventoryLabelY = 134;
	}

	private AssemblerPanelBlockEntity panel() {
		return minecraft.level.getBlockEntity(menu.pos()) instanceof AssemblerPanelBlockEntity panel ? panel : null;
	}

	private boolean over(double mouseX, double mouseY, int x, int y, int w, int h) {
		return mouseX >= leftPos + x && mouseX < leftPos + x + w && mouseY >= topPos + y && mouseY < topPos + y + h;
	}

	private int buttonAt(double mouseX, double mouseY) {
		for (int[] b : BUTTONS) {
			if (over(mouseX, mouseY, b[0], b[1], b[2], b[3])) {
				return b[4];
			}
		}
		return -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int button = buttonAt(event.x(), event.y());
		if (event.button() == 0 && button >= 0) {
			// Con mayúsculas la cantidad va de 8 en 8.
			click(event.hasShiftDown() && (button == 4 || button == 5) ? button + 4 : button);
			return true;
		}
		// Pulsar un plano que no es el activo lo activa; pulsar el activo lo coge.
		AssemblerPanelBlockEntity panel = panel();
		for (int i = 0; panel != null && i < AssemblerPanelBlockEntity.PLANS; i++) {
			var slot = menu.slots.get(i);
			if (event.button() == 0 && !event.hasShiftDown() && menu.getCarried().isEmpty() && slot.hasItem() && panel.selected() != i
					&& over(event.x(), event.y(), slot.x - 1, slot.y - 1, 18, 18)) {
				click(i);
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	/** Pulsar en el almacén no es pulsar fuera: no se tira lo que se lleva en la mano. */
	@Override
	protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top) {
		return super.hasClickedOutside(mouseX, mouseY, left, top) && !over(mouseX, mouseY, STORE_X, STORE_Y, STORE_W, STORE_H);
	}

	private void click(int id) {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
		minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
	}

	private void widget(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
		g.blit(RenderPipelines.GUI_TEXTURED, WIDGETS, leftPos + x, topPos + y, u, v, w, h, 256, 64);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0f, 0f, 176, 228, 256, 256);
		g.blit(RenderPipelines.GUI_TEXTURED, STORE, leftPos + STORE_X, topPos + STORE_Y, 0f, 0f, STORE_W, STORE_H, 128, 128);
		AssemblerPanelBlockEntity panel = panel();
		int hover = buttonAt(mouseX, mouseY);
		widget(g, 30, 90, hover == 4 ? 12 : 0, 0, 12, 12);
		widget(g, 74, 90, hover == 5 ? 48 : 36, 0, 12, 12);
		widget(g, 90, 90, panel != null && panel.endless() ? 108 : hover == 6 ? 84 : 72, 0, 12, 12);
		boolean running = panel != null && panel.running();
		widget(g, 108, 88, (running ? 124 : 0) + (hover == 7 ? 62 : 0), 14, 60, 16);
		if (panel == null) {
			return;
		}
		widget(g, 7, 23 + panel.selected() * 25, 140, 32, 18, 18);
		var need = panel.shownNeed();
		for (int i = 0; i < need.size() && i < NEED.length; i++) {
			g.item(need.get(i), leftPos + NEED[i][0] + 1, topPos + NEED[i][1] + 1);
			if (panel.shownHave(i) < need.get(i).getCount()) {
				widget(g, NEED[i][0] - 4, NEED[i][1] + 19, 180, 32, 26, 9);
			}
		}
		if (!panel.shownResult().isEmpty()) {
			g.item(panel.shownResult(), leftPos + 143, topPos + 41);
			g.itemDecorations(font, panel.shownResult(), leftPos + 143, topPos + 41);
			if (panel.shownComplete() || status(panel).equals("ready")) {
				widget(g, 116, 42, 160, 32, 18, 12);
			}
		}
		if (panel.shownTime() > 0 && panel.progress() > 0) {
			widget(g, 30, 108, 0, 32, (int) (138 * Math.min(1f, panel.shownProgress(partialTick) / panel.shownTime())), 8);
		}
	}

	/** Al pasar por un material: qué es y dónde se consigue. */
	@Override
	protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		super.extractTooltip(g, mouseX, mouseY);
		AssemblerPanelBlockEntity panel = panel();
		if (panel == null) {
			return;
		}
		var need = panel.shownNeed();
		for (int i = 0; i < need.size() && i < NEED.length; i++) {
			if (over(mouseX, mouseY, NEED[i][0], NEED[i][1], 18, 18)) {
				g.setComponentTooltipForNextFrame(font, java.util.List.of(need.get(i).getHoverName(),
						MaterialSource.of(need.get(i)).copy().withStyle(net.minecraft.ChatFormatting.GRAY)), mouseX, mouseY);
			}
		}
		if (!panel.shownResult().isEmpty() && over(mouseX, mouseY, 138, 36, 26, 26)) {
			g.setTooltipForNextFrame(font, panel.shownResult(), mouseX, mouseY);
		}
	}

	private String status(AssemblerPanelBlockEntity panel) {
		var state = panel.getBlockState();
		if (panel.shownResult().isEmpty()) {
			return "no_plan";
		}
		if (!state.getValue(AssemblerPanelBlock.FORMED)) {
			return "not_formed";
		}
		if (state.getValue(AssemblerPanelBlock.POWER) == 0) {
			return "no_power";
		}
		if (!panel.running()) {
			return "ready";
		}
		return panel.shownComplete() ? "working" : "waiting";
	}

	private void centred(GuiGraphicsExtractor g, Component text, int x, int y, int color) {
		g.text(font, text, x - font.width(text) / 2, y, color, false);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		centred(g, title, 88, 6, LIGHT);
		centred(g, Component.translatable("gui.copperworks.assembler.store"), STORE_X + STORE_W / 2, STORE_Y + 7, TEXT);
		g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);
		AssemblerPanelBlockEntity panel = panel();
		boolean running = panel != null && panel.running();
		centred(g, Component.translatable("gui.copperworks.assembler." + (running ? "stop" : "start")), 138, 92, LIGHT);
		if (panel == null) {
			return;
		}
		if (panel.endless()) {
			// El infinito va dibujado: el de la fuente del juego no se entiende. Aquí el origen ya es la ventana.
			g.blit(RenderPipelines.GUI_TEXTURED, WIDGETS, 51, 93, 0f, 44f, 13, 7, 256, 64);
		} else {
			centred(g, Component.literal(Integer.toString(panel.quantity())), 58, 92, LIGHT);
		}
		var need = panel.shownNeed();
		for (int i = 0; i < need.size() && i < NEED.length; i++) {
			int have = panel.shownHave(i), count = need.get(i).getCount();
			centred(g, Component.literal(have + "/" + count), NEED[i][0] + 9, NEED[i][1] + 20, have >= count ? GOOD : BAD);
		}
		g.text(font, Component.translatable("gui.copperworks.assembler.done", panel.produced()), 33, 122, LIGHT, false);
		String status = status(panel);
		Component line = Component.translatable("gui.copperworks.assembler." + status);
		int color = status.equals("working") || status.equals("ready") ? 0xFF1F4A12 : status.equals("no_plan") ? TEXT : 0xFF6E140A;
		g.text(font, line, 168 - font.width(line), inventoryLabelY, color, false);
	}
}

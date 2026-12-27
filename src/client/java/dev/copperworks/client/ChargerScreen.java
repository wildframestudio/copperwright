package dev.copperworks.client;

import dev.copperworks.kinetic.Kinetics;
import dev.copperworks.CopperWorks;
import dev.copperworks.block.ChargerBlock;
import dev.copperworks.block.ChargerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import dev.copperworks.entity.CleanerRobot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/** Ventana de la terminal de la estación de carga (diseño de Blockbench: fondo 256x256 y piezas sueltas 256x64). */
public class ChargerScreen extends AbstractContainerScreen<ChargerMenu> {
	private static final Identifier TEXTURE = CopperWorks.id("textures/gui/charger_terminal.png");
	private static final Identifier WIDGETS = CopperWorks.id("textures/gui/charger_widgets.png");
	private static final int TITLE = 0xFFFFE08A, MEJORAS = 0xFFF08D6B, LABEL = 0xFF4FB878, VALUE = 0xFF7DFFA0, BUSY = 0xFFFFC23C, BAD = 0xFFFF7A5C;
	/** La pantalla verde: de dónde a dónde van los datos, a la derecha del retrato. */
	private static final int INFO_LEFT = 82, INFO_RIGHT = 168, INFO_MIDDLE = 125;
	private static final int BUTTON_X = 48, BUTTON_Y = 122, BUTTON_W = 160, BUTTON_H = 16;

	public ChargerScreen(ChargerMenu menu, Inventory inv, Component title) {
		super(menu, inv, title, 256, 222);
		inventoryLabelY = 1000;
	}

	private static final Identifier TABS = CopperWorks.id("textures/gui/charger_tabs.png");
	private static final int MAX_TABS = 7;

	/** Primera pestaña visible cuando hay más robots de los que caben. */
	private int firstTab() {
		return Math.max(0, menu.selected() - (MAX_TABS - 1));
	}

	private int tabAt(double mouseX, double mouseY) {
		double x = mouseX - leftPos - 8, y = mouseY - topPos + 24;
		int i = (int) Math.floor(x / 30);
		return y >= -2 && y < 24 && x >= 0 && i < MAX_TABS && x - i * 30 < 28 && firstTab() + i < menu.robots() ? firstTab() + i : -1;
	}

	private void select(int robot) {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
		minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ChargerMenu.BUTTON_TAB + robot);
	}

	@Override
	protected void init() {
		super.init();
		// Se centra contando también las pestañas de arriba; en ventanas muy bajas manda que no se corte por abajo.
		topPos = Math.min(topPos + 12, height - imageHeight);
	}

	private boolean overReset(double mouseX, double mouseY) {
		double x = mouseX - leftPos - BUTTON_X, y = mouseY - topPos - BUTTON_Y;
		return x >= 0 && x < BUTTON_W && y >= 0 && y < BUTTON_H;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0) {
			int tab = tabAt(event.x(), event.y());
			if (tab >= 0) {
				select(tab);
				return true;
			}
			// Flechas para pasar de una en una cuando no caben todas.
			double ax = event.x() - leftPos, ay = event.y() - topPos;
			if (menu.robots() > MAX_TABS && ay >= -18 && ay < -6) {
				if (ax >= -2 && ax < 8 && menu.selected() > 0) {
					select(menu.selected() - 1);
					return true;
				}
				if (ax >= 218 && ax < 228 && menu.selected() < menu.robots() - 1) {
					select(menu.selected() + 1);
					return true;
				}
			}
		}
		if (event.button() == 0 && overReset(event.x(), event.y())) {
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
			minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ChargerMenu.BUTTON_RESET);
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	private void widget(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
		g.blit(RenderPipelines.GUI_TEXTURED, WIDGETS, x, y, (float) u, (float) v, w, h, 256, 64);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		int x = leftPos, y = topPos;
		g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0f, 0f, 256, 222, 256, 256);
		for (int i = 0; i < MAX_TABS && firstTab() + i < menu.robots(); i++) {
			boolean chosen = firstTab() + i == menu.selected();
			// La elegida sube un poco: así solo se funde con el borde y no tapa el título.
			int tx = x + 8 + i * 30, ty = y - (chosen ? 26 : 24);
			g.blit(RenderPipelines.GUI_TEXTURED, TABS, tx, ty, chosen ? 28f : 0f, 0f, 28, chosen ? 28 : 24, 64, 64);
			g.blit(RenderPipelines.GUI_TEXTURED, BeaconScreen.icon(menu.type(firstTab() + i)), tx + 6, ty + 4, 0f, 0f, 16, 16, 16, 16);
		}
		if (menu.robots() > MAX_TABS) {
			g.blit(RenderPipelines.GUI_TEXTURED, TABS, x - 2, y - 18, 16f, 32f, 8, 12, 64, 64);
			g.blit(RenderPipelines.GUI_TEXTURED, TABS, x + 218, y - 18, 24f, 32f, 8, 12, 64, 64);
		}
		widget(g, x + BUTTON_X, y + BUTTON_Y, 0, overReset(mouseX, mouseY) ? 16 : 0, BUTTON_W, BUTTON_H);
		// Batería: 20 segmentos, verdes, amarillos o rojos según lo que quede.
		int battery = menu.battery(), max = menu.maxBattery();
		int u = battery * 4 <= max ? 176 : battery * 2 <= max ? 169 : 162;
		int cells = (battery * 20 + max - 1) / max;
		for (int n = 0; n < cells && n < 20; n++) {
			widget(g, x + 15 + 6 * n, y + 103, u, 0, 5, 10);
		}
		// El engranaje gira tanto más deprisa cuanto más giro llega; el rayo late mientras carga.
		long now = System.currentTimeMillis();
		int power = Kinetics.gear(menu.power());
		int frame = power == 0 ? 0 : (int) (now / (240 / power) % 4);
		widget(g, x + 13, y + 154, 24 * frame, 32, 24, 24);
		boolean charging = menu.hasRobot() && menu.activity() == 2 && power > 0;
		widget(g, x + 219, y + 154, !charging ? 96 : now / 350 % 2 == 0 ? 120 : 144, 32, 24, 24);
		// Robot en 3D dentro de su cuadro.
		CleanerRobot robot = findRobot();
		if (robot != null) {
			InventoryScreen.extractEntityInInventoryFollowsMouse(g, x + 13, y + 29, x + 73, y + 97,
					robot instanceof dev.copperworks.entity.HarvesterRobot flyer && flyer.isAirborne() ? 30 : robot instanceof dev.copperworks.entity.GuardianRobot ? 28 : robot instanceof dev.copperworks.entity.MechanicRobot ? 34 : 38, 0.0625f, mouseX, mouseY, robot);
		}
		if (over(mouseX, mouseY, 13, 154, 24, 24)) {
			g.setTooltipForNextFrame(font, Component.translatable("gui.copperworks.charger.power", menu.power()), mouseX, mouseY);
		} else if (over(mouseX, mouseY, 13, 101, 158, 14)) {
			g.setTooltipForNextFrame(font, Component.translatable("gui.copperworks.charger.battery").append(": " + battery + "/" + max), mouseX, mouseY);
		}
	}

	private boolean over(double mouseX, double mouseY, int x, int y, int w, int h) {
		double dx = mouseX - leftPos - x, dy = mouseY - topPos - y;
		return dx >= 0 && dx < w && dy >= 0 && dy < h;
	}

	/** Las mejoras puestas que no valen para el robot de esta pestaña se ven apagadas. */
	@Override
	protected void extractSlot(GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY) {
		super.extractSlot(g, slot, mouseX, mouseY);
		if (menu.robots() > 0 && slot.container != minecraft.player.getInventory()
				&& slot.getItem().getItem() instanceof dev.copperworks.item.UpgradeItem item
				&& !item.upgrade.appliesTo(menu.type(menu.selected()))) {
			g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0xB0101014);
		}
	}

	private CleanerRobot findRobot() {
		var level = minecraft.level;
		if (level == null || !menu.hasRobot()) {
			return null;
		}
		BlockState state = level.getBlockState(menu.pos());
		if (!(state.getBlock() instanceof ChargerBlock)) {
			return null;
		}
		BlockPos hangar = ChargerBlock.hangarOf(state, menu.pos());
		if (!(level.getBlockEntity(hangar) instanceof dev.copperworks.block.ChargerBlockEntity station) || menu.selected() >= station.beacons().size()) {
			return null;
		}
		BlockPos beacon = station.beacons().get(menu.selected());
		for (CleanerRobot robot : level.getEntitiesOfClass(CleanerRobot.class, new net.minecraft.world.phys.AABB(hangar).inflate(64))) {
			if (robot.syncedBeacon().equals(beacon)) {
				return robot;
			}
		}
		return null;
	}

	private void row(GuiGraphicsExtractor g, int y, String key, Component value) {
		g.text(font, Component.translatable("gui.copperworks.charger." + key), INFO_LEFT, y, LABEL, false);
		g.text(font, value, INFO_RIGHT - font.width(value), y, VALUE, false);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		GuiText.fitted(g, font, title, 128, 8, 170, TITLE);
		GuiText.fitted(g, font, Component.translatable("gui.copperworks.charger.reset"), BUTTON_X + BUTTON_W / 2, BUTTON_Y + 4, BUTTON_W - 8, TITLE);
		GuiText.fitted(g, font, Component.translatable("gui.copperworks.charger.upgrades"), 214, 29, 62, MEJORAS);
		Component name = menu.robots() == 0 ? Component.translatable("gui.copperworks.charger.no_beacons")
				: Component.translatable("gui.copperworks.beacon." + menu.type(menu.selected()).name().toLowerCase(java.util.Locale.ROOT));
		GuiText.fitted(g, font, name, INFO_MIDDLE, 31, 90, TITLE);
		int activity = menu.activity();
		int color = !menu.hasRobot() ? LABEL : activity == 4 || activity == 9 ? BAD : activity == 2 || activity == 3 ? BUSY : VALUE;
		GuiText.fitted(g, font, Component.translatable(!menu.hasRobot() ? "gui.copperworks.charger.no_robot" : "gui.copperworks.charger.activity." + activity),
				INFO_MIDDLE, 48, 86, color);
		row(g, 63, "oxide", Component.translatable("gui.copperworks.charger.stage." + menu.stage()).append(menu.waxed() ? Component.literal(" *") : Component.empty()));
		row(g, 75, "spin", Component.literal(menu.power() + " RPM"));
		// El mecánico va a por cualquiera de la base: no tiene radio.
		boolean unlimited = menu.robots() > 0 && menu.type(menu.selected()) == dev.copperworks.block.RobotType.MECHANIC;
		row(g, 87, "radius", unlimited ? Component.translatable("gui.copperworks.charger.unlimited")
				: Component.translatable("gui.copperworks.charger.blocks", menu.radius()));
		Component count = Component.literal(menu.battery() + "/" + menu.maxBattery());
		g.text(font, count, 168 - font.width(count), 104, VALUE, false);
	}
}

package dev.copperworks.client;

import dev.copperworks.CopperWorks;
import dev.copperworks.block.BeaconMenu;
import dev.copperworks.block.RobotType;
import dev.copperworks.entity.CleanerRobot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Panel de la baliza: una pestaña por tipo de robot, el robot en 3D, lo que cuesta y el botón para crearlo. */
public class BeaconScreen extends AbstractContainerScreen<BeaconMenu> {
	private static final Identifier BACKGROUND = CopperWorks.id("textures/gui/beacon_gui.png");
	private static final Identifier TAB_ON = CopperWorks.id("textures/gui/beacon_tab_on.png");
	private static final Identifier TAB_OFF = CopperWorks.id("textures/gui/beacon_tab_off.png");
	private static final Identifier TAB_LOCKED = CopperWorks.id("textures/gui/beacon_tab_locked.png");
	/** Huecos en la barra de pestañas: los que no tienen robot todavía salen con candado. */
	private static final int TABS = 4;
	private static final int TITLE = 0xFF3B1D10;
	private static final int LIGHT = 0xFFE8DFC6;
	private static final int GREY = 0xFF8A8580;
	private static final int BAD = 0xFFFF7A5C;
	private static final int GOOD = 0xFF7CE07C;

	private RobotType selected = RobotType.CLEANER;
	/** Al abrir se enseña la pestaña del robot que ya hay. */
	private boolean opened;
	/** Eliminar pide un segundo clic: hasta cuándo vale el primero. */
	private long confirmUntil;
	/** Robot de muestra, solo para dibujarlo en el panel. */
	private CleanerRobot preview;

	public BeaconScreen(BeaconMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, 158);
	}

	private boolean canBuy() {
		return menu.paired() && menu.type() == null && selected.canPay(minecraft.player);
	}

	/** En la pestaña del robot creado, el botón sirve para eliminarlo. */
	private boolean removing() {
		return menu.type() == selected;
	}

	private boolean confirming() {
		return System.currentTimeMillis() < confirmUntil;
	}

	private boolean overButton(double mouseX, double mouseY) {
		double x = mouseX - leftPos, y = mouseY - topPos;
		return x >= 50 && x < 126 && y >= 134 && y < 152;
	}

	/** La pestaña bajo el ratón, o -1. */
	private int tabAt(double mouseX, double mouseY) {
		double x = mouseX - leftPos - 8, y = mouseY - topPos;
		return y >= -22 && y < 2 && x >= 0 && x < TABS * 30 && x % 30 < 28 ? (int) (x / 30) : -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0) {
			int tab = tabAt(event.x(), event.y());
			if (tab >= 0 && tab < RobotType.values().length) {
				selected = RobotType.values()[tab];
				preview = null;
				opened = true;
				confirmUntil = 0;
				click();
				return true;
			}
			if (overButton(event.x(), event.y()) && removing()) {
				click();
				if (confirming()) {
					confirmUntil = 0;
					minecraft.gameMode.handleInventoryButtonClick(menu.containerId, BeaconMenu.REMOVE);
				} else {
					confirmUntil = System.currentTimeMillis() + 3000;
				}
				return true;
			}
			if (overButton(event.x(), event.y()) && canBuy()) {
				click();
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, selected.ordinal());
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	private void click() {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		if (!opened && menu.type() != null) {
			selected = menu.type();
			preview = null;
			opened = true;
		}
		// Las pestañas sin elegir van por detrás del panel y la elegida por delante, como las del juego.
		for (int tab = 0; tab < TABS; tab++) {
			if (tab != selected.ordinal()) {
				tab(g, tab, tab >= RobotType.values().length ? TAB_LOCKED : TAB_OFF);
			}
		}
		g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0f, 0f, 176, 158, 256, 256);
		tab(g, selected.ordinal(), TAB_ON);
		for (RobotType type : RobotType.values()) {
			g.blit(RenderPipelines.GUI_TEXTURED, icon(type), leftPos + 14 + type.ordinal() * 30, topPos - (type == selected ? 18 : 16), 0f, 0f, 16, 16, 16, 16);
		}
		model(g);
		boolean enabled = removing() || canBuy();
		int v = !enabled ? 36 : overButton(mouseX, mouseY) ? 18 : 0;
		// Para eliminar, el mismo botón teñido de rojo.
		g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos + 50, topPos + 134, 176f, v, 76, 18, 256, 256, removing() ? 0xFFFF7060 : -1);
		// El fondo trae tres huecos; con cuatro ingredientes se dibujan cuatro más juntos.
		boolean crowded = selected.cost().size() > 3;
		if (crowded) {
			g.fill(leftPos + 87, topPos + 60, leftPos + 167, topPos + 80, 0xFF2C2E34);
		}
		int i = 0;
		for (ItemStack price : selected.cost()) {
			int x = leftPos + (crowded ? 89 + i * 20 : 90 + i * 22);
			if (crowded) {
				slot(g, x - 1, topPos + 60);
			}
			g.item(price, x, topPos + 62);
			g.itemDecorations(font, price, x, topPos + 62);
			i++;
		}
		int tab = tabAt(mouseX, mouseY);
		if (tab >= 0) {
			g.setTooltipForNextFrame(font, Component.translatable(tab < RobotType.values().length ? name(RobotType.values()[tab])
					: "gui.copperworks.beacon.soon"), mouseX, mouseY);
		}
	}

	/** Un hueco igual que los pintados en el fondo, de 18 de ancho. */
	private static void slot(GuiGraphicsExtractor g, int x, int y) {
		g.fill(x, y, x + 18, y + 20, 0xFF70361E);
		g.fill(x + 1, y + 1, x + 17, y + 19, 0xFF5C606A);
		g.fill(x + 1, y + 1, x + 16, y + 18, 0xFF1A1B1F);
		g.fill(x + 2, y + 2, x + 16, y + 18, 0xFF24262C);
	}

	private void tab(GuiGraphicsExtractor g, int tab, Identifier sprite) {
		// La elegida sube un poco: así solo se funde con el borde y no tapa el panel.
		g.blit(RenderPipelines.GUI_TEXTURED, sprite, leftPos + 8 + tab * 30, topPos - (tab == selected.ordinal() ? 22 : 20), 0f, 0f, 28, 24, 28, 24);
	}

	static Identifier icon(RobotType type) {
		return CopperWorks.id("textures/gui/robot_icon_" + type.name().toLowerCase(java.util.Locale.ROOT) + ".png");
	}

	private static String name(RobotType type) {
		return "gui.copperworks.beacon." + type.name().toLowerCase(java.util.Locale.ROOT);
	}

	/** El robot de la pestaña elegida, girando despacio. */
	private void model(GuiGraphicsExtractor g) {
		if (preview == null) {
			preview = selected.entity().create(minecraft.level, EntitySpawnReason.LOAD);
		}
		var renderer = minecraft.getEntityRenderDispatcher().getRenderer(preview);
		var state = renderer.createRenderState(preview, 1f);
		state.lightCoords = 15728880;
		state.shadowPieces.clear();
		state.outlineColor = 0;
		if (state instanceof LivingEntityRenderState living) {
			living.bodyRot = (System.currentTimeMillis() % 9000) / 25f;
			living.yRot = 0;
			living.xRot = 0;
		}
		// El cosechador tiene alas: un poco más pequeño para que quepan.
		g.entity(state, selected == RobotType.HARVESTER ? 38f : selected == RobotType.GUARDIAN ? 34f : selected == RobotType.MECHANIC ? 44f : 48f, new Vector3f(0f, 0.6f, 0f), new Quaternionf().rotationZ((float) Math.PI).rotateX(-0.35f), null,
				leftPos + 8, topPos + 22, leftPos + 80, topPos + 108);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		g.text(font, title, 8, 7, TITLE, false);
		// Los nombres largos se encogen para que quepan en su placa.
		Component robotName = Component.translatable(name(selected));
		float nameScale = Math.min(1f, 76f / font.width(robotName));
		g.pose().pushMatrix();
		g.pose().translate(90f, 32f - 4f * nameScale);
		g.pose().scale(nameScale, nameScale);
		g.text(font, robotName, 0, 0, LIGHT, false);
		g.pose().popMatrix();
		g.text(font, Component.translatable("gui.copperworks.beacon.cost"), 90, 50, LIGHT, false);
		Component button = Component.translatable("gui.copperworks.beacon." + (!removing() ? "create" : confirming() ? "confirm" : "remove"));
		g.text(font, button, 88 - font.width(button) / 2, 139, removing() || canBuy() ? LIGHT : GREY, false);
		String status = !menu.paired() ? "unpaired" : menu.type() != null ? "active" : !selected.canPay(minecraft.player) ? "materials" : "ready";
		Component line = Component.translatable("gui.copperworks.beacon." + status);
		int color = status.equals("unpaired") || status.equals("materials") ? BAD : status.equals("ready") || status.equals("active") ? GOOD : LIGHT;
		g.text(font, line, 88 - font.width(line) / 2, 116, color, false);
	}
}

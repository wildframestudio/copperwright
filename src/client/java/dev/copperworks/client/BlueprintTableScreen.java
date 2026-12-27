package dev.copperworks.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import dev.copperworks.CopperWorks;
import dev.copperworks.block.BlueprintTableData;
import dev.copperworks.block.BlueprintTableMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * La mesa de planos: a la izquierda los planos (los bloqueados dicen qué hay que conseguir), en el centro el tablero.
 * Para dibujar se unen los puntos en orden; solo se ven los números de los dos siguientes, así que el dibujo va
 * apareciendo. La tinta se va gastando y los errores cuestan más.
 */
public class BlueprintTableScreen extends AbstractContainerScreen<BlueprintTableMenu> {
	private static final Identifier BACKGROUND = CopperWorks.id("textures/gui/blueprint_table_gui.png");
	private static final Identifier WIDGETS = CopperWorks.id("textures/gui/blueprint_table_widgets.png");
	private static final int LIGHT = 0xFFEAF4FF;
	private static final int DARK = 0xFF3B1D10;
	private static final int INK = 0xFFF2F8FF;
	private static final int BAD = 0xFFFF9A80;
	private static final int GOOD = 0xFF9CF09C;

	/** El tablero y dónde cae dentro el dibujo (de 160x80). */
	private static final int BOARD_X = 56, BOARD_Y = 18, BOARD_W = 192, BOARD_H = 102;
	private static final int DRAWING_X = BOARD_X + 16, DRAWING_Y = BOARD_Y + 15;
	/** El dibujo se aplasta un poco para que la frase de abajo no tape los puntos. */
	private static final float DRAWING_SCALE_Y = 0.85f;
	private static final int DRAW_X = 186, COPY_X = 28, BUTTON_Y = 126;

	/** Un punto del tablero; los de pega no tienen sitio en el orden. */
	private record Dot(int x, int y, int order) {
	}

	private final List<Dot> dots = new ArrayList<>();
	/** El plano cuyo dibujo está puesto, o -1. */
	private int shown = -1;
	private int reached;
	private float ink;
	private boolean sent;
	/** Aviso tras terminar o quedarse sin tinta, y cuántos ticks le quedan. */
	private Component notice;
	private int noticeTicks;
	private int age;
	/** Filas de planos que se han pasado con la rueda del ratón. */
	private int scroll;

	public BlueprintTableScreen(BlueprintTableMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 256, 240);
		inventoryLabelX = 48;
		inventoryLabelY = 149;
	}

	// --- El dibujo ---

	@Override
	protected void containerTick() {
		super.containerTick();
		age++;
		if (noticeTicks > 0) {
			noticeTicks--;
		}
		int drawing = menu.drawing();
		if (drawing != shown) {
			shown = drawing;
			if (drawing >= 0) {
				start(menu.view(drawing));
			}
		}
		if (drawing >= 0 && !sent) {
			// Unos dos segundos de tinta por punto.
			ink -= 100f / (menu.view(drawing).points().size() * 40f);
			if (ink <= 0f) {
				ink = 0f;
				finish(BlueprintTableMenu.FAIL, "failed", SoundEvents.ITEM_BREAK.value());
			}
		}
	}

	private void start(BlueprintTableData.View view) {
		dots.clear();
		for (int i = 0; i < view.points().size(); i++) {
			dots.add(new Dot(DRAWING_X + view.points().get(i).get(0), DRAWING_Y + Math.round(view.points().get(i).get(1) * DRAWING_SCALE_Y), i));
		}
		// Puntos de pega: los planos difíciles tienen más.
		Random random = new Random();
		for (int tries = 0, added = 0; added < (view.ink() - 1) * 3 && tries < 200; tries++) {
			int x = DRAWING_X + 4 + random.nextInt(152), y = DRAWING_Y + 4 + random.nextInt(60);
			if (dots.stream().allMatch(d -> Math.abs(d.x - x) + Math.abs(d.y - y) > 18)) {
				dots.add(new Dot(x, y, -1));
				added++;
			}
		}
		reached = 0;
		ink = 100f;
		sent = false;
		notice = null;
	}

	private void finish(int button, String message, net.minecraft.sounds.SoundEvent sound) {
		sent = true;
		notice = Component.translatable("gui.copperworks.table." + message);
		noticeTicks = 50;
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, 1f));
		send(button);
	}

	private boolean clickDot(double mouseX, double mouseY) {
		for (Dot dot : dots) {
			if (Math.abs(mouseX - leftPos - dot.x) > 5 || Math.abs(mouseY - topPos - dot.y) > 5) {
				continue;
			}
			if (dot.order >= 0 && dot.order < reached) {
				return true;
			}
			int count = menu.view(shown).points().size();
			if (dot.order == reached) {
				reached++;
				// Cada punto suena un poco más agudo.
				minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 0.8f + reached * 0.06f));
				if (reached == count) {
					finish(BlueprintTableMenu.SUCCESS, "done", SoundEvents.PLAYER_LEVELUP);
				}
			} else {
				ink = Math.max(0f, ink - 12f);
				minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 0.4f));
			}
			return true;
		}
		return false;
	}

	// --- Los clics ---

	private boolean over(double mouseX, double mouseY, int x, int y, int w, int h) {
		return mouseX >= leftPos + x && mouseX < leftPos + x + w && mouseY >= topPos + y && mouseY < topPos + y + h;
	}

	private int cellAt(double mouseX, double mouseY) {
		for (int i = 0; i < 10 && i + scroll * 2 < menu.data().designs().size(); i++) {
			if (over(mouseX, mouseY, 8 + i % 2 * 22, 20 + i / 2 * 20, 20, 20)) {
				return i + scroll * 2;
			}
		}
		return -1;
	}

	/** Filas de planos que no caben en las cinco que se ven. */
	private int hidden() {
		return Math.max(0, (menu.data().designs().size() + 1) / 2 - 5);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		if (menu.drawing() < 0 && over(mouseX, mouseY, 4, 18, 52, 104) && hidden() > 0) {
			scroll = Math.clamp(scroll - (int) Math.signum(vertical), 0, hidden());
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
	}

	private boolean free() {
		return minecraft.player.hasInfiniteMaterials();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double x = event.x(), y = event.y();
		if (event.button() == 0) {
			if (menu.drawing() >= 0) {
				if (!sent && shown >= 0 && clickDot(x, y)) {
					return true;
				}
			} else if (cellAt(x, y) >= 0) {
				send(cellAt(x, y));
				notice = null;
				click();
				return true;
			} else if (over(x, y, DRAW_X, BUTTON_Y, 42, 20)) {
				if (menu.canDraw(menu.selected(), free())) {
					send(BlueprintTableMenu.DRAW);
					click();
				}
				return true;
			} else if (over(x, y, COPY_X, BUTTON_Y, 42, 20)) {
				if (menu.canCopy(free())) {
					send(BlueprintTableMenu.COPY);
					click();
				}
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	private void click() {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
	}

	private void send(int id) {
		minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
	}

	// --- Dibujarlo ---

	private void widget(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
		g.blit(RenderPipelines.GUI_TEXTURED, WIDGETS, leftPos + x, topPos + y, u, v, w, h, 128, 128);
	}

	private void button(GuiGraphicsExtractor g, int mouseX, int mouseY, int x, int w, int v, boolean enabled) {
		widget(g, x, BUTTON_Y, !enabled ? w * 2 : over(mouseX, mouseY, x, BUTTON_Y, w, 20) ? w : 0, v, w, 20);
	}

	/** Una línea de tinta de dos píxeles; {@code part} es cuánto de ella está trazado. */
	private void line(GuiGraphicsExtractor g, Dot a, Dot b, float part) {
		int steps = Math.max(Math.abs(b.x - a.x), Math.abs(b.y - a.y));
		for (int i = 0; i <= steps * part; i++) {
			float t = steps == 0 ? 0f : (float) i / steps;
			int x = leftPos + Math.round(a.x + (b.x - a.x) * t), y = topPos + Math.round(a.y + (b.y - a.y) * t);
			g.fill(x - 1, y - 1, x + 1, y + 1, INK);
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0f, 0f, 256, 240, 256, 256);
		boolean drawing = menu.drawing() >= 0 && shown >= 0;
		var designs = menu.data().designs();
		for (int i = scroll * 2; i < designs.size() && i < scroll * 2 + 10; i++) {
			int x = 8 + i % 2 * 22, y = 20 + (i / 2 - scroll) * 20;
			int u = menu.selected() == i ? 20 : !drawing && over(mouseX, mouseY, x, y, 20, 20) ? 40 : 0;
			widget(g, x, y, u, 0, 20, 20);
			g.item(designs.get(i).result(), leftPos + x + 2, topPos + y + 2);
			if (!designs.get(i).unlocked()) {
				widget(g, x, y, 60, 0, 20, 20);
			}
		}
		if (hidden() > 0) {
			// La barra que dice que hay más planos con la rueda.
			int height = 100 * 5 / (hidden() + 5);
			int top = topPos + 20 + (100 - height) * scroll / hidden();
			g.fill(leftPos + 51, topPos + 20, leftPos + 54, topPos + 120, 0x80000000);
			g.fill(leftPos + 51, top, leftPos + 54, top + height, INK);
		}
		button(g, mouseX, mouseY, DRAW_X, 42, 20, !drawing && menu.canDraw(menu.selected(), free()));
		button(g, mouseX, mouseY, COPY_X, 42, 40, !drawing && menu.canCopy(free()));
		if (drawing) {
			board(g);
		} else {
			summary(g);
		}
	}

	/** Los puntos, las líneas ya trazadas y la tinta que queda. */
	private void board(GuiGraphicsExtractor g) {
		List<Dot> real = dots.stream().filter(d -> d.order >= 0).toList();
		for (int i = 1; i < reached; i++) {
			line(g, real.get(i - 1), real.get(i), 1f);
		}
		if (reached == real.size()) {
			line(g, real.get(reached - 1), real.get(0), 1f);
		}
		for (Dot dot : dots) {
			boolean done = dot.order >= 0 && dot.order < reached;
			boolean next = dot.order == reached;
			widget(g, dot.x - 3, dot.y - 3, done ? 14 : next && age % 10 < 6 ? 7 : 0, 60, 7, 7);
		}
		// La barra de tinta.
		widget(g, BOARD_X + 36, BOARD_Y + 3, 0, 74, 122, 7);
		widget(g, BOARD_X + 37, BOARD_Y + 4, 0, 68, Math.round(120 * ink / 100f), 5);
	}

	/** Lo que hace falta para el plano elegido. */
	private void summary(GuiGraphicsExtractor g) {
		BlueprintTableData.View view = menu.view(menu.selected());
		if (view == null) {
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate(leftPos + BOARD_X + 8, topPos + BOARD_Y + 22);
		g.pose().scale(3f, 3f);
		g.item(view.result(), 0, 0);
		g.pose().popMatrix();
		if (view.unlocked()) {
			List<ItemStack> materials = view.materials();
			for (int i = 0; i < materials.size(); i++) {
				g.item(materials.get(i), leftPos + BOARD_X + 70 + i % 2 * 60, topPos + BOARD_Y + 36 + i / 2 * 22);
			}
		} else {
			g.item(view.requires(), leftPos + BOARD_X + 70, topPos + BOARD_Y + 40);
		}
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		g.text(font, title, 128 - font.width(title) / 2, 6, LIGHT, false);
		g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, DARK, false);
		centred(g, Component.translatable("gui.copperworks.table.trace"), COPY_X + 21, BUTTON_Y + 6, LIGHT);
		centred(g, Component.translatable("gui.copperworks.table.draw"), DRAW_X + 21, BUTTON_Y + 6, LIGHT);
		if (menu.drawing() >= 0) {
			// Los números de los dos puntos siguientes.
			for (Dot dot : dots) {
				if (dot.order >= reached && dot.order < reached + 2) {
					g.text(font, Integer.toString(dot.order + 1), dot.x + 4, dot.y - 8, dot.order == reached ? GOOD : LIGHT, true);
				}
			}
			centred(g, Component.translatable("gui.copperworks.table.join"), BOARD_X + BOARD_W / 2, BOARD_Y + BOARD_H - 15, LIGHT);
			return;
		}
		BlueprintTableData.View view = menu.view(menu.selected());
		if (view == null) {
			centred(g, Component.translatable("gui.copperworks.table.pick"), BOARD_X + BOARD_W / 2, BOARD_Y + 46, LIGHT);
		} else {
			g.text(font, view.result().getHoverName(), BOARD_X + 8, BOARD_Y + 7, LIGHT, true);
			if (view.unlocked()) {
				g.text(font, Component.translatable("gui.copperworks.table.need"), BOARD_X + 70, BOARD_Y + 23, LIGHT, false);
				List<ItemStack> materials = view.materials();
				for (int i = 0; i < materials.size(); i++) {
					int have = menu.have(materials.get(i)), need = materials.get(i).getCount();
					g.text(font, have + "/" + need, BOARD_X + 90 + i % 2 * 60, BOARD_Y + 40 + i / 2 * 22, free() || have >= need ? GOOD : BAD, true);
				}
			} else {
				g.text(font, Component.translatable("gui.copperworks.table.unlock"), BOARD_X + 70, BOARD_Y + 27, BAD, true);
				// Los nombres largos pasan a la línea siguiente.
				var name = font.split(view.requires().getHoverName(), BOARD_W - 96);
				for (int i = 0; i < name.size(); i++) {
					g.text(font, name.get(i), BOARD_X + 90, BOARD_Y + 41 + i * 10, LIGHT, true);
				}
			}
		}
		if (noticeTicks > 0 && notice != null) {
			centred(g, notice, BOARD_X + BOARD_W / 2, BOARD_Y + BOARD_H - 12, notice.getString().isEmpty() ? LIGHT : GOOD);
		} else if (view != null && view.unlocked()) {
			g.text(font, Component.translatable("gui.copperworks.table.ink", view.ink()), BOARD_X + 8, BOARD_Y + BOARD_H - 12, LIGHT, false);
		}
	}

	private void centred(GuiGraphicsExtractor g, Component text, int x, int y, int color) {
		g.text(font, text, x - font.width(text) / 2, y, color, true);
	}

	@Override
	protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		super.extractTooltip(g, mouseX, mouseY);
		int cell = cellAt(mouseX, mouseY);
		if (cell >= 0 && menu.drawing() < 0) {
			g.setTooltipForNextFrame(font, menu.view(cell).result().getHoverName(), mouseX, mouseY);
			return;
		}
		// Las ranuras vacías dicen para qué son.
		if (hoveredSlot != null && hoveredSlot.index < BlueprintTableMenu.SIZE && !hoveredSlot.hasItem()) {
			String name = switch (hoveredSlot.index) {
				case BlueprintTableMenu.BLANK -> "blank";
				case BlueprintTableMenu.INK -> "ink";
				case BlueprintTableMenu.OUTPUT -> "output";
				case BlueprintTableMenu.TRACE -> "trace";
				default -> "material";
			};
			g.setTooltipForNextFrame(font, Component.translatable("gui.copperworks.table.slot." + name), mouseX, mouseY);
		}
	}
}

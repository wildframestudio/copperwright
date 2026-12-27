package dev.copperworks.client;

import java.util.List;
import java.util.Locale;

import dev.copperworks.CopperWorks;
import dev.copperworks.net.BlueprintPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

/**
 * El plano desenrollado: el broche salta, los rollos se separan y la hoja se abre desde el centro. La hoja es un 9 trozos
 * y hay una fila por material, así que crece con la receta.
 */
public class BlueprintScreen extends Screen {
	private static final Identifier ATLAS = CopperWorks.id("textures/gui/blueprint_gui.png");
	private static final int WIDTH = 270;
	private static final int ROW = 24;
	private static final float OPEN_SECONDS = 0.6f;
	private static final float CLOSE_SECONDS = 0.3f;
	private static final int TEXT = 0xFFEAF4FF;
	private static final int FAINT = 0xFFBFD9FF;

	private final BlueprintPayload plan;
	private final Identifier drawing;
	private long opened = Util.getMillis();
	private long closing;
	private boolean turned;

	public BlueprintScreen(BlueprintPayload plan) {
		super(plan.result().getHoverName());
		this.plan = plan;
		this.drawing = CopperWorks.id("textures/gui/blueprint/drawing_" + BuiltInRegistries.ITEM.getKey(plan.result().getItem()).getPath() + ".png");
	}

	@Override
	protected void init() {
		// El chasquido del broche.
		if (!turned) {
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.IRON_TRAPDOOR_OPEN, 1.9f, 0.3f));
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** Primero se enrolla y después se cierra; pulsando otra vez, se cierra ya. */
	@Override
	public void onClose() {
		if (closing != 0) {
			super.onClose();
			return;
		}
		closing = Util.getMillis();
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.7f));
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (minecraft.options.keyInventory.matches(event)) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void tick() {
		if (!turned && seconds() >= 0.12f) {
			turned = true;
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.9f));
		}
		if (closing != 0 && seconds() <= 0f) {
			super.onClose();
		}
	}

	/** El momento de la animación de abrir; al cerrar va hacia atrás, el doble de rápido. */
	private float seconds() {
		if (closing != 0) {
			return Math.max(0f, OPEN_SECONDS * (1f - (Util.getMillis() - closing) / (CLOSE_SECONDS * 1000f)));
		}
		return Math.min(OPEN_SECONDS, (Util.getMillis() - opened) / 1000f);
	}

	private int contentHeight() {
		return Math.max(104, ROW * plan.need().size() + 8);
	}

	private void piece(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
		g.blit(RenderPipelines.GUI_TEXTURED, ATLAS, x, y, u, v, w, h, 256, 256);
	}

	/** Repite un trozo hasta llenar el hueco, cortando el último. */
	private void tiled(GuiGraphicsExtractor g, int x, int y, int width, int height, int u, int v, int w, int h) {
		for (int dy = 0; dy < height; dy += h) {
			for (int dx = 0; dx < width; dx += w) {
				piece(g, x + dx, y + dy, u, v, Math.min(w, width - dx), Math.min(h, height - dy));
			}
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		int sheet = 30 + contentHeight() + 42;
		int left = (width - WIDTH) / 2, top = (height - sheet) / 2;
		int centre = left + WIDTH / 2;
		float t = seconds();
		float u = Mth.clamp((t - 0.12f) / (OPEN_SECONDS - 0.12f), 0f, 1f);
		float e = 1f - (1f - u) * (1f - u) * (1f - u);

		int half = Math.round(WIDTH * e / 2f);
		if (half > 0) {
			g.enableScissor(centre - half, top, centre + half, top + sheet);
			sheet(g, left, top, sheet);
			if (t >= OPEN_SECONDS) {
				contents(g, left, top);
			}
			g.disableScissor();
		}
		// Los rollos: juntos en el centro al principio, a los lados al final.
		roll(g, Math.round(Mth.lerp(e, centre - 14, left - 10)), top - 8, sheet + 16);
		roll(g, Math.round(Mth.lerp(e, centre, left + WIDTH - 4)), top - 8, sheet + 16);
		if (t < 0.12f) {
			piece(g, centre - 17, top + sheet / 2 - 8 - Math.round(3 * Math.min(1f, t / 0.06f)), 128, 100, 34, 16);
		}
		if (t >= OPEN_SECONDS && closing == 0) {
			tooltips(g, left, top, mouseX, mouseY);
		}
	}

	private void roll(GuiGraphicsExtractor g, int x, int y, int length) {
		tiled(g, x, y + 9, 14, length - 18, 180, 100, 14, 18);
		piece(g, x, y, 164, 100, 14, 9);
		piece(g, x, y + length - 9, 196, 100, 14, 9);
	}

	private void sheet(GuiGraphicsExtractor g, int left, int top, int height) {
		int inner = WIDTH - 32, middle = height - 32;
		tiled(g, left + 16, top + 16, inner, middle, 16, 16, 16, 16);
		tiled(g, left + 16, top, inner, 16, 16, 0, 16, 16);
		tiled(g, left + 16, top + height - 16, inner, 16, 16, 32, 16, 16);
		tiled(g, left, top + 16, 16, middle, 0, 16, 16, 16);
		tiled(g, left + WIDTH - 16, top + 16, 16, middle, 32, 16, 16, 16);
		piece(g, left, top, 0, 0, 16, 16);
		piece(g, left + WIDTH - 16, top, 32, 0, 16, 16);
		piece(g, left, top + height - 16, 0, 32, 16, 16);
		piece(g, left + WIDTH - 16, top + height - 16, 32, 32, 16, 16);
	}

	private void contents(GuiGraphicsExtractor g, int left, int top) {
		int content = contentHeight();
		// Título.
		piece(g, left + 16, top + 14, 0, 72, 8, 12);
		tiled(g, left + 24, top + 14, 222, 12, 8, 72, 8, 12);
		piece(g, left + 246, top + 14, 16, 72, 8, 12);
		g.text(font, plan.result().getHoverName().getString().toUpperCase(Locale.ROOT), left + 18, top + 16, TEXT, false);
		// El dibujo, con sus esquinas y la brújula.
		int zone = top + 30;
		piece(g, left + 16, zone, 24, 72, 8, 8);
		piece(g, left + 120, zone, 32, 72, 8, 8);
		piece(g, left + 16, zone + content - 8, 40, 72, 8, 8);
		piece(g, left + 120, zone + content - 8, 48, 72, 8, 8);
		int drawingY = zone + (content - 96) / 2;
		if (minecraft.getResourceManager().getResource(drawing).isPresent()) {
			g.blit(RenderPipelines.GUI_TEXTURED, drawing, left + 24, drawingY, 0f, 0f, 96, 96, 96, 96);
		} else {
			g.pose().pushMatrix();
			g.pose().translate(left + 32f, drawingY + 8f);
			g.pose().scale(5f, 5f);
			g.item(plan.result(), 0, 0);
			g.pose().popMatrix();
		}
		piece(g, left + 18, top + 32, 56, 72, 16, 16);
		tiled(g, left + 136, zone, 3, content, 124, 100, 3, 16);
		// Una fila por material.
		for (int i = 0; i < plan.need().size(); i++) {
			ItemStack stack = plan.need().get(i);
			int x = left + 144, y = top + 34 + i * ROW;
			piece(g, x, y, 0, 48, 118, 22);
			g.item(stack, x + 3, y + 3);
			g.text(font, shorten(Component.literal(stack.getCount() + " x ").append(stack.getHoverName()), 92), x + 24, y + 2, TEXT, false);
			g.text(font, shorten(MaterialSource.of(stack), 86), x + 32, y + 13, FAINT, false);
		}
		// Cajetín y sello.
		int block = zone + content + 6;
		piece(g, left + 50, block, 0, 128, 204, 24);
		g.text(font, shorten(plan.result().getHoverName(), 198), left + 53, block + 2, TEXT, false);
		g.text(font, Component.translatable("gui.copperworks.blueprint.time", Math.round(plan.time() / 20f)), left + 62, block + 13, TEXT, false);
		g.text(font, Component.translatable("gui.copperworks.blueprint.makes", plan.result().getCount()), left + 164, block + 13, TEXT, false);
		piece(g, left + 18, zone + content + 5, 72, 72, 26, 26);
	}

	/** Si un texto no cabe, se corta con puntos (el completo sale al pasar por encima). */
	private net.minecraft.util.FormattedCharSequence shorten(Component text, int max) {
		if (font.width(text) <= max) {
			return text.getVisualOrderText();
		}
		FormattedText cut = FormattedText.composite(font.substrByWidth(text, max - font.width("...")), FormattedText.of("..."));
		return net.minecraft.locale.Language.getInstance().getVisualOrder(cut);
	}

	private void tooltips(GuiGraphicsExtractor g, int left, int top, int mouseX, int mouseY) {
		for (int i = 0; i < plan.need().size(); i++) {
			int x = left + 144, y = top + 34 + i * ROW;
			if (mouseX >= x && mouseX < x + 118 && mouseY >= y && mouseY < y + 22) {
				ItemStack stack = plan.need().get(i);
				g.setComponentTooltipForNextFrame(font, List.of(stack.getHoverName(), MaterialSource.of(stack)), mouseX, mouseY);
			}
		}
	}
}

package dev.copperworks.client;

import dev.copperworks.CopperWorks;
import dev.copperworks.net.KnightAcceptPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

/** El aviso del reto: ir a la sala del trono sabiendo que morir allí es perderlo todo, o dejarlo estar. */
public class KnightChallengeScreen extends Screen {
	private static final int WIDTH = 220, HEIGHT = 140, BUTTON_WIDTH = 96, BUTTON_HEIGHT = 22, BUTTON_Y = 108;
	private static final int ACCEPT_X = 10, DECLINE_X = 114;
	private static final int TEXT = 0xFFEAF4FF, TITLE = 0xFF8FE9FF, WARNING = 0xFFFF9C8A;

	private static final Identifier ATLAS = CopperWorks.id("textures/gui/knight_challenge_gui.png");
	/** Las gotas que se enseñan: una por victoria, hasta las cuatro de la armadura entera. */
	private static final int DROPS = 4;

	private final BlockPos pedestal;
	private final int wins;

	public KnightChallengeScreen(BlockPos pedestal, int wins) {
		super(Component.translatable("gui.copperworks.challenge.title"));
		this.pedestal = pedestal;
		this.wins = wins;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return (height - HEIGHT) / 2;
	}

	private boolean over(int x, double mouseX, double mouseY) {
		double dx = mouseX - left() - x, dy = mouseY - top() - BUTTON_Y;
		return dx >= 0 && dx < BUTTON_WIDTH && dy >= 0 && dy < BUTTON_HEIGHT;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0 && (over(ACCEPT_X, event.x(), event.y()) || over(DECLINE_X, event.x(), event.y()))) {
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
			if (over(ACCEPT_X, event.x(), event.y())) {
				ClientPlayNetworking.send(new KnightAcceptPayload(pedestal));
			}
			onClose();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		int left = left(), top = top();
		blit(g, left, top, 0, 0, WIDTH, HEIGHT);
		g.centeredText(font, title, left + WIDTH / 2, top + 14, TITLE);
		drops(g, left + WIDTH / 2, top - 33);
		int y = top + 40;
		for (FormattedCharSequence line : font.split(Component.translatable("gui.copperworks.challenge.body"), 184)) {
			g.centeredText(font, line, left + WIDTH / 2, y, TEXT);
			y += 10;
		}
		y += 5;
		for (FormattedCharSequence line : font.split(Component.translatable("gui.copperworks.challenge.warning"), 184)) {
			g.centeredText(font, line, left + WIDTH / 2, y, WARNING);
			y += 10;
		}
		button(g, ACCEPT_X, 0, "gui.copperworks.challenge.accept", over(ACCEPT_X, mouseX, mouseY));
		button(g, DECLINE_X, 100, "gui.copperworks.challenge.decline", over(DECLINE_X, mouseX, mouseY));
	}

	/** Una pestaña sobre el aviso con una gota por victoria; a partir de la quinta se cuentan con número. */
	private void drops(GuiGraphicsExtractor g, int middle, int y) {
		if (wins <= 0) {
			return;
		}
		int shown = Math.min(wins, DROPS);
		String more = wins > DROPS ? "+" + (wins - DROPS) : "";
		int width = shown * 26 + (more.isEmpty() ? 0 : font.width(more) + 4);
		int x = middle - width / 2;
		g.fill(x - 8, y, x + width + 8, y + 34, 0xFFC9774E);
		g.fill(x - 7, y + 1, x + width + 7, y + 34, 0xFF161A2E);
		for (int i = 0; i < shown; i++) {
			// Cada llama va a su aire.
			KnightDrop.draw(g, x + i * 26 - 3, y + 1, 1f, i * 3);
		}
		if (!more.isEmpty()) {
			g.text(font, more, x + shown * 26 + 4, y + 14, TITLE);
		}
	}

	private void button(GuiGraphicsExtractor g, int x, int u, String key, boolean hover) {
		blit(g, left() + x, top() + BUTTON_Y, u, hover ? 172 : 150, BUTTON_WIDTH, BUTTON_HEIGHT);
		g.centeredText(font, Component.translatable(key), left() + x + BUTTON_WIDTH / 2, top() + BUTTON_Y + 7, TEXT);
	}

	private static void blit(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
		g.blit(RenderPipelines.GUI_TEXTURED, ATLAS, x, y, u, v, w, h, 256, 256);
	}
}

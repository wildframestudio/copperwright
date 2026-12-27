package dev.copperworks.client.book;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

/** Los mandos del holograma: moverlo, subirlo, girarlo y quitarlo. El mundo se sigue viendo detrás. */
final class GhostScreen extends Screen {
	private static final int W = 230, H = 92;

	GhostScreen() {
		super(Component.translatable("manual.copperworks.ghost.title"));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** Sin oscurecer ni desenfocar: hay que ver dónde queda. */
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		int left = left(), top = top();
		g.fill(left - 2, top - 2, left + W + 2, top + H + 2, 0xFF6E3B1E);
		g.fill(left - 1, top - 1, left + W + 1, top + H + 1, 0xFFB87A4B);
		g.fill(left, top, left + W, top + H, 0xF0E9D9B4);
	}

	private int left() {
		return (width - W) / 2;
	}

	private int top() {
		return height - 52 - H;
	}

	@Override
	protected void init() {
		int left = left(), top = top();
		// Las flechas, según hacia dónde se mira.
		add("manual.copperworks.ghost.forward", left + 30, top + 18, 24, () -> ManualGhost.move(facing()));
		add("manual.copperworks.ghost.left", left + 4, top + 40, 24, () -> ManualGhost.move(facing().getCounterClockWise()));
		add("manual.copperworks.ghost.backward", left + 30, top + 40, 24, () -> ManualGhost.move(facing().getOpposite()));
		add("manual.copperworks.ghost.right", left + 56, top + 40, 24, () -> ManualGhost.move(facing().getClockWise()));
		add("manual.copperworks.ghost.up", left + 86, top + 18, 66, () -> ManualGhost.move(Direction.UP));
		add("manual.copperworks.ghost.down", left + 86, top + 40, 66, () -> ManualGhost.move(Direction.DOWN));
		add("manual.copperworks.ghost.turn", left + 156, top + 18, 70, ManualGhost::turn);
		add("manual.copperworks.ghost.bring", left + 156, top + 40, 70, ManualGhost::bring);
		add("manual.copperworks.ghost.remove", left + 4, top + 68, 108, this::remove);
		add("manual.copperworks.ghost.close", left + 118, top + 68, 108, this::onClose);
	}

	private void add(String key, int x, int y, int w, Runnable click) {
		addRenderableWidget(Button.builder(Component.translatable(key), button -> click.run()).bounds(x, y, w, 20).build());
	}

	private Direction facing() {
		return minecraft.player == null ? Direction.NORTH : minecraft.player.getDirection();
	}

	private void remove() {
		ManualGhost.clear();
		if (minecraft.player != null) {
			minecraft.player.sendOverlayMessage(Component.translatable("manual.copperworks.ghost.removed"));
		}
		onClose();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		g.text(font, title, left() + (W - font.width(title)) / 2, top() + 6, RichText.STRONG, false);
		g.blit(RenderPipelines.GUI_TEXTURED, ManualScreen.ICONS, left() + 158, top() + 20, ManualScreen.TURN * 16, 0, 16, 16,
				ManualScreen.ICONS_W, 16);
		g.blit(RenderPipelines.GUI_TEXTURED, ManualScreen.ICONS, left() + 158, top() + 42, ManualScreen.MOVE * 16, 0, 16, 16,
				ManualScreen.ICONS_W, 16);
		g.blit(RenderPipelines.GUI_TEXTURED, ManualScreen.ICONS, left() + 6, top() + 70, ManualScreen.REMOVE * 16, 0, 16, 16,
				ManualScreen.ICONS_W, 16);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		switch (event.key()) {
			case InputConstants.KEY_UP -> ManualGhost.move(facing());
			case InputConstants.KEY_DOWN -> ManualGhost.move(facing().getOpposite());
			case InputConstants.KEY_LEFT -> ManualGhost.move(facing().getCounterClockWise());
			case InputConstants.KEY_RIGHT -> ManualGhost.move(facing().getClockWise());
			case InputConstants.KEY_PAGEUP -> ManualGhost.move(Direction.UP);
			case InputConstants.KEY_PAGEDOWN -> ManualGhost.move(Direction.DOWN);
			case InputConstants.KEY_R -> ManualGhost.turn();
			case InputConstants.KEY_DELETE, InputConstants.KEY_BACKSPACE -> remove();
			default -> {
				return super.keyPressed(event);
			}
		}
		return true;
	}
}

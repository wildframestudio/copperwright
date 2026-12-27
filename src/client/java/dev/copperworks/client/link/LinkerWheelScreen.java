package dev.copperworks.client.link;

import dev.copperworks.CopperWorks;
import dev.copperworks.link.LinkOption;
import dev.copperworks.net.LinkerMenuPayload;
import dev.copperworks.net.LinkerPickPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

/** La rueda del emparejador: las opciones en círculo alrededor del cursor. */
public class LinkerWheelScreen extends Screen {
	private static final int BUTTON = 32, ICON = 16, HUB = 48;

	private final LinkerMenuPayload menu;
	private final long opened = System.currentTimeMillis();

	public LinkerWheelScreen(LinkerMenuPayload menu) {
		super(menu.title());
		this.menu = menu;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** Sin desenfoque: el mundo y sus rayos se ven detrás. */
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		g.fill(0, 0, width, height, 0x50100808);
	}

	private static Identifier texture(String name) {
		return CopperWorks.id("textures/gui/linker/" + name + ".png");
	}

	private int radius() {
		int count = menu.entries().size();
		return count > 4 ? 74 : 54;
	}

	/** Centro del botón, abriéndose desde el medio. */
	private int[] spot(int index) {
		float open = Math.min(1f, (System.currentTimeMillis() - opened) / 140f);
		double grow = 1 - (1 - open) * (1 - open);
		double angle = -Math.PI / 2 + index * 2 * Math.PI / Math.max(1, menu.entries().size()) + (1 - grow) * 1.2;
		return new int[] { width / 2 + (int) Math.round(Math.cos(angle) * radius() * grow),
				height / 2 + (int) Math.round(Math.sin(angle) * radius() * grow) };
	}

	private int hovered(double mouseX, double mouseY) {
		for (int i = 0; i < menu.entries().size(); i++) {
			int[] at = spot(i);
			if (Math.abs(mouseX - at[0]) <= BUTTON / 2.0 && Math.abs(mouseY - at[1]) <= BUTTON / 2.0) {
				return i;
			}
		}
		return -1;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		int cx = width / 2, cy = height / 2;
		int hovered = hovered(mouseX, mouseY);
		g.centeredText(font, menu.title(), cx, cy - radius() - 42, 0xFFFFC890);
		if (!menu.entries().isEmpty()) {
			g.blit(RenderPipelines.GUI_TEXTURED, texture("wheel_hub"), cx - HUB / 2, cy - HUB / 2, 0, 0, HUB, HUB, HUB, HUB);
		}
		for (int i = 0; i < menu.entries().size(); i++) {
			var entry = menu.entries().get(i);
			LinkOption option = LinkOption.byId(entry.option());
			if (option == null) {
				continue;
			}
			int[] at = spot(i);
			String button = !entry.enabled() ? "wheel_button_off" : i == hovered ? "wheel_button_hover" : "wheel_button";
			g.blit(RenderPipelines.GUI_TEXTURED, texture(button), at[0] - BUTTON / 2, at[1] - BUTTON / 2, 0, 0, BUTTON, BUTTON, BUTTON, BUTTON);
			g.blit(RenderPipelines.GUI_TEXTURED, texture("icons/" + option.icon()), at[0] - ICON / 2, at[1] - ICON / 2, 0, 0, ICON, ICON, ICON, ICON);
			// Una raya del color del tipo bajo el botón.
			g.fill(at[0] - 7, at[1] + BUTTON / 2, at[0] + 7, at[1] + BUTTON / 2 + 2, entry.enabled() ? option.color() : 0xFF605850);
			// Los nombres largos, en dos líneas para que no se monten con el de al lado.
			int textY = at[1] + BUTTON / 2 + 4;
			for (FormattedCharSequence line : font.split(Component.translatable(option.key()), 68)) {
				g.centeredText(font, line, at[0], textY, entry.enabled() ? 0xFFFFFFFF : 0xFF8A8078);
				textY += 9;
			}
		}
		int y = menu.entries().isEmpty() ? cy - 10 : cy + radius() + 46;
		if (hovered >= 0) {
			var entry = menu.entries().get(hovered);
			for (FormattedCharSequence line : font.split(entry.detail(), 220)) {
				g.centeredText(font, line, cx, y, entry.enabled() ? 0xFFFFE0B0 : 0xFFB09080);
				y += 10;
			}
		} else {
			for (Component note : menu.notes()) {
				for (FormattedCharSequence line : font.split(note, 320)) {
					g.centeredText(font, line, cx, y, 0xFFE8E0D0);
					y += 10;
				}
			}
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 1) {
			onClose();
			return true;
		}
		int hovered = hovered(event.x(), event.y());
		if (hovered >= 0) {
			var entry = menu.entries().get(hovered);
			if (entry.enabled()) {
				minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.4f));
				ClientPlayNetworking.send(new LinkerPickPayload(menu.pos(), entry.option()));
				onClose();
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}
}

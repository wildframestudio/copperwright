package dev.copperworks.client;

import dev.copperworks.CopperWorks;
import dev.copperworks.net.OpenStationPayload;
import dev.copperworks.net.RenameStationPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/** El panel de la estación: su nombre (se puede cambiar) y el tren que viene. */
public class StationScreen extends Screen {
	private static final Identifier TEXTURE = CopperWorks.id("textures/gui/train_station_gui.png");
	private static final int WIDTH = 176, HEIGHT = 96;

	private final OpenStationPayload station;
	private EditBox name;

	public StationScreen(OpenStationPayload station) {
		super(Component.translatable("gui.copperworks.station.title"));
		this.station = station;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void init() {
		String typed = name == null ? station.name() : name.getValue();
		name = new EditBox(font, (width - WIDTH) / 2 + 21, (height - HEIGHT) / 2 + 28, 134, 10, title);
		name.setBordered(false);
		name.setMaxLength(RenameStationPayload.MAX_NAME);
		name.setValue(typed);
		addRenderableWidget(name);
		setInitialFocus(name);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		// Intro (normal o del teclado numérico) cierra y guarda.
		if (event.key() == 257 || event.key() == 335) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void removed() {
		if (name != null && !name.getValue().isBlank() && !name.getValue().equals(station.name())) {
			ClientPlayNetworking.send(new RenameStationPayload(station.pos(), name.getValue()));
		}
		super.removed();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		int left = (width - WIDTH) / 2, top = (height - HEIGHT) / 2;
		g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, left, top, 0, 0, WIDTH, HEIGHT, 256, 256);
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		g.centeredText(font, title, left + WIDTH / 2, top + 7, 0xFFEAF4FF);
		int y = top + 48;
		for (FormattedCharSequence line : font.split(station.arrival(), WIDTH - 24)) {
			g.centeredText(font, line, left + WIDTH / 2, y, 0xFFFFB878);
			y += 10;
		}
		g.centeredText(font, Component.translatable("gui.copperworks.station.hint"), left + WIDTH / 2, top + HEIGHT - 17, 0xFF9A8A7C);
	}
}

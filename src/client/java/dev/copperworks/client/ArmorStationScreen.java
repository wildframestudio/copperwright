package dev.copperworks.client;

import dev.copperworks.CopperWorks;
import dev.copperworks.block.ArmorStationBlockEntity;
import dev.copperworks.block.ArmorStationMenu;
import dev.copperworks.registry.ModItems;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class ArmorStationScreen extends AbstractContainerScreen<ArmorStationMenu> {
	private static final Identifier BACKGROUND = CopperWorks.id("textures/gui/station_gui.png");
	private static final int TEXT = 0xFF3B1D10;
	private static final int LIGHT = 0xFFE8DFC6;
	private static final int GREY = 0xFF8A8580;
	private static final int BAD = 0xFFFF7A5C;
	private static final int GOOD = 0xFF7CE07C;

	public ArmorStationScreen(ArmorStationMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 220, 212);
		inventoryLabelX = 29;
		inventoryLabelY = 117;
	}

	private boolean canCraft() {
		return !menu.holding() && ArmorStationBlockEntity.canPay(minecraft.player);
	}

	private boolean overButton(double mouseX, double mouseY) {
		double x = mouseX - leftPos, y = mouseY - topPos;
		return x >= 10 && x < 116 && y >= 64 && y < 80;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0 && overButton(event.x(), event.y()) && canCraft()) {
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
			minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0f, 0f, 220, 212, 256, 256);
		// Los tres dibujos del botón (normal, encima y apagado) van debajo del panel.
		boolean hover = canCraft() && overButton(mouseX, mouseY);
		g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos + 10, topPos + 64, hover ? 108f : 0f, canCraft() ? 214f : 232f, 106, 16, 256, 256);
		int i = 0;
		for (ItemStack price : ArmorStationBlockEntity.cost()) {
			g.item(price, leftPos + 15 + i * 28, topPos + 39);
			g.itemDecorations(font, price, leftPos + 15 + i * 28, topPos + 39);
			i++;
		}
		model(g);
	}

	/** Maniquí invisible con la armadura puesta, para verla en 3D. */
	private ArmorStand mannequin;

	private void model(GuiGraphicsExtractor g) {
		if (mannequin == null) {
			mannequin = new ArmorStand(minecraft.level, 0, 0, 0);
			ItemStack[] pieces = { new ItemStack(ModItems.MECH_HELMET), new ItemStack(ModItems.MECH_CHESTPLATE),
					new ItemStack(ModItems.MECH_LEGGINGS), new ItemStack(ModItems.MECH_BOOTS) };
			for (int i = 0; i < pieces.length; i++) {
				mannequin.setItemSlot(ArmorStationBlockEntity.SLOTS[i], pieces[i]);
			}
		}
		// Si está guardada, se enseña la de la estación (con su óxido y su tanque).
		if (minecraft.level.getBlockEntity(menu.pos()) instanceof ArmorStationBlockEntity station && station.holding()) {
			for (var slot : ArmorStationBlockEntity.SLOTS) {
				mannequin.setItemSlot(slot, station.piece(slot));
			}
		}
		var renderer = minecraft.getEntityRenderDispatcher().getRenderer(mannequin);
		var state = renderer.createRenderState(mannequin, 1f);
		state.lightCoords = 15728880;
		state.shadowPieces.clear();
		state.outlineColor = 0;
		if (state instanceof LivingEntityRenderState living) {
			// Solo se dibuja la armadura, girando despacio.
			living.isInvisible = true;
			living.isInvisibleToPlayer = true;
			living.bodyRot = (System.currentTimeMillis() % 9000) / 25f;
			living.yRot = 0;
			living.xRot = 0;
		}
		g.entity(state, 36f, new Vector3f(0f, 1.0f, 0f), new Quaternionf().rotationZ((float) Math.PI).rotateX(-0.12f), null,
				leftPos + 123, topPos + 19, leftPos + 211, topPos + 111);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		g.text(font, title, 8, 6, TEXT, false);
		g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);
		g.text(font, Component.translatable("gui.copperworks.station.cost"), 13, 22, LIGHT, false);
		Component button = Component.translatable("gui.copperworks.station.create");
		g.text(font, button, 63 - font.width(button) / 2, 68, canCraft() ? LIGHT : GREY, false);
		String status = menu.holding() ? "stored" : canCraft() ? "ready" : "materials";
		int line = 89;
		for (var part : font.split(Component.translatable("gui.copperworks.station." + status), 100)) {
			g.text(font, part, 13, line, status.equals("materials") ? BAD : status.equals("ready") ? GOOD : LIGHT, false);
			line += 10;
		}
	}
}

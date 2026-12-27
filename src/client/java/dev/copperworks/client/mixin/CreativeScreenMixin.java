package dev.copperworks.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.copperworks.CopperWorks;
import dev.copperworks.registry.ModCreativeTab;
import java.text.Normalizer;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Las pestañas creativas de Copperwright usan su propio botón y barra de desplazamiento, y tiene buscador. */
@Mixin(CreativeModeInventoryScreen.class)
public class CreativeScreenMixin {
	@Shadow
	private static CreativeModeTab selectedTab;

	@Shadow
	private EditBox searchBox;

	@Shadow
	private float scrollOffs;

	@Shadow
	private boolean ignoreTextInput;

	private static final String BLIT = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V";

	@WrapOperation(method = "extractTabButton", at = @At(value = "INVOKE", target = BLIT))
	private void copperworks$tab(GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier sprite, int x, int y, int width, int height,
			Operation<Void> original, GuiGraphicsExtractor ignored, int mouseX, int mouseY, CreativeModeTab tab) {
		if (copperworks$ours(tab)) {
			sprite = CopperWorks.id(tab == selectedTab ? "creative/tab_selected" : "creative/tab_unselected");
		}
		original.call(graphics, pipeline, sprite, x, y, width, height);
	}

	@WrapOperation(method = "extractBackground", at = @At(value = "INVOKE", target = BLIT))
	private void copperworks$scroller(GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier sprite, int x, int y, int width, int height,
			Operation<Void> original) {
		if (copperworks$ours(selectedTab)) {
			sprite = CopperWorks.id(sprite.getPath().endsWith("disabled") ? "creative/scroller_disabled" : "creative/scroller");
		}
		original.call(graphics, pipeline, sprite, x, y, width, height);
	}

	/** Borde izquierdo del panel, para colocar el buscador. */
	private int copperworks$left;

	/** Con algo escrito o a medio escribir, el buscador tapa el título; si no, va detrás de él. */
	private boolean copperworks$searching() {
		return searchBox.isFocused() || !searchBox.getValue().isEmpty();
	}

	/**
	 * El título lleva el nombre del mod y el de la expansión, así que el hueco del buscador no está fijo en el dibujo:
	 * se tapa con el mismo cobre del panel y se vuelve a pintar donde quepa.
	 */
	@WrapOperation(method = "extractBackground", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
	private void copperworks$searchPlace(GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v,
			int width, int height, int textureWidth, int textureHeight, Operation<Void> original) {
		original.call(graphics, pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
		copperworks$left = x;
		if (!copperworks$ours(selectedTab)) {
			return;
		}
		// Se borra el hueco pintado, con un trozo liso del propio panel.
		for (int at = 80; at < 168; at += 60) {
			original.call(graphics, pipeline, texture, x + at, y + 3, 12.0F, 3.0F, Math.min(60, 168 - at), 13, textureWidth, textureHeight);
		}
		int title = Minecraft.getInstance().font.width(selectedTab.getDisplayName());
		int start = copperworks$searching() ? 7 : Math.max(80, 8 + title + 4);
		int size = 168 - start;
		// Borde izquierdo, fondo repetido y borde derecho.
		original.call(graphics, pipeline, texture, x + start, y + 3, 80.0F, 3.0F, 3, 13, textureWidth, textureHeight);
		for (int at = 3; at < size - 3; at += 60) {
			original.call(graphics, pipeline, texture, x + start + at, y + 3, 90.0F, 3.0F, Math.min(60, size - 3 - at), 13, textureWidth, textureHeight);
		}
		original.call(graphics, pipeline, texture, x + 165, y + 3, 165.0F, 3.0F, 3, 13, textureWidth, textureHeight);
		searchBox.setX(x + start + 3);
		searchBox.setWidth(size - 6);
		searchBox.setHint(Component.translatable(size < 60 ? "gui.copperworks.search_short" : "gui.copperworks.search").withStyle(ChatFormatting.GRAY));
	}

	/** Mientras se busca, el título deja sitio. */
	@WrapOperation(method = "extractLabels", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"))
	private void copperworks$title(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int color, boolean shadow,
			Operation<Void> original) {
		if (!copperworks$ours(selectedTab) || !copperworks$searching()) {
			original.call(graphics, font, text, x, y, color, shadow);
		}
	}

	private static boolean copperworks$ours(CreativeModeTab tab) {
		return tab == ModCreativeTab.TAB || tab == ModCreativeTab.TRAINS || tab == dev.copperworks.deco.DecoBlocks.TAB;
	}

	/** El cuadro del juego, que en las pestañas normales está oculto, también se ve en la nuestra. */
	@Inject(method = "selectTab", at = @At("TAIL"))
	private void copperworks$showSearch(CreativeModeTab tab, CallbackInfo ci) {
		boolean ours = copperworks$ours(tab);
		if (!ours) {
			searchBox.setHint(Component.empty());
			// En las pestañas del juego, el cuadro vuelve a su sitio.
			if (copperworks$left != 0) {
				searchBox.setX(copperworks$left + 82);
				searchBox.setWidth(80);
			}
		}
		if (ours) {
			searchBox.setVisible(true);
			// Al venir de la pestaña de búsqueda, la pantalla lo da por elegido y un clic no lo activaría.
			CreativeModeInventoryScreen screen = (CreativeModeInventoryScreen) (Object) this;
			if (screen.getFocused() == searchBox) {
				screen.setFocused(null);
			}
		}
	}

	/** Se escribe solo tras hacer clic en el cuadro, para que la E siga cerrando el inventario. */
	@Inject(method = "mouseClicked", at = @At("HEAD"))
	private void copperworks$unfocusSearch(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		if (copperworks$ours(selectedTab) && searchBox.isFocused() && !searchBox.isMouseOver(event.x(), event.y())) {
			((CreativeModeInventoryScreen) (Object) this).setFocused(null);
			searchBox.setFocused(false);
		}
	}

	@Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
	private void copperworks$type(CharacterEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (!copperworks$ours(selectedTab) || ignoreTextInput || !searchBox.isFocused()) {
			return;
		}
		String before = searchBox.getValue();
		boolean used = searchBox.charTyped(event);
		if (used && !before.equals(searchBox.getValue())) {
			copperworks$filter();
		}
		cir.setReturnValue(used);
	}

	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void copperworks$key(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (!copperworks$ours(selectedTab) || !searchBox.isFocused() || event.isEscape()) {
			return;
		}
		ignoreTextInput = false;
		String before = searchBox.getValue();
		if (searchBox.keyPressed(event) && !before.equals(searchBox.getValue())) {
			copperworks$filter();
		}
		cir.setReturnValue(true);
	}

	/** El juego busca entre todos los objetos; aquí solo entre los del mod. */
	@Inject(method = "refreshSearchResults", at = @At("HEAD"), cancellable = true)
	private void copperworks$search(CallbackInfo ci) {
		if (copperworks$ours(selectedTab)) {
			copperworks$filter();
			ci.cancel();
		}
	}

	private void copperworks$filter() {
		CreativeModeInventoryScreen.ItemPickerMenu menu = ((CreativeModeInventoryScreen) (Object) this).getMenu();
		String text = copperworks$plain(searchBox.getValue().trim());
		menu.items.clear();
		for (ItemStack stack : selectedTab.getDisplayItems()) {
			if (text.isEmpty() || copperworks$matches(stack, text)) {
				menu.items.add(stack);
			}
		}
		scrollOffs = 0;
		menu.scrollTo(0);
	}

	/** Busca en el nombre y en la descripción, sin distinguir mayúsculas ni tildes. */
	private static boolean copperworks$matches(ItemStack stack, String text) {
		Minecraft client = Minecraft.getInstance();
		return stack.getTooltipLines(Item.TooltipContext.of(client.level), client.player, TooltipFlag.Default.NORMAL).stream()
				.anyMatch(line -> copperworks$plain(line.getString()).contains(text));
	}

	private static String copperworks$plain(String text) {
		return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
	}
}

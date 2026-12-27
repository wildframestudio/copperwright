package dev.copperworks.client.jei;

import java.util.List;

import dev.copperworks.CopperWorks;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** La ventana de una máquina en JEI: lo que entra, la flecha, lo que sale y debajo lo que necesita. */
final class MachineCategory implements IRecipeCategory<Exchange> {
	private static final int WIDTH = 160, TOP = 9, GAP = 6, LINE = 10;
	private static final int TEXT = 0xFF3A2016;

	private final IRecipeType<Exchange> type;
	private final Component title;
	private final IDrawable icon, slot, resultSlot;
	private final int columns, content, outputWidth, height;

	MachineCategory(IRecipeType<Exchange> type, Component title, ItemStack station, IGuiHelper gui, List<Exchange> recipes) {
		this.type = type;
		this.title = title;
		this.icon = gui.createDrawableItemStack(station);
		this.slot = JeiArt.slot(gui);
		this.resultSlot = JeiArt.resultSlot(gui);
		this.columns = recipes.stream().mapToInt(Exchange::columns).max().orElse(1);
		int rows = recipes.stream().mapToInt(Exchange::rows).max().orElse(1);
		boolean several = recipes.stream().anyMatch(r -> r.outputs().size() > 1);
		this.outputWidth = several ? 36 : 26;
		this.content = Math.max(rows * 18, several ? 36 : 26);
		int notes = recipes.stream().mapToInt(r -> r.notes().stream().mapToInt(n -> lines(n).size()).sum()).max().orElse(0);
		this.height = TOP + content + (notes > 0 ? 3 + notes * LINE : 0) + TOP;
	}

	private static List<FormattedCharSequence> lines(Exchange.Note note) {
		return Minecraft.getInstance().font.split(note.text(), WIDTH - 32);
	}

	/** Dónde empieza el conjunto para que quede centrado. */
	private int left() {
		return (WIDTH - (columns * 18 + GAP + 22 + GAP + outputWidth)) / 2;
	}

	private int arrowX() {
		return left() + columns * 18 + GAP;
	}

	private int outputX() {
		return arrowX() + 22 + GAP;
	}

	@Override
	public IRecipeType<Exchange> getRecipeType() {
		return type;
	}

	@Override
	public Component getTitle() {
		return title;
	}

	@Override
	public int getWidth() {
		return WIDTH;
	}

	@Override
	public int getHeight() {
		return height;
	}

	@Override
	public IDrawable getIcon() {
		return icon;
	}

	@Override
	public boolean needsRecipeBorder() {
		return false;
	}

	@Override
	public Identifier getIdentifier(Exchange recipe) {
		return recipe.id();
	}

	@Override
	public void setRecipe(IRecipeLayoutBuilder builder, Exchange recipe, IFocusGroup focuses) {
		int across = recipe.columns(), down = recipe.rows();
		int x0 = left() + (columns - across) * 9, y0 = TOP + (content - down * 18) / 2;
		for (int i = 0; i < recipe.inputs().size(); i++) {
			builder.addInputSlot(x0 + i % across * 18 + 1, y0 + i / across * 18 + 1).addItemStacks(recipe.inputs().get(i))
					.setBackground(slot, -1, -1);
		}
		if (recipe.outputs().size() == 1) {
			builder.addOutputSlot(outputX() + (outputWidth - 26) / 2 + 5, TOP + (content - 26) / 2 + 5)
					.add(recipe.outputs().getFirst()).setBackground(resultSlot, -5, -5);
		} else {
			for (int i = 0; i < recipe.outputs().size(); i++) {
				builder.addOutputSlot(outputX() + i % 2 * 18 + 1, TOP + (content - 36) / 2 + i / 2 * 18 + 1)
						.add(recipe.outputs().get(i)).setBackground(slot, -1, -1);
			}
		}
	}

	@Override
	public void draw(Exchange recipe, IRecipeSlotsView slots, GuiGraphicsExtractor g, double mouseX, double mouseY) {
		JeiArt.panel(g, WIDTH, height);
		JeiArt.arrow(g, arrowX(), TOP + (content - 15) / 2, System.currentTimeMillis() % 2400 / 2000f > 1f ? 1f
				: System.currentTimeMillis() % 2400 / 2000f);
		if (recipe.robot() != null) {
			int x = outputX() + (outputWidth - 26) / 2, y = TOP + (content - 26) / 2;
			resultSlot.draw(g, x, y);
			g.blit(RenderPipelines.GUI_TEXTURED, CopperWorks.id("textures/gui/robot_icon_" + name(recipe) + ".png"), x + 5, y + 5, 0, 0, 16,
					16, 16, 16);
		}
		Font font = Minecraft.getInstance().font;
		int y = TOP + content + 3;
		for (Exchange.Note note : recipe.notes()) {
			List<FormattedCharSequence> lines = lines(note);
			int widest = lines.stream().mapToInt(font::width).max().orElse(0);
			int x = (WIDTH - widest - 12) / 2;
			JeiArt.icon(g, x, y - 1, note.icon());
			for (FormattedCharSequence line : lines) {
				g.text(font, line, x + 12, y, TEXT, false);
				y += LINE;
			}
		}
	}

	@Override
	public void getTooltip(ITooltipBuilder tooltip, Exchange recipe, IRecipeSlotsView slots, double mouseX, double mouseY) {
		if (recipe.robot() == null) {
			return;
		}
		int x = outputX() + (outputWidth - 26) / 2, y = TOP + (content - 26) / 2;
		if (mouseX >= x && mouseX < x + 26 && mouseY >= y && mouseY < y + 26) {
			tooltip.add(Component.translatable("entity.copperworks." + name(recipe) + "_robot"));
		}
	}

	private static String name(Exchange recipe) {
		return recipe.robot().name().toLowerCase(java.util.Locale.ROOT);
	}
}

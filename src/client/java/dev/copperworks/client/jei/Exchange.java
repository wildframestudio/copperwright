package dev.copperworks.client.jei;

import java.util.List;

import dev.copperworks.block.RobotType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Lo que se mete en una máquina y lo que sale. Cada hueco de entrada es la lista de cosas que valen; {@code robot} es el
 * que se crea en la baliza, que no es un objeto.
 */
record Exchange(Identifier id, List<List<ItemStack>> inputs, List<ItemStack> outputs, List<Note> notes, RobotType robot) {
	/** Una línea debajo de la receta, con su icono pequeño. */
	record Note(int icon, Component text) {
	}

	/** Cuántas columnas de casillas de entrada hacen falta. */
	int columns() {
		int n = inputs.size();
		return n <= 1 ? 1 : n <= 4 ? 2 : n <= 6 ? 3 : 4;
	}

	int rows() {
		return Math.max(1, (inputs.size() + columns() - 1) / columns());
	}
}

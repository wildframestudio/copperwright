package dev.copperworks.client.mixin;

import dev.copperworks.client.book.LecternManual;
import net.minecraft.client.renderer.blockentity.state.LecternRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Apunta si en el atril está el manual, y con cuánto óxido. */
@Mixin(LecternRenderState.class)
public class LecternRenderStateMixin implements LecternManual {
	@Unique
	private int copperworks$oxidation = -1;

	@Override
	public int copperworks$manual() {
		return copperworks$oxidation;
	}

	@Override
	public void copperworks$manual(int oxidation) {
		copperworks$oxidation = oxidation;
	}
}

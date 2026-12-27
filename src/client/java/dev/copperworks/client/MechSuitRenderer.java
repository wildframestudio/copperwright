package dev.copperworks.client;

import dev.copperworks.entity.MechSuit;
import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.world.entity.decoration.ArmorStand;

/** Dibuja la armadura sola y le dice al modelo cuánto hace que la dejaron. */
public class MechSuitRenderer extends ArmorStandRenderer {
	public static final class State extends ArmorStandRenderState {
		/** Segundos desde que se dejó. */
		float left;
	}

	public MechSuitRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public ArmorStandRenderState createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ArmorStand stand, ArmorStandRenderState state, float partialTick) {
		super.extractRenderState(stand, state, partialTick);
		if (stand instanceof MechSuit suit && state instanceof State own) {
			own.left = Math.max(0f, (suit.level().getGameTime() - suit.leftAt() + partialTick) / 20f);
		}
	}
}

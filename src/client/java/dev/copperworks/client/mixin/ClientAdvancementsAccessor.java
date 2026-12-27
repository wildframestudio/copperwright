package dev.copperworks.client.mixin;

import java.util.Map;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.client.multiplayer.ClientAdvancements;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lo que el jugador lleva conseguido, para saber qué apartados del manual están abiertos. */
@Mixin(ClientAdvancements.class)
public interface ClientAdvancementsAccessor {
	@Accessor("progress")
	Map<AdvancementHolder, AdvancementProgress> copperworks$progress();
}

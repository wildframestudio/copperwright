package dev.copperworks.registry;

import dev.copperworks.CopperWorks;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Los sonidos propios del mod (en assets/copperworks/sounds). */
public final class ModSounds {
	public static final SoundEvent KNIGHT_SLASH = register("knight.slash");
	public static final SoundEvent KNIGHT_IMPACT = register("knight.impact");
	public static final SoundEvent KNIGHT_SLAM = register("knight.slam");
	public static final SoundEvent KNIGHT_LUNGE = register("knight.lunge");
	public static final SoundEvent KNIGHT_FLASH = register("knight.flash");
	public static final SoundEvent KNIGHT_STEP = register("knight.step");
	public static final SoundEvent KNIGHT_SUMMON = register("knight.summon");
	public static final SoundEvent KNIGHT_ROAR = register("knight.roar");
	public static final SoundEvent KNIGHT_BLOCK = register("knight.block");
	public static final SoundEvent KNIGHT_CHARGE = register("knight.charge");
	public static final SoundEvent KNIGHT_THUNDER = register("knight.thunder");
	public static final SoundEvent KNIGHT_HURT = register("knight.hurt");
	public static final SoundEvent KNIGHT_DEATH = register("knight.death");

	private ModSounds() {
	}

	private static SoundEvent register(String name) {
		Identifier id = CopperWorks.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void init() {
		// Cargar la clase ya los registra.
	}
}

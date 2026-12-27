package dev.copperworks.client.paint;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import dev.copperworks.CopperWorks;
import net.fabricmc.fabric.api.client.renderer.v1.sprite.FabricTextureAtlas;
import net.fabricmc.fabric.api.client.renderer.v1.sprite.SpriteFinder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;

/** Para cada textura, su máscara de pintura (block/paint/...). Las oxidadas usan la de la textura limpia. */
final class PaintSprites {
	private static final Pattern OXIDIZED = Pattern.compile("_ox[1-3]$");
	private static final Map<TextureAtlasSprite, Optional<TextureAtlasSprite>> MASKS = new ConcurrentHashMap<>();

	private PaintSprites() {
	}

	private static TextureAtlas atlas() {
		return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
	}

	static SpriteFinder finder() {
		return ((FabricTextureAtlas) atlas()).spriteFinder();
	}

	/** La máscara de esa textura, o null si no tiene nada que pintar. */
	static TextureAtlasSprite mask(TextureAtlasSprite sprite) {
		return MASKS.computeIfAbsent(sprite, PaintSprites::find).orElse(null);
	}

	private static Optional<TextureAtlasSprite> find(TextureAtlasSprite sprite) {
		Identifier name = sprite.contents().name();
		if (!name.getNamespace().equals(CopperWorks.MOD_ID) || !name.getPath().startsWith("block/")) {
			return Optional.empty();
		}
		String texture = OXIDIZED.matcher(name.getPath().substring("block/".length())).replaceFirst("");
		Identifier id = CopperWorks.id("block/paint/" + texture);
		TextureAtlasSprite mask = atlas().getSprite(id);
		return mask.contents().name().equals(id) ? Optional.of(mask) : Optional.empty();
	}

	/** La coordenada de la textura original, llevada al mismo punto de la máscara. */
	static float u(float u, TextureAtlasSprite from, TextureAtlasSprite to) {
		return to.getU0() + (u - from.getU0()) / (from.getU1() - from.getU0()) * (to.getU1() - to.getU0());
	}

	static float v(float v, TextureAtlasSprite from, TextureAtlasSprite to) {
		return to.getV0() + (v - from.getV0()) / (from.getV1() - from.getV0()) * (to.getV1() - to.getV0());
	}
}

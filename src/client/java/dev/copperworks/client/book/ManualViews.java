package dev.copperworks.client.book;

import java.util.List;

import dev.copperworks.block.ArmorStationBlockEntity;
import dev.copperworks.client.GuideRigs;
import dev.copperworks.client.guide.SceneModel;
import dev.copperworks.client.guide.ScenePip;
import dev.copperworks.client.guide.Stage;
import dev.copperworks.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Las ventanas en 3D de las páginas: un objeto o un bicho que gira, y una construcción por capas. */
final class ManualViews {
	/** Algo que se gira arrastrando con el ratón. */
	static class Turner {
		float yaw, pitch;
		boolean held;

		Turner(float yaw, float pitch) {
			this.yaw = yaw;
			this.pitch = pitch;
		}

		void drag(double dx, double dy) {
			held = true;
			yaw += (float) dx * 0.02f;
			pitch = Math.clamp(pitch + (float) dy * 0.012f, -0.2f, 1.4f);
		}

		Quaternionf camera(float extra) {
			return new Quaternionf().rotateZ((float) Math.PI).rotateX(-pitch).rotateY(yaw + extra + (float) Math.PI);
		}
	}

	/** Un objeto o una entidad sola, dando vueltas. */
	static final class Spin extends Turner {
		private interface Content {
			List<ScenePip.Drawable> draw(float seconds);
		}

		private final Content content;
		private final Vector3f centre;
		/** Lo que mide, para que quepa. */
		private final float wide, tall;
		/** Gira entero; si no, solo se balancea (las cosas planas no se verían de canto). */
		private final boolean whole;

		private Spin(Content content, Vector3f centre, float wide, float tall, boolean whole, float yaw, float pitch) {
			super(yaw, pitch);
			this.content = content;
			this.centre = centre;
			this.wide = wide;
			this.tall = tall;
			this.whole = whole;
		}

		void draw(ManualScreen screen, boolean right, int x, int y, int w, int h) {
			float seconds = screen.seconds();
			float turn = held ? 0f : whole ? seconds * 0.6f : (float) Math.sin(seconds * 1.3f) * 0.5f;
			screen.view(right, x, y, w, h, content.draw(seconds), camera(turn), centre, Math.min(w / wide, h / tall));
			screen.turnZone(x, y, w, h, this);
		}
	}

	static Spin item(ItemStack stack) {
		ItemStackRenderState state = new ItemStackRenderState();
		Minecraft client = Minecraft.getInstance();
		client.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.NONE, client.level, null, 0);
		GuideRigs.Painter painter = (pose, collector) -> state.submit(pose, collector, GuideRigs.LIGHT, OverlayTexture.NO_OVERLAY, 0);
		boolean solid = state.usesBlockLight();
		return new Spin(seconds -> List.of(new ScenePip.Drawable(new Matrix4f(), painter)), new Vector3f(), solid ? 1.9f : 1.3f,
				solid ? 1.75f : 1.15f, solid, solid ? (float) Math.PI - 0.6f : (float) Math.PI, solid ? 0.45f : 0f);
	}

	/** Casco, pechera, grebas y botas, en el orden de la estación. */
	private static final String[] SUIT = { "mech_helmet", "mech_chestplate", "mech_leggings", "mech_boots" };

	/** Una entidad del juego, o null si no existe. */
	static Spin entity(String id) {
		Identifier key = Identifier.parse(ManualContent.qualify(id));
		if (!BuiltInRegistries.ENTITY_TYPE.containsKey(key)) {
			return null;
		}
		EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(key);
		// El traje suelto espera de rodillas y solo: se enseña puesto en un maniquí, de pie.
		boolean suit = type == ModEntities.MECH_SUIT;
		Entity entity = suit ? Stage.spawn(EntityType.MANNEQUIN) : Stage.spawn(type);
		if (entity == null) {
			return null;
		}
		if (suit) {
			for (int i = 0; i < SUIT.length; i++) {
				((LivingEntity) entity).setItemSlot(ArmorStationBlockEntity.SLOTS[i], ManualContent.stack(SUIT[i]));
			}
		}
		Stage.place(entity, 0, 0, 0, 0f);
		float height = entity.getBbHeight(), width = entity.getBbWidth();
		return new Spin(seconds -> {
			entity.tickCount = (int) (seconds * 20f);
			return List.of(new ScenePip.Drawable(new Matrix4f(), GuideRigs.entity(entity)));
		}, new Vector3f(0f, height * 0.55f, 0f), Math.max(1.4f, width * 1.8f), Math.max(1.3f, height * 1.3f), true, (float) Math.PI - 0.5f, 0.25f);
	}

	/** Una escena de la guía montada entera: se gira y se le quitan capas. */
	static final class Build extends Turner {
		private final SceneModel model;
		/** La capa más alta que se enseña. */
		private int upTo;

		private Build(SceneModel model) {
			super(model.yaw(), model.pitch());
			this.model = model;
			this.upTo = model.top();
		}

		SceneModel model() {
			return model;
		}

		int layers() {
			return model.top() + 1;
		}

		int shown() {
			return upTo + 1;
		}

		void layer(int by) {
			upTo = Math.clamp(upTo + by, 0, model.top());
		}

		void draw(ManualScreen screen, boolean right, int x, int y, int w, int h) {
			Vector3f size = model.size();
			float cos = Math.abs((float) Math.cos(yaw)), sin = Math.abs((float) Math.sin(yaw));
			float wide = cos * size.x + sin * size.z;
			float tall = (float) (Math.cos(pitch) * size.y + Math.sin(Math.abs(pitch)) * (sin * size.x + cos * size.z));
			float scale = Math.min(34f, Math.min(w * 0.92f / wide, h * 0.92f / tall));
			screen.view(right, x, y, w, h, model.draw(screen.seconds() * 20f, upTo), camera(0f), model.centre(), scale);
			screen.turnZone(x, y, w, h, this);
		}
	}

	static Build build(String scene) {
		SceneModel model = SceneModel.of(scene);
		return model == null ? null : new Build(model);
	}

	private ManualViews() {
	}
}

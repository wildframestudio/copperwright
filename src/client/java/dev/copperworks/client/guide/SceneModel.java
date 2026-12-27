package dev.copperworks.client.guide;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/** Una escena de la guía ya montada entera, para enseñarla en el manual por capas o copiarla en el mundo. */
public final class SceneModel {
	private final Scene scene;
	private final Stage stage = new Stage();
	private final float[] since, from;
	/** La capa del suelo y la más alta. */
	private final int bottom, top;

	private SceneModel(Scene scene) {
		this.scene = scene;
		for (int i = 0; i < scene.steps().size(); i++) {
			stage.step(i);
			scene.steps().get(i).accept(stage);
		}
		since = new float[scene.steps().size()];
		from = new float[scene.steps().size()];
		Arrays.fill(since, -100f);
		bottom = (int) Math.floor(stage.min.y);
		top = (int) Math.floor(stage.max.y - 0.01f);
	}

	/** La escena con ese nombre, o null. */
	public static SceneModel of(String id) {
		Scene scene = Scenes.byId(id);
		return scene == null ? null : new SceneModel(scene);
	}

	public Scene scene() {
		return scene;
	}

	public float yaw() {
		return scene.yaw();
	}

	public float pitch() {
		return scene.pitch();
	}

	public Vector3f centre() {
		return new Vector3f(stage.min).add(stage.max).mul(0.5f);
	}

	public Vector3f size() {
		return new Vector3f(stage.max).sub(stage.min);
	}

	public int bottom() {
		return bottom;
	}

	public int top() {
		return top;
	}

	/** La maqueta en el instante {@code t} (en ticks), hasta la capa {@code layer}. */
	public List<ScenePip.Drawable> draw(float t, int layer) {
		return stage.draw(t, 0f, since, from, layer);
	}

	/** Cómo se ve cada celda una vez montada, en coordenadas de la escena. */
	public Map<BlockPos, List<ScenePip.Drawable>> standing() {
		return stage.standing();
	}

	/** Los bloques que la forman, en coordenadas de la escena. */
	public Map<BlockPos, BlockState> blocks() {
		return stage.blocks;
	}
}

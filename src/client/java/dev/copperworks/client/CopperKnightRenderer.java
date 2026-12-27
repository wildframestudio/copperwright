package dev.copperworks.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import dev.copperworks.CopperWorks;
import dev.copperworks.entity.CopperKnight;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** El Caballero de Cobre con el modelo y las animaciones de Blockbench. */
public class CopperKnightRenderer extends MobRenderer<CopperKnight, CopperKnightRenderer.State, CopperKnightRenderer.Model> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(CopperWorks.id("copper_knight"), "main");
	private static final Identifier BRIGHT = CopperWorks.id("textures/entity/copper_knight.png");
	private static final Identifier OXIDIZED = CopperWorks.id("textures/entity/copper_knight_oxidized.png");
	private static final Identifier GLOW = CopperWorks.id("textures/entity/copper_knight_glow.png");
	/** En la última fase todo lo que brillaba en azul es morado. */
	private static final Identifier FINAL = CopperWorks.id("textures/entity/copper_knight_phase3.png");
	private static final Identifier FINAL_GLOW = CopperWorks.id("textures/entity/copper_knight_phase3_glow.png");
	/** Ticks en que se funde una animación con la siguiente. */
	private static final float BLEND = 4f;
	/** Cuánto de la zancada lleva cada unidad de lo andado, para que los pies no patinen. */
	private static final float STRIDE = 0.11f, RUN_STRIDE = 0.065f;

	public static class State extends LivingEntityRenderState {
		CopperKnight.Action action = CopperKnight.Action.SEATED, before = CopperKnight.Action.SEATED;
		/** Ticks en la acción actual y en la anterior al dejarla. */
		float actionTicks, beforeTicks;
		float rise;
		float dying = -1f;
		int phase;
		boolean scraped, running;
		int knight;
		/** Ticks reales desde que empezó lo de ahora. */
		float real, partial;
		/** Dónde estaba hace 0, 1, 2... ticks, respecto a donde se dibuja. */
		final Vec3[] past = new Vec3[10];
	}

	/** Un segundo modelo para calcular por dónde ha pasado la espada. */
	private final Model ghost;

	public CopperKnightRenderer(EntityRendererProvider.Context context) {
		super(context, new Model(context.bakeLayer(LAYER)), 0.9f);
		ghost = new Model(context.bakeLayer(LAYER));
		addLayer(new LivingEntityEmissiveLayer<>(this, state -> state.phase == 2 ? FINAL_GLOW : GLOW, (state, age) -> glow(state, age), getModel(),
				RenderTypes::entityTranslucentEmissive, false));
	}

	/** Las líneas cian se encienden al levantarse, se apagan con el óxido y laten en la sobrecarga. */
	private static float glow(State state, float age) {
		if (state.dying >= 0f) {
			return Mth.clamp(1f - (state.dying - 1.5f) / 3.5f, 0f, 1f);
		}
		if (state.phase == 2) {
			return 0.85f + 0.15f * Mth.sin(age * 0.35f);
		}
		if (state.phase == 1 && !state.scraped) {
			return 0.35f;
		}
		return 0.2f + 0.65f * state.rise;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(CopperKnight knight, State state, float partialTick) {
		super.extractRenderState(knight, state, partialTick);
		state.action = knight.action();
		state.before = knight.actionBefore();
		state.actionTicks = knight.actionAge(partialTick);
		state.beforeTicks = knight.actionBeforeTicks();
		state.rise = knight.shownRise(partialTick);
		state.dying = knight.deathTime > 0 ? (knight.deathTime + partialTick) / 20f : -1f;
		state.phase = knight.phase();
		state.scraped = knight.isScraped();
		state.running = knight.isRunning();
		state.knight = knight.getId();
		state.real = knight.actionReal(partialTick);
		state.partial = partialTick;
		Vec3 here = new Vec3(state.x, state.y, state.z);
		for (int i = 0; i < state.past.length; i++) {
			Vec3 was = knight.trail(i);
			state.past[i] = was == null || was.distanceToSqr(here) > 400 ? Vec3.ZERO : was.subtract(here);
		}
		// Al morir se ve la animación, no el tinte rojo.
		state.hasRedOverlay = knight.hurtTime > 0 && knight.deathTime == 0;
	}

	/** Su animación de muerte ya lo tumba: nada de girarlo de lado. */
	@Override
	protected float getFlipDegrees() {
		return 0f;
	}

	/** Es grande y el penacho, la espada y los saltos salen mucho de su caja. */
	@Override
	protected AABB getBoundingBoxForCulling(CopperKnight knight) {
		// Las ondas, los rayos y las grietas se dibujan con él y llegan mucho más lejos.
		return super.getBoundingBoxForCulling(knight).inflate(18.0);
	}

	/** En el destello se estira y se afina hasta desaparecer, y vuelve a salir igual. */
	@Override
	protected void scale(State state, PoseStack pose) {
		if (state.action == CopperKnight.Action.FLASH && state.dying < 0f) {
			float u = Mth.clamp(state.actionTicks / CopperKnight.Action.FLASH.length, 0f, 1f);
			float thin = Math.max(0.03f, Math.abs(u - 0.5f) * 2f);
			pose.scale(thin, 1f + (1f - thin) * 0.5f, thin);
		}
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		super.submit(state, pose, collector, camera);
		if (state.dying >= 0f) {
			return;
		}
		if (state.action == CopperKnight.Action.LUNGE && state.actionTicks >= CopperKnight.Action.LUNGE.impact
				&& state.actionTicks < CopperKnight.Action.LUNGE.impact + 14) {
			afterimages(state, pose, collector);
		}
		if (SWINGS.contains(state.action)) {
			swordTrail(state, pose, collector, camera);
		}
	}

	private static final java.util.EnumSet<CopperKnight.Action> SWINGS = java.util.EnumSet.of(CopperKnight.Action.SLASH,
			CopperKnight.Action.BACKSLASH, CopperKnight.Action.LUNGE, CopperKnight.Action.LEAP, CopperKnight.Action.SLAM,
			CopperKnight.Action.WHIRL, CopperKnight.Action.COUNTER, CopperKnight.Action.PHANTOM, CopperKnight.Action.ELECTRIC,
			CopperKnight.Action.INTRO, CopperKnight.Action.FLASH);

	/** Copias suyas de luz azul por donde acaba de pasar. */
	private void afterimages(State state, PoseStack pose, SubmitNodeCollector collector) {
		for (int i = 1; i <= 3; i++) {
			Vec3 was = state.past[i * 2];
			if (was.lengthSqr() < 0.3) {
				continue;
			}
			pose.pushPose();
			pose.translate(was.x, was.y, was.z);
			pose.mulPose(Axis.YP.rotationDegrees(180f - state.bodyRot));
			pose.scale(-1f, -1f, 1f);
			pose.translate(0f, -1.501f, 0f);
			int alpha = 120 - i * 30;
			collector.submitModel(getModel(), state, pose, RenderTypes.entityTranslucentEmissive(getTextureLocation(state)), 0xF000F0, OverlayTexture.NO_OVERLAY,
					alpha << 24 | (state.phase == 2 ? 0xB060FF : 0x3F9BFF), null, 0, null);
			pose.popPose();
		}
	}

	/** Las puntas de la hoja en el hueso de la espada, en bloques. */
	private static final Vector3f TIP = new Vector3f(0f, 0f, -46f / 16f), HILT = new Vector3f(0f, 0f, -12f / 16f);
	private static final String[] ARM = { "body", "waist", "chest", "arm_r", "forearm_r", "hand_r", "sword" };
	private static final int SAMPLES = 20;
	/** Cuánto hacia atrás llega la estela, en ticks de animación. */
	private static final float SPAN = 3.6f;

	/** Dónde están la punta y la base de la hoja en ese momento, respecto a él; null si no tiene espada. */
	private Vector3f[] blade(State state, float ticks, Vec3 moved) {
		State sample = new State();
		sample.action = state.action;
		sample.before = state.before;
		sample.beforeTicks = state.beforeTicks;
		sample.actionTicks = ticks;
		sample.phase = state.phase;
		sample.rise = state.rise;
		sample.ageInTicks = state.ageInTicks;
		sample.walkAnimationPos = state.walkAnimationPos;
		sample.walkAnimationSpeed = state.walkAnimationSpeed;
		ghost.setupAnim(sample);
		PoseStack stack = new PoseStack();
		stack.translate(moved.x, moved.y, moved.z);
		stack.mulPose(Axis.YP.rotationDegrees(180f - state.bodyRot));
		stack.scale(-1f, -1f, 1f);
		stack.translate(0f, -1.501f, 0f);
		ghost.root().translateAndRotate(stack);
		ModelPart sword = null;
		for (String bone : ARM) {
			sword = ghost.part(bone);
			sword.translateAndRotate(stack);
		}
		if (sword == null || !sword.visible || sword.zScale < 0.6f) {
			return null;
		}
		return new Vector3f[] { stack.last().pose().transformPosition(new Vector3f(TIP)), stack.last().pose().transformPosition(new Vector3f(HILT)) };
	}

	/** La estela de la espada: se ve donde la hoja va deprisa, y un destello avisa justo antes del golpe. */
	private void swordTrail(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		float tempo = state.real > 0.5f ? Math.max(0.5f, state.actionTicks / state.real) : 1f;
		Vector3f[][] blades = new Vector3f[SAMPLES][];
		for (int i = 0; i < SAMPLES; i++) {
			float back = SPAN * i / (SAMPLES - 1);
			if (state.actionTicks - back < 0f) {
				break;
			}
			// Dónde estaba él en ese momento (para la carga y el salto).
			float real = back / tempo;
			int whole = Math.min(state.past.length - 2, (int) real);
			Vec3 moved = state.past[whole].lerp(state.past[whole + 1], Math.clamp(real - whole, 0f, 1f));
			blades[i] = blade(state, state.actionTicks - back, moved);
		}
		float[] color = KnightEffects.energy(state.phase);
		float[] white = { 0.92f, 1f, 1f };
		collector.submitCustomGeometry(pose, RenderTypes.lightning(), (at, out) -> {
			for (int i = 0; i + 1 < SAMPLES; i++) {
				Vector3f[] a = blades[i], b = blades[i + 1];
				if (a == null || b == null) {
					break;
				}
				// Cuanto más rápido va, más brilla.
				float speed = Mth.clamp((a[0].distance(b[0]) - 0.08f) * 3.5f, 0f, 1f);
				float fadeA = speed * (1f - (float) i / SAMPLES), fadeB = speed * (1f - (float) (i + 1) / SAMPLES);
				if (fadeA <= 0.01f) {
					continue;
				}
				Vector3f midA = new Vector3f(a[1]).lerp(a[0], 0.72f), midB = new Vector3f(b[1]).lerp(b[0], 0.72f);
				streak(at, out, a[1], midA, midB, b[1], color, 0f, 0f, fadeA * 0.35f, fadeB * 0.35f);
				streak(at, out, midA, a[0], b[0], midB, color, fadeA * 0.35f, fadeB * 0.35f, fadeA * 0.9f, fadeB * 0.9f);
				Vector3f overA = new Vector3f(a[1]).lerp(a[0], 1.08f), overB = new Vector3f(b[1]).lerp(b[0], 1.08f);
				streak(at, out, a[0], overA, overB, b[0], white, fadeA, fadeB, 0f, 0f);
			}
		});
		int impact = state.action.impact;
		boolean melee = state.action == CopperKnight.Action.SLASH || state.action == CopperKnight.Action.BACKSLASH
				|| state.action == CopperKnight.Action.LUNGE || state.action == CopperKnight.Action.LEAP || state.action == CopperKnight.Action.SLAM
				|| state.action == CopperKnight.Action.COUNTER;
		if (melee && blades[0] != null && state.actionTicks >= impact - 7 && state.actionTicks < impact - 1) {
			// El destello en la punta: ahora viene.
			float t = (state.actionTicks - (impact - 7)) / 6f;
			Vector3f tip = blades[0][0];
			Vector3f right = camera.orientation.transform(new Vector3f(1f, 0f, 0f)), up = camera.orientation.transform(new Vector3f(0f, 1f, 0f));
			float size = 1.3f * Mth.sin(t * Mth.PI);
			collector.submitCustomGeometry(pose, RenderTypes.lightning(), (at, out) -> {
				for (Vector3f[] ray : new Vector3f[][] { { right, up }, { up, right } }) {
					Vector3f along = new Vector3f(ray[0]).mul(size), side = new Vector3f(ray[1]).mul(size * 0.07f);
					KnightEffects.quad(at, out, new Vector3f(tip).add(side), new Vector3f(tip).sub(side), new Vector3f(tip).add(along),
							new Vector3f(tip).add(along), white, 1f, color, 0f);
					KnightEffects.quad(at, out, new Vector3f(tip).add(side), new Vector3f(tip).sub(side), new Vector3f(tip).sub(along),
							new Vector3f(tip).sub(along), white, 1f, color, 0f);
				}
			});
		}
	}

	private static void streak(PoseStack.Pose at, VertexConsumer out, Vector3f a, Vector3f b, Vector3f c, Vector3f d, float[] color, float innerA,
			float innerD, float outerB, float outerC) {
		for (int side = 0; side < 2; side++) {
			Vector3f[] points = side == 0 ? new Vector3f[] { a, b, c, d } : new Vector3f[] { d, c, b, a };
			float[] alpha = side == 0 ? new float[] { innerA, outerB, outerC, innerD } : new float[] { innerD, outerC, outerB, innerA };
			for (int i = 0; i < 4; i++) {
				out.addVertex(at, points[i].x, points[i].y, points[i].z).setColor(color[0], color[1], color[2], Mth.clamp(alpha[i], 0f, 1f));
			}
		}
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return state.phase == 2 ? FINAL : state.phase == 1 && !state.scraped ? OXIDIZED : BRIGHT;
	}

	public static class Model extends EntityModel<State> {
		private final Map<String, ModelPart> parts;

		public Model(ModelPart root) {
			super(root);
			parts = KnightGeometry.bones(root);
		}

		ModelPart part(String name) {
			return parts.get(name);
		}

		@Override
		public void setupAnim(State state) {
			resetPose();
			pose(state).forEach((bone, v) -> {
				ModelPart part = parts.get(bone);
				if (part == null) {
					return;
				}
				// De Blockbench a Java: X e Y van al revés, tanto al girar como al mover.
				part.xRot += -v[0] * Mth.DEG_TO_RAD;
				part.yRot += -v[1] * Mth.DEG_TO_RAD;
				part.zRot += v[2] * Mth.DEG_TO_RAD;
				part.x += -v[3];
				part.y += -v[4];
				part.z += v[5];
				part.xScale *= v[6];
				part.yScale *= v[7];
				part.zScale *= v[8];
			});
			// La espada sin invocar no está, y las placas del pecho se le caen al estallar la última fase.
			ModelPart sword = parts.get("sword");
			sword.visible = sword.xScale > 0.01f && sword.yScale > 0.01f;
			boolean plates = state.phase < 2;
			parts.get("plate_l").visible = plates;
			parts.get("plate_r").visible = plates;
			if (state.dying < 0f && (state.action == CopperKnight.Action.SEATED || state.action == CopperKnight.Action.RISING
					|| state.action == CopperKnight.Action.WALK)) {
				ModelPart head = parts.get("head");
				head.yRot += Mth.clamp(state.yRot, -35f, 35f) * Mth.DEG_TO_RAD;
				head.xRot += Mth.clamp(state.xRot, -20f, 25f) * Mth.DEG_TO_RAD;
			}
		}

		/** Giro, posición y escala de cada hueso, fundiendo lo que hacía con lo que hace. */
		private static Map<String, float[]> pose(State state) {
			if (state.dying >= 0f) {
				Map<String, float[]> pose = new HashMap<>();
				add(pose, "muerte", state.dying, 1f);
				return pose;
			}
			Map<String, float[]> now = pose(state, state.action, state.actionTicks);
			// Los golpes encadenados enlazan más rápido.
			float mix = state.actionTicks / (state.action == CopperKnight.Action.WALK ? BLEND : 2.5f);
			// Sentarse y levantarse ya van enlazados de por sí.
			if (mix >= 1f || state.action == CopperKnight.Action.SEATED || state.action == CopperKnight.Action.RISING) {
				return now;
			}
			Map<String, float[]> was = pose(state, state.before, state.beforeTicks + state.actionTicks);
			for (String bone : was.keySet()) {
				now.computeIfAbsent(bone, b -> rest());
			}
			now.forEach((bone, v) -> {
				float[] old = was.getOrDefault(bone, rest());
				for (int i = 0; i < v.length; i++) {
					// Los giros, por el camino corto: 1080° y 0° son la misma postura.
					float step = i < 3 ? Mth.wrapDegrees(v[i] - old[i]) : v[i] - old[i];
					v[i] = old[i] + step * Math.max(0f, mix);
				}
			});
			return now;
		}

		private static Map<String, float[]> pose(State state, CopperKnight.Action action, float ticks) {
			Map<String, float[]> pose = new HashMap<>();
			float seconds = ticks / 20f;
			float age = state.ageInTicks / 20f;
			switch (action) {
				case SEATED -> add(pose, "sentado", age, 1f);
				// Se levanta según se le acerca el jugador, no según pasa el tiempo.
				case RISING -> add(pose, "levantarse", state.rise * MechAnimations.knight("levantarse").length(), 1f);
				case INTRO -> add(pose, "presentacion", seconds, 1f);
				case WALK -> {
					float walk = Mth.clamp(state.walkAnimationSpeed * 2.5f, 0f, 1f);
					add(pose, "reposo", age, 1f - walk);
					// Corriendo, si ya está la animación; si no, andar a zancadas y echado hacia delante.
					boolean running = state.running && MechAnimations.knight("correr") != null;
					add(pose, running ? "correr" : "andar", state.walkAnimationPos * (running ? RUN_STRIDE : STRIDE), walk);
					if (state.running && !running) {
						pose.computeIfAbsent("chest", b -> rest())[0] += 18f * walk;
						pose.computeIfAbsent("head", b -> rest())[0] -= 14f * walk;
					}
				}
				case SLASH -> add(pose, "tajo", seconds, 1f);
				case BACKSLASH -> either(pose, "tajo_reves", "contraataque", ticks, action, 0.4f);
				case LEAP -> either(pose, "tajo_salto", "golpe_suelo", ticks, action, 0.9f);
				case FLASH -> add(pose, "estocada", seconds, 1f);
				case LUNGE -> add(pose, "estocada", seconds, 1f);
				case SLAM -> add(pose, "golpe_suelo", seconds, 1f);
				case ELECTRIC -> add(pose, "electrificada", seconds, 1f);
				case WHIRL -> add(pose, "remolino", seconds, 1f);
				case PHANTOM -> add(pose, "espadas_fantasma", seconds, 1f);
				case BLOCK -> add(pose, "bloqueo", seconds, 1f);
				case COUNTER -> add(pose, "contraataque", seconds, 1f);
				case OXIDIZE -> add(pose, "oxidarse", seconds, 1f);
				case KNEEL -> add(pose, "rodilla", kneel(seconds), 1f);
			}
			return pose;
		}

		/**
		 * La animación "rodilla" dura 7 segundos, casi todos quieto en el suelo; en juego son 4: baja y se levanta a su
		 * ritmo y en medio solo respira una vez.
		 */
		private static float kneel(float seconds) {
			if (seconds < 1.65f) {
				return seconds;
			}
			if (seconds < 2.35f) {
				float breath = 1f - Math.abs((seconds - 1.65f) / 0.35f - 1f);
				return 1.65f + 0.8f * breath;
			}
			return 5.35f + (seconds - 2.35f);
		}

		/**
		 * La animación propia si ya está dibujada; si no, otra parecida estirada para que su golpe caiga en el mismo
		 * momento.
		 */
		private static void either(Map<String, float[]> pose, String name, String spare, float ticks, CopperKnight.Action action, float spareHit) {
			if (MechAnimations.knight(name) != null) {
				add(pose, name, ticks / 20f, 1f);
				return;
			}
			float end = MechAnimations.knight(spare).length();
			float time = ticks <= action.impact ? ticks / action.impact * spareHit
					: spareHit + (ticks - action.impact) / (action.length - action.impact) * (end - spareHit);
			add(pose, spare, time, 1f);
		}

		private static float[] rest() {
			return new float[] { 0, 0, 0, 0, 0, 0, 1, 1, 1 };
		}

		/** Suma la animación con ese peso (dos que se mezclan suman peso 1). */
		private static void add(Map<String, float[]> pose, String name, float time, float weight) {
			if (weight <= 0f) {
				return;
			}
			MechAnimations.Animation animation = MechAnimations.knight(name);
			if (animation == null) {
				return;
			}
			channel(pose, animation, animation.rotations(), time, 0, weight);
			channel(pose, animation, animation.positions(), time, 3, weight);
			animation.scales().keySet().forEach(bone -> {
				float[] v = animation.sample(animation.scales(), bone, time);
				float[] out = pose.computeIfAbsent(bone, b -> rest());
				for (int i = 0; i < 3; i++) {
					out[6 + i] += (v[i] - 1f) * weight;
				}
			});
		}

		private static void channel(Map<String, float[]> pose, MechAnimations.Animation animation,
				Map<String, List<MechAnimations.Key>> channel, float time, int from, float weight) {
			channel.keySet().forEach(bone -> {
				float[] v = animation.sample(channel, bone, time);
				float[] out = pose.computeIfAbsent(bone, b -> rest());
				for (int i = 0; i < 3; i++) {
					out[from + i] += v[i] * weight;
				}
			});
		}
	}
}

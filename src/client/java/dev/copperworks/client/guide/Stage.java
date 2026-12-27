package dev.copperworks.client.guide;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mojang.math.Axis;
import dev.copperworks.CopperWorks;
import dev.copperworks.block.RotorBlock;
import dev.copperworks.client.GuideRigs;
import dev.copperworks.registry.ModBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * El decorado de una escena: lo que hay puesto y cómo se mueve. Cada paso de la escena añade cosas (o cambia las que
 * ya había); lo recién puesto cae desde arriba. Las coordenadas son de bloques, con X a lo ancho, Y arriba y Z al fondo.
 */
public final class Stage {
	/** Cuánto tarda en caer en su sitio lo que se acaba de poner, en ticks. */
	private static final float DROP = 8f;

	/** Cómo se coloca algo en el instante {@code t} (ticks desde que empezó la escena). */
	private interface Pose {
		void apply(Matrix4f m, float t);
	}

	/** Lo que se prepara en cada fotograma: {@code t} es el tiempo de animación y {@code age}, lo que lleva puesto. */
	interface Maker {
		GuideRigs.Painter make(float t, float age);
	}

	/** {@code aged}: la postura cuenta desde que se puso, no desde que empezó la escena. */
	private record Thing(Pose pose, Maker maker, int born, boolean drops, boolean aged, int layer) {
	}

	/** Celdas que ocupa la escena, para encuadrarla. */
	final Vector3f min = new Vector3f(1e9f);
	final Vector3f max = new Vector3f(-1e9f);
	private final Map<String, Thing> things = new LinkedHashMap<>();
	private final Map<String, Integer> born = new LinkedHashMap<>();
	/** Los bloques que hay que poner en el mundo para montar lo mismo, con sus coordenadas de la escena. */
	final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
	private int step;

	void step(int step) {
		this.step = step;
	}

	/**
	 * La maqueta en este instante: {@code t} mueve las máquinas; {@code clock} y {@code since} (cuándo empezó cada paso),
	 * la caída de lo recién puesto, y {@code from}, el tiempo de animación en el que empezó cada uno.
	 */
	List<ScenePip.Drawable> draw(float t, float clock, float[] since, float[] from) {
		return draw(t, clock, since, from, Integer.MAX_VALUE);
	}

	/**
	 * Lo puesto en cada celda, en reposo, para el holograma: los bloques con sus piezas móviles. Lo que vuela, las
	 * criaturas, los trenes y lo que se monta solo (el pórtico y la cantera) se quedan fuera.
	 */
	Map<BlockPos, List<ScenePip.Drawable>> standing() {
		Map<BlockPos, List<ScenePip.Drawable>> out = new HashMap<>();
		things.forEach((key, thing) -> {
			String[] at = key.split(" ");
			if (!at[0].equals("at") && !at[0].equals("part")) {
				return;
			}
			if (at.length > 4 && (at[4].startsWith("car-") || at[4].equals("gantry") || at[4].equals("quarry"))) {
				return;
			}
			Matrix4f m = new Matrix4f();
			thing.pose.apply(m, 0f);
			BlockPos cell = new BlockPos(Integer.parseInt(at[1]), Integer.parseInt(at[2]), Integer.parseInt(at[3]));
			out.computeIfAbsent(cell, c -> new ArrayList<>()).add(new ScenePip.Drawable(m, thing.maker.make(0f, 0f)));
		});
		return out;
	}

	/** Lo mismo, solo hasta la capa {@code top} (la altura de la celda). */
	List<ScenePip.Drawable> draw(float t, float clock, float[] since, float[] from, int top) {
		List<ScenePip.Drawable> out = new ArrayList<>(things.size());
		for (Thing thing : things.values()) {
			if (thing.layer > top) {
				continue;
			}
			Matrix4f m = new Matrix4f();
			if (thing.drops) {
				float left = 1f - Math.min(1f, Math.max(0f, (clock - since[thing.born]) / DROP));
				m.translate(0f, left * left * 1.2f, 0f);
			}
			float age = Math.max(0f, t - from[thing.born]);
			thing.pose.apply(m, thing.aged ? age : t);
			out.add(new ScenePip.Drawable(m, thing.maker.make(t, age)));
		}
		return out;
	}

	private void put(String key, Pose pose, Maker maker, boolean drops, float x, float y, float z) {
		put(key, pose, maker, drops, false, x, y, z);
	}

	private void put(String key, Pose pose, Maker maker, boolean drops, boolean aged, float x, float y, float z) {
		// Lo que se cambia en un paso posterior no vuelve a caer.
		int first = born.computeIfAbsent(key, k -> step);
		things.put(key, new Thing(pose, maker, first, drops && first == step, aged, (int) Math.floor(y)));
		min.min(new Vector3f(x, y, z));
		max.max(new Vector3f(x + 1, y + 1, z + 1));
	}

	private static Maker model(BlockState state) {
		GuideRigs.Painter painter = painter(state);
		return (t, age) -> painter;
	}

	private static GuideRigs.Painter painter(BlockState state) {
		BlockModelRenderState render = new BlockModelRenderState();
		new BlockModelResolver(Minecraft.getInstance().getModelManager()).update(render, state, BlockDisplayContext.create());
		GuideRigs.Painter painter = (pose, collector) -> render.submit(pose, collector, GuideRigs.LIGHT, OverlayTexture.NO_OVERLAY, 0);
		boolean glass = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state)
				.hasMaterialFlag(BakedQuad.FLAG_TRANSLUCENT);
		return glass ? (GuideRigs.Glass) painter::paint : painter;
	}

	/** El modelo de un bloque, para dibujarlo desde un {@link Maker}. */
	static GuideRigs.Painter painter(String id, String props) {
		return painter(state(id, props));
	}

	/** Lo mismo, corrido esos bloques. */
	static GuideRigs.Painter shifted(float x, float y, float z, GuideRigs.Painter painter) {
		return (pose, collector) -> {
			pose.pushPose();
			pose.translate(x, y, z);
			painter.paint(pose, collector);
			pose.popPose();
		};
	}

	private static Maker icon(ItemStack stack, ItemDisplayContext context) {
		ItemStackRenderState render = new ItemStackRenderState();
		Minecraft client = Minecraft.getInstance();
		client.getItemModelResolver().updateForTopItem(render, stack, context, client.level, null, 0);
		GuideRigs.Painter painter = (pose, collector) -> render.submit(pose, collector, GuideRigs.LIGHT, OverlayTexture.NO_OVERLAY, 0);
		return (t, age) -> painter;
	}

	/** Una entidad suelta, solo para la maqueta: no entra en el mundo. */
	public static <E extends Entity> E spawn(EntityType<E> type) {
		return type.create(Minecraft.getInstance().level, EntitySpawnReason.TRIGGERED);
	}

	/** La deja en ese punto de la maqueta mirando a {@code yaw} grados, sin interpolar desde donde estaba. */
	public static void place(Entity entity, double x, double y, double z, float yaw) {
		entity.setPos(x, y, z);
		entity.setYRot(yaw);
		if (entity instanceof LivingEntity living) {
			living.yBodyRot = living.yBodyRotO = yaw;
			living.yHeadRot = living.yHeadRotO = yaw;
		}
		entity.setOldPosAndRot();
	}

	static Block block(String id) {
		return BuiltInRegistries.BLOCK.getValue(id.contains(":") ? net.minecraft.resources.Identifier.parse(id) : CopperWorks.id(id));
	}

	static ItemStack stack(String id) {
		return new ItemStack(BuiltInRegistries.ITEM.getValue(id.contains(":") ? net.minecraft.resources.Identifier.parse(id) : CopperWorks.id(id)));
	}

	/** El estado por defecto del bloque con las propiedades dadas ({@code "facing=south,half=upper"}). */
	static BlockState state(String id, String props) {
		BlockState state = block(id).defaultBlockState();
		if (!props.isEmpty()) {
			for (String pair : props.split(",")) {
				String[] kv = pair.split("=");
				Property<?> property = state.getBlock().getStateDefinition().getProperty(kv[0]);
				if (property != null) {
					state = with(state, property, kv[1]);
				}
			}
		}
		return state;
	}

	private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
		return property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);
	}

	// ---------------------------------------------------------------- lo que se puede poner

	/** Suelo de piedra lisa de x0..x1 y z0..z1, debajo de todo. */
	Stage floor(int x0, int x1, int z0, int z1) {
		Maker slab = model(Blocks.SMOOTH_STONE.defaultBlockState());
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				float fx = x, fz = z;
				put("floor " + x + " " + z, (m, t) -> m.translate(fx, -1f, fz), slab, false, x, -0.35f, z);
			}
		}
		return this;
	}

	/** Quita la losa de esa celda y enseña la piedra de debajo: el hoyo de una excavación. */
	Stage hole(int x, int z) {
		things.remove("floor " + x + " " + z);
		put("hole " + x + " " + z, (m, t) -> m.translate(x, -2f, z), model(Blocks.STONE.defaultBlockState()), false, x, -1f, z);
		return this;
	}

	/** Quita algo puesto con su clave ({@code "entity x"}, por ejemplo). */
	Stage remove(String key) {
		things.remove(key);
		if (key.startsWith("at ")) {
			String[] at = key.split(" ");
			blocks.remove(new BlockPos(Integer.parseInt(at[1]), Integer.parseInt(at[2]), Integer.parseInt(at[3])));
		}
		return this;
	}

	/** Un bloque tal como se ve puesto (sin sus piezas móviles). */
	Stage set(int x, int y, int z, String id, String props) {
		blocks.put(new BlockPos(x, y, z), state(id, props));
		put("at " + x + " " + y + " " + z, (m, t) -> m.translate(x, y, z), model(state(id, props)), true, x, y, z);
		return this;
	}

	Stage set(int x, int y, int z, String id) {
		return set(x, y, z, id, "");
	}

	/** Agua quieta, como una fuente del juego. Si va a ras de suelo, ocupa el sitio de la losa. */
	Stage pool(int x, int y, int z, boolean north, boolean south, boolean west, boolean east) {
		if (y < 0) {
			things.remove("floor " + x + " " + z);
		}
		float top = 8f / 9f;
		blocks.put(new BlockPos(x, y, z), Blocks.WATER.defaultBlockState());
		return water(x, y, z, GuideRigs.water(top, top, false, north, south, west, east));
	}

	/** Agua corriendo hacia el este, con la altura que tiene en cada borde; {@code west} y {@code east}, si se ven los extremos. */
	Stage stream(int x, int z, float high, float low, boolean west, boolean east) {
		// Cuanto más baja, más lejos de la fuente: el holograma solo pide el cubo de la fuente.
		int far = Math.round(8f - high * 9f);
		blocks.put(new BlockPos(x, 0, z), Blocks.WATER.defaultBlockState().setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, far));
		return water(x, 0, z, GuideRigs.water(high, low, true, true, true, west, east));
	}

	private Stage water(int x, int y, int z, GuideRigs.Painter painter) {
		put("at " + x + " " + y + " " + z, (m, t) -> m.translate(x, y, z), (t, age) -> painter, false, x, y, z);
		return this;
	}

	/** Algo que dibuja un renderizador del juego en el espacio de la celda. */
	Stage rig(String key, int x, int y, int z, Maker maker) {
		put("part " + x + " " + y + " " + z + " " + key, (m, t) -> m.translate(x, y, z), maker, true, x, y, z);
		return this;
	}

	/** Una entidad del juego; {@code maker} la coloca y la dibuja. {@code x}, {@code y} y {@code z}, para el encuadre. */
	Stage entity(String key, float x, float y, float z, Maker maker) {
		put("entity " + key, (m, t) -> {
		}, maker, true, x, y, z);
		return this;
	}

	/** La máquina entera como en el inventario (con sus piezas), mirando hacia {@code facing}. */
	Stage machine(int x, int y, int z, String item, Direction facing) {
		float yaw = yaw(facing);
		if (stack(item).getItem() instanceof BlockItem) {
			blocks.put(new BlockPos(x, y, z), state(item, "facing=" + facing.getSerializedName()));
		}
		put("at " + x + " " + y + " " + z, (m, t) -> m.translate(x + 0.5f, y + 0.5f, z + 0.5f).rotateY(yaw),
				icon(stack(item), ItemDisplayContext.NONE), true, x, y, z);
		return this;
	}

	static float yaw(Direction facing) {
		return (float) Math.toRadians(switch (facing) {
			case SOUTH -> 180f;
			case EAST -> -90f;
			case WEST -> 90f;
			default -> 0f;
		});
	}

	/** Lo que hace una pieza dentro de su bloque, ya orientado hacia donde mira. */
	interface Local {
		void apply(Matrix4f m, float t);
	}

	/**
	 * Una pieza móvil (de las que dibuja un renderizador) en la celda: {@code facing} orienta el bloque igual que en el
	 * juego y {@code local} hace el resto. Las que no miran a ningún lado usan {@link Direction#NORTH}.
	 */
	Stage part(String key, int x, int y, int z, RotorBlock.Part part, Direction facing, Local local) {
		return part(key, x, y, z, part, facing, local, false);
	}

	/** Como {@link #part}, pero {@code local} recibe lo que lleva puesta en vez del tiempo de la escena. */
	Stage partByAge(String key, int x, int y, int z, RotorBlock.Part part, Direction facing, Local local) {
		return part(key, x, y, z, part, facing, local, true);
	}

	private Stage part(String key, int x, int y, int z, RotorBlock.Part part, Direction facing, Local local, boolean aged) {
		float yaw = yaw(facing);
		put("part " + x + " " + y + " " + z + " " + key, (m, t) -> {
			m.translate(x + 0.5f, y + 0.5f, z + 0.5f);
			if (facing == Direction.UP) {
				m.rotateX((float) Math.PI / 2f);
			} else if (facing == Direction.DOWN) {
				m.rotateX((float) -Math.PI / 2f);
			} else {
				m.rotateY(yaw);
			}
			m.translate(-0.5f, -0.5f, -0.5f);
			local.apply(m, t);
		}, model(RotorBlock.of(ModBlocks.ROTOR, part)), true, aged, x, y, z);
		return this;
	}

	static float rad(float degrees) {
		return (float) Math.toRadians(degrees);
	}

	/**
	 * Un eje tumbado a lo largo de {@code axis} ({@code x}, {@code y} o {@code z}), girando. {@code before} y
	 * {@code after} son los píxeles que se alarga por cada punta para meterse en la máquina de al lado.
	 */
	Stage shaft(int x, int y, int z, char axis, float speed, float before, float after) {
		Local turn = (m, t) -> {
			m.translate(x + 0.5f, y + 0.5f, z + 0.5f);
			if (axis == 'x') {
				m.rotateZ((float) -Math.PI / 2f);
			} else if (axis == 'z') {
				m.rotateX((float) Math.PI / 2f);
			}
			m.rotateY(rad(t * speed)).translate(-0.5f, -0.5f, -0.5f);
		};
		blocks.put(new BlockPos(x, y, z), state("copper_shaft", "axis=" + axis));
		put("at " + x + " " + y + " " + z, turn::apply, model(RotorBlock.of(ModBlocks.ROTOR, RotorBlock.Part.SHAFT)), true, x, y, z);
		stub(x, y, z, turn, "a", -before / 16f, before / 16f);
		stub(x, y, z, turn, "b", 1f, after / 16f);
		return this;
	}

	private void stub(int x, int y, int z, Local turn, String end, float from, float length) {
		if (length > 0f) {
			put("part " + x + " " + y + " " + z + " stub " + end, (m, t) -> {
				turn.apply(m, t);
				m.translate(0f, from, 0f).scale(1f, length, 1f);
			}, model(RotorBlock.of(ModBlocks.ROTOR, RotorBlock.Part.SHAFT_STUB)), true, x, y, z);
		}
	}

	/**
	 * Un objeto que viaja por las tuberías de objetos, visto dentro igual que en el juego: los bloques giran y los planos
	 * miran a quien los ve ({@code facing}). A partir del tramo {@code beltFrom} ya ha salido y va tumbado sobre la cinta.
	 */
	Stage flow(String key, String item, float period, float phase, float facing, int beltFrom, Vector3f... path) {
		ItemStackRenderState inside = new ItemStackRenderState(), lying = new ItemStackRenderState();
		Minecraft client = Minecraft.getInstance();
		client.getItemModelResolver().updateForTopItem(inside, stack(item), ItemDisplayContext.GROUND, client.level, null, 0);
		client.getItemModelResolver().updateForTopItem(lying, stack(item), ItemDisplayContext.FIXED, client.level, null, 0);
		boolean solid = inside.usesBlockLight();
		float[] lengths = new float[path.length - 1];
		float total = 0f;
		for (int i = 0; i < lengths.length; i++) {
			total += lengths[i] = path[i].distance(path[i + 1]);
		}
		float whole = total;
		// Dónde va en el instante t: el tramo y el punto.
		java.util.function.BiFunction<Float, Vector3f, Integer> where = (t, at) -> {
			float along = (((t / period + phase) % 1f + 1f) % 1f) * whole;
			int leg = 0;
			while (leg < lengths.length - 1 && along > lengths[leg]) {
				along -= lengths[leg++];
			}
			at.set(path[leg]).lerp(path[leg + 1], lengths[leg] == 0f ? 0f : along / lengths[leg]);
			return leg;
		};
		GuideRigs.Painter ride = (pose, collector) -> lying.submit(pose, collector, GuideRigs.LIGHT, OverlayTexture.NO_OVERLAY, 0);
		GuideRigs.Painter pipe = (pose, collector) -> inside.submit(pose, collector, GuideRigs.LIGHT, OverlayTexture.NO_OVERLAY, 0);
		put("fly " + key, (m, t) -> {
			Vector3f at = new Vector3f();
			int leg = where.apply(t, at);
			m.translate(at.x, at.y, at.z);
			if (leg >= beltFrom) {
				m.translate(0f, solid ? 0.125f : 0.02f, 0f);
				if (!solid) {
					m.rotateX((float) Math.PI / 2f);
				}
				m.scale(0.5f);
			} else {
				// Un poco más grandes que en el juego, para que se distingan a la distancia de la maqueta.
				float scale = solid ? 1.3f : 0.95f;
				m.rotateY(solid ? rad(t * 4f) : facing).translate(0f, -(solid ? 3f : 2f) / 16f * scale, 0f).scale(scale);
			}
		}, (t, age) -> where.apply(t, new Vector3f()) >= beltFrom ? ride : pipe, false,
				path[0].x - 0.5f, path[0].y - 0.5f, path[0].z - 0.5f);
		return this;
	}

	/** Un objeto pequeño que va de un punto a otro una y otra vez, haciendo un arco de altura {@code arc}. */
	Stage fly(String key, String item, Vector3f from, Vector3f to, float arc, float period, float phase) {
		Vector3f a = new Vector3f(from), b = new Vector3f(to);
		put("fly " + key, (m, t) -> {
			float k = ((t / period + phase) % 1f + 1f) % 1f;
			Vector3f at = new Vector3f(a).lerp(b, k);
			m.translate(at.x, at.y + arc * 4f * k * (1f - k), at.z).scale(1.6f);
		}, icon(stack(item), ItemDisplayContext.GROUND), false, from.x - 0.5f, from.y - 0.5f, from.z - 0.5f);
		return this;
	}

	/**
	 * Un objeto que va por la cinta, tumbado como en el juego, recorriendo {@code path} (puntos a ras de la banda) una y
	 * otra vez. Con {@code aged}, el recorrido empieza al ponerlo.
	 */
	Stage ride(String key, String item, float period, float phase, boolean aged, Vector3f... path) {
		ItemStackRenderState render = new ItemStackRenderState();
		Minecraft client = Minecraft.getInstance();
		client.getItemModelResolver().updateForTopItem(render, stack(item), ItemDisplayContext.FIXED, client.level, null, 0);
		boolean solid = render.usesBlockLight();
		GuideRigs.Painter painter = (pose, collector) -> render.submit(pose, collector, GuideRigs.LIGHT, OverlayTexture.NO_OVERLAY, 0);
		float[] lengths = new float[path.length - 1];
		float total = 0f;
		for (int i = 0; i < lengths.length; i++) {
			total += lengths[i] = path[i].distance(path[i + 1]);
		}
		float whole = total;
		put("fly " + key, (m, t) -> {
			float along = (((t / period + phase) % 1f + 1f) % 1f) * whole;
			int leg = 0;
			while (leg < lengths.length - 1 && along > lengths[leg]) {
				along -= lengths[leg++];
			}
			Vector3f a = path[leg], b = path[leg + 1];
			Vector3f at = new Vector3f(a).lerp(b, lengths[leg] == 0f ? 0f : along / lengths[leg]);
			// En las cuestas se inclina con la banda.
			float run = (float) Math.hypot(b.x - a.x, b.z - a.z), rise = b.y - a.y;
			m.translate(at.x, at.y, at.z);
			if (run > 0f && rise != 0f) {
				float tilt = (float) Math.atan2(rise, run);
				m.rotate(tilt, (b.z - a.z) / run * -1f, 0f, (b.x - a.x) / run);
			}
			m.translate(0f, solid ? 0.125f : 0.02f, 0f);
			if (!solid) {
				m.rotateX(rad(90f));
			}
			m.scale(0.5f);
		}, (t, age) -> painter, false, aged, path[0].x - 0.5f, path[0].y - 0.5f, path[0].z - 0.5f);
		return this;
	}

	/** Un objeto tumbado en la cinta, en ese punto, para dibujarlo desde un {@link Maker}. */
	static GuideRigs.Painter lying(String item, float x, float y, float z) {
		ItemStackRenderState render = new ItemStackRenderState();
		Minecraft client = Minecraft.getInstance();
		client.getItemModelResolver().updateForTopItem(render, stack(item), ItemDisplayContext.FIXED, client.level, null, 0);
		boolean solid = render.usesBlockLight();
		return (pose, collector) -> {
			pose.pushPose();
			pose.translate(x, y + (solid ? 0.125f : 0.02f), z);
			if (!solid) {
				pose.mulPose(Axis.XP.rotationDegrees(90f));
			}
			pose.scale(0.5f, 0.5f, 0.5f);
			render.submit(pose, collector, GuideRigs.LIGHT, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		};
	}

	/** Un objeto quieto que flota y da vueltas, para señalar qué se usa. */
	Stage show(String key, String item, float x, float y, float z) {
		put("show " + key, (m, t) -> m.translate(x, y + 0.08f * (float) Math.sin(t * 0.12f), z).rotateY(t * 0.05f).scale(2f),
				icon(stack(item), ItemDisplayContext.GROUND), false, x - 0.5f, y - 0.5f, z - 0.5f);
		return this;
	}

	/** Un objeto tumbado sobre algo, como la pieza en el yunque de la prensa ({@code y} es la altura de apoyo). */
	Stage lying(String key, String item, float x, float y, float z) {
		put("show " + key, (m, t) -> m.translate(x, y, z).rotateY(rad(20f)).rotateX(rad(90f)).scale(0.5f),
				icon(stack(item), ItemDisplayContext.FIXED), false, x - 0.5f, y - 0.5f, z - 0.5f);
		return this;
	}

	/** Un bloque que se mueve (una plataforma que sube, por ejemplo). */
	Stage moving(String key, int x, int y, int z, String id, String props, Local local) {
		put("at " + x + " " + y + " " + z + " " + key, (m, t) -> {
			m.translate(x, y, z);
			local.apply(m, t);
		}, model(state(id, props)), true, x, y, z);
		return this;
	}

	/** Deja sitio en el encuadre para algo que sobresale de sus celdas (ruedas, velas). */
	Stage include(float x, float y, float z) {
		min.min(new Vector3f(x, y, z));
		max.max(new Vector3f(x + 1, y + 1, z + 1));
		return this;
	}

	/** Quita lo puesto en la celda, con sus piezas. */
	Stage clear(int x, int y, int z) {
		things.keySet().removeIf(key -> key.equals("at " + x + " " + y + " " + z) || key.startsWith("part " + x + " " + y + " " + z + " "));
		return this;
	}

	Stage clearShow() {
		things.keySet().removeIf(key -> key.startsWith("show ") || key.startsWith("fly "));
		return this;
	}
}

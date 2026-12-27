package dev.copperworks.client.book;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;

import com.mojang.blaze3d.platform.InputConstants;
import dev.copperworks.CopperWorks;
import dev.copperworks.book.Manual;
import dev.copperworks.book.ManualNotesPayload;
import dev.copperworks.book.ManualProgress;
import dev.copperworks.book.ManualProgressPayload;
import dev.copperworks.client.MechAnimations;
import dev.copperworks.client.guide.SceneModel;
import dev.copperworks.client.guide.ScenePip;
import dev.copperworks.client.mixin.ClientAdvancementsAccessor;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.MultilineTextField;
import net.minecraft.client.gui.components.Whence;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * El manual abierto. Con el libro en la mano, primero se abre en primera persona (ManualHand) y luego sigue la doble
 * página plana, del mismo dibujo, para que no se note el corte; al pasar hoja cruza una hoja dibujada. Todo lo que se
 * puede pulsar lo apunta cada pieza al dibujarse. La misma pantalla, sin abrirse, dibuja el libro dejado en una esquina.
 */
public final class ManualScreen extends Screen {
	static final int SPREAD_W = 340, SPREAD_H = 220;
	/** Dónde empieza cada lado y su tamaño. */
	private static final int LEFT_PAGE = 18, RIGHT_PAGE = 182, PAGE_TOP = 18;
	/** El libro cerrado se ve un poco más pequeño que abierto. */
	private static final float CLOSED = 0.8f;

	/** Los dibujos de icons.png. */
	static final int BACK = 0, PREV = 1, NEXT = 2, SEARCH = 3, LOCK = 4, NEW = 5, TICK = 6, BOOKMARK = 7, WORLD = 8, UP = 9,
			DOWN = 10, PIN = 11, NOTES = 12, MOVE = 13, TURN = 14, REMOVE = 15;
	/** Lo que mide la tira de iconos. */
	static final int ICONS_W = 256;

	private static final Identifier SPREAD = CopperWorks.id("textures/gui/manual/spread.png");
	private static final Identifier RIBBONS = CopperWorks.id("textures/gui/manual/ribbons.png");
	static final Identifier ICONS = CopperWorks.id("textures/gui/manual/icons.png");
	private static final Identifier RECIPE = CopperWorks.id("textures/gui/manual/recipe.png");
	/** La hoja que cruza: fotogramas de la doble página entera, de derecha a izquierda. */
	private static final Identifier LEAF = CopperWorks.id("textures/gui/manual/hoja_pasa.png");
	private static final Identifier NOTES_PAPER = CopperWorks.id("textures/gui/manual/notas.png");
	private static final Identifier CORNER = CopperWorks.id("textures/gui/manual/esquina.png");
	private static final int LEAF_FRAMES = 8;
	/** El marco del libro en la esquina y el borde hasta su hoja. */
	static final int CORNER_W = 160, CORNER_H = 200, CORNER_PAD = 10;
	/** Segundos: la hoja que cruza, el libro que llega a su sitio (desde la mano o de la nada) y el que se va. */
	private static final float PASS = 0.36f, ARRIVE = 0.16f, ARRIVE_FAR = 0.24f, LEAVE = 0.16f;
	/** Lo que tarda el libro en subir de la mano y en volver a bajar. */
	private static final float LIFT = 0.35f, DROP = 0.25f;
	private static final int NOTE_W = 136, NOTE_LINES = 17;

	/** Las ventanas en 3D: cada una con su clase, para que el juego les dé su propia textura. */
	abstract static class View implements ScenePip.View {
		private final List<ScenePip.Drawable> drawables;
		private final Quaternionf camera;
		private final Vector3f centre;
		private final float scale;
		private final int x0, y0, x1, y1;
		private final ScreenRectangle bounds;

		View(List<ScenePip.Drawable> drawables, Quaternionf camera, Vector3f centre, float scale, int x0, int y0, int x1, int y1) {
			this.drawables = drawables;
			this.camera = camera;
			this.centre = centre;
			this.scale = scale;
			this.x0 = x0;
			this.y0 = y0;
			this.x1 = x1;
			this.y1 = y1;
			this.bounds = PictureInPictureRenderState.getBounds(x0, y0, x1, y1, null);
		}

		@Override
		public List<ScenePip.Drawable> drawables() {
			return drawables;
		}

		@Override
		public Quaternionf camera() {
			return camera;
		}

		@Override
		public Vector3f centre() {
			return centre;
		}

		@Override
		public float scale() {
			return scale;
		}

		@Override
		public int x0() {
			return x0;
		}

		@Override
		public int y0() {
			return y0;
		}

		@Override
		public int x1() {
			return x1;
		}

		@Override
		public int y1() {
			return y1;
		}

		@Override
		public ScreenRectangle scissorArea() {
			return null;
		}

		@Override
		public ScreenRectangle bounds() {
			return bounds;
		}
	}

	static final class LeftView extends View {
		LeftView(List<ScenePip.Drawable> d, Quaternionf c, Vector3f m, float s, int x0, int y0, int x1, int y1) {
			super(d, c, m, s, x0, y0, x1, y1);
		}
	}

	static final class RightView extends View {
		RightView(List<ScenePip.Drawable> d, Quaternionf c, Vector3f m, float s, int x0, int y0, int x1, int y1) {
			super(d, c, m, s, x0, y0, x1, y1);
		}
	}

	private enum Phase {
		HAND_OPEN, ARRIVE, READING, LEAVE, HAND_CLOSE
	}

	/** Cómo va el libro en la mano: qué animación, en qué momento y cuánto ha subido (0 abajo, 1 delante). */
	record Held(String animation, float time, float raised) {
	}

	private record Place(String kind, String id, int spread) {
		static final Place HOME = new Place("home", "", 0);

		String encode() {
			return kind + ":" + id + ":" + spread;
		}

		static Place decode(String text) {
			String[] parts = text.split(":", -1);
			if (parts.length != 3) {
				return HOME;
			}
			try {
				return new Place(parts[0], parts[1], Integer.parseInt(parts[2]));
			} catch (NumberFormatException e) {
				return HOME;
			}
		}
	}

	/** Algo que se puede pulsar, arrastrar o que enseña un cartel al pasar por encima. */
	private record Zone(int x, int y, int w, int h, Runnable click, Component tooltip, ItemStack stack, ManualViews.Turner turner,
			boolean link) {
		boolean has(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private record Turn(long start, int direction) {
	}

	private record Puff(float x, float y, float vx, float vy, long born) {
	}

	private final Screen parent;
	private final int oxidation;
	private final ManualContent content;
	private ManualPages pages;
	private ManualProgress progress;
	private Place place;
	private List<ManualPages.Side> sides = List.of();
	/** Lo que había antes de la última hoja que se está pasando. */
	private List<ManualPages.Side> before = List.of();
	private int beforeSpread;
	private final Deque<Place> history = new ArrayDeque<>();
	private String query = "";

	private Phase phase;
	private long phaseStart;
	/** Se abrió con el libro en la mano, en primera persona. */
	private boolean fromHand;
	private InteractionHand hand = InteractionHand.MAIN_HAND;
	/** Dónde cae la doble página cuando está quieta. */
	private float homeLeft, homeTop, homeF = 1f;
	/** Abierta solo para dibujar el libro de la esquina; {@code side} es el lado que enseña. */
	private boolean pinned;
	private int side;
	private final List<String> notes = new ArrayList<>();
	private final MultilineTextField[] fields = new MultilineTextField[ManualNotesPayload.PAGES];
	/** La página de notas en la que se escribe, o -1. */
	private int focus = -1;
	private boolean notesDirty;
	private int ticks;
	private final long born = Util.getMillis();
	private final List<Turn> turns = new ArrayList<>();
	private final List<Puff> puffs = new ArrayList<>();
	private boolean clasped, opened;
	private int flips;

	private final List<Zone> zones = new ArrayList<>();
	/** Lo que dibuja ahora mismo no se puede pulsar (es la página de antes, que aún se ve). */
	private boolean muted;
	private ManualViews.Turner held;
	private Component hoveredLink;
	private float left, top, f = 1f;
	private double mouseX, mouseY;

	private ManualScreen(Screen parent, int oxidation, Place start, boolean animate) {
		super(Component.translatable("item.copperworks.copper_manual"));
		this.parent = parent;
		this.oxidation = oxidation;
		this.content = ManualContent.reload();
		ManualMesh.reload();
		Minecraft client = Minecraft.getInstance();
		this.progress = client.player == null ? ManualProgress.EMPTY : client.player.getAttachedOrElse(Manual.PROGRESS, ManualProgress.EMPTY);
		this.place = start != null ? start : Place.decode(progress.last());
		if (place.kind().equals("entry") && !content.entries.containsKey(place.id())
				|| place.kind().equals("category") && !content.categories.containsKey(place.id()) || place.kind().equals("search")) {
			place = Place.HOME;
		}
		List<String> saved = client.player == null ? List.of() : client.player.getAttachedOrElse(Manual.NOTES, List.of());
		for (int i = 0; i < ManualNotesPayload.PAGES; i++) {
			notes.add(i < saved.size() ? saved.get(i) : "");
		}
		if (client.player != null && !Manual.is(client.player.getMainHandItem()) && Manual.is(client.player.getOffhandItem())) {
			hand = InteractionHand.OFF_HAND;
		}
		fromHand = animate && handShows() && !ManualMesh.get().isEmpty() && MechAnimations.book("abrir") != null;
		boolean moving = animate && progress.animated();
		this.phase = !moving ? Phase.READING : fromHand ? Phase.HAND_OPEN : Phase.ARRIVE;
		this.fromHand &= moving;
		this.phaseStart = born;
		if (phase != Phase.HAND_OPEN) {
			sound(SoundEvents.BOOK_PAGE_TURN, 1f, 0.8f);
		}
	}

	/** Si el jugador tiene el manual en la mano y la está viendo (primera persona). */
	private boolean handShows() {
		Minecraft client = Minecraft.getInstance();
		return client.player != null && client.options.getCameraType().isFirstPerson() && Manual.is(client.player.getItemInHand(hand));
	}

	/** Abre el libro por donde se dejó. */
	public static ManualScreen open(Screen parent, int oxidation) {
		return new ManualScreen(parent, oxidation, null, true);
	}

	/** Abre directamente la entrada que habla de ese objeto, o null si no hay ninguna. */
	public static ManualScreen about(Screen parent, ItemStack stack) {
		ManualContent.Entry entry = ManualContent.current().of(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()));
		return entry == null ? null : new ManualScreen(parent, 0, new Place("entry", entry.id(), 0), false);
	}

	/** Para las pruebas: ir a una entrada, categoría o la portada sin animaciones. */
	public void show(String kind, String id, int spread) {
		phase = Phase.READING;
		turns.clear();
		place = new Place(kind, id, spread);
		rebuild();
	}

	/** Para las pruebas: dejar la apertura o el cierre en ese instante (segundos desde que empieza, en la mano). */
	public void freeze(boolean closing, float seconds) {
		fromHand = true;
		phase = closing ? Phase.HAND_CLOSE : Phase.HAND_OPEN;
		phaseStart = Util.getMillis() - (long) (seconds * 1000f);
		clasped = opened = true;
		flips = 9;
	}

	/** Para las pruebas: la hoja a medio pasar y el libro llegando a su sitio. */
	public void freezeTurn(int direction, float progress) {
		turns.clear();
		turns.add(new Turn(Util.getMillis() - (long) (progress * PASS * 1000f), direction));
	}

	/** Para las pruebas: escribir en una página de notas. */
	public void write(int page, String text) {
		show("notes", "", page / 2);
		focus = page;
		field(page).insertText(text);
		saveNotes();
	}

	/** Para las pruebas: dejar el holograma de una escena donde se mira. */
	public void ghost(String scene) {
		placeInWorld(SceneModel.of(scene));
	}

	/** Deja esta página en una esquina de la pantalla y cierra el libro. */
	public void pin() {
		saveNotes();
		ManualPin.pin(place.encode(), place.spread() * 2);
		onClose();
	}

	/** Para las pruebas: abrir el apartado de notas y si hay algo en la esquina. */
	public static boolean cornerShown() {
		return ManualPin.active();
	}

	@Override
	protected void init() {
		pinned = false;
		f = homeF = Math.min(1f, Math.min((width - 8) / 372f, (height - 6) / 244f));
		left = homeLeft = width / 2f - SPREAD_W * f / 2f;
		top = homeTop = height / 2f - SPREAD_H * f / 2f + 4f * f;
		pages = new ManualPages(this, content, font);
		rebuild();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ------------------------------------------------------------------ lo que preguntan las páginas

	Minecraft minecraft() {
		return minecraft;
	}

	/** Segundos desde que se abrió. */
	float seconds() {
		return (Util.getMillis() - born) / 1000f;
	}

	String query() {
		return query;
	}

	boolean animated() {
		return progress.animated();
	}

	boolean read(String entry) {
		return progress.read().contains(entry);
	}

	/** Si ese logro ya está conseguido (sin logro, siempre). */
	boolean unlocked(String advancement) {
		if (advancement.isEmpty()) {
			return true;
		}
		if (minecraft.getConnection() == null) {
			return false;
		}
		ClientAdvancements advancements = minecraft.getConnection().getAdvancements();
		AdvancementHolder holder = advancements.get(Identifier.parse(advancement));
		if (holder == null) {
			return false;
		}
		AdvancementProgress done = ((ClientAdvancementsAccessor) advancements).copperworks$progress().get(holder);
		return done != null && done.isDone();
	}

	boolean hovering(int x, int y, int w, int h) {
		return !muted && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
	}

	void zone(int x, int y, int w, int h, Runnable click, Component tooltip) {
		if (!muted) {
			zones.add(new Zone(x, y, w, h, click, tooltip, ItemStack.EMPTY, null, false));
		}
	}

	void link(int x, int y, int w, int h, String target) {
		if (!muted) {
			String id = target.startsWith("entry:") ? target.substring(6) : target;
			zones.add(new Zone(x, y, w, h, () -> openEntry(id), null, ItemStack.EMPTY, null, true));
		}
	}

	void turnZone(int x, int y, int w, int h, ManualViews.Turner turner) {
		if (!muted) {
			zones.add(new Zone(x, y, w, h, null, null, ItemStack.EMPTY, turner, false));
		}
	}

	/** Un objeto: con su cartel al pasar y, si tiene entrada en el manual, se puede pulsar para ir a ella. */
	void itemZone(GuiGraphicsExtractor g, int x, int y, ItemStack stack) {
		g.item(stack, x, y);
		if (!muted && !stack.isEmpty()) {
			ManualContent.Entry entry = content.of(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()));
			Runnable click = entry == null || entry.id().equals(place.id()) ? null : () -> openEntry(entry.id());
			zones.add(new Zone(x, y, 16, 16, click, null, stack, null, false));
		}
	}

	void icon(GuiGraphicsExtractor g, int x, int y, int which) {
		g.blit(RenderPipelines.GUI_TEXTURED, ICONS, x, y, which * 16, 0, 16, 16, ICONS_W, 16);
	}

	void button(GuiGraphicsExtractor g, int x, int y, int which, Runnable click, Component tooltip) {
		boolean over = hovering(x, y, 16, 16);
		if (over) {
			g.fill(x - 1, y - 1, x + 17, y + 17, 0x50A8622E);
		}
		icon(g, x, y, which);
		zone(x, y, 16, 16, () -> {
			click.run();
			sound(SoundEvents.COPPER_BULB_HIT, 1.4f, 0.5f);
		}, tooltip);
	}

	void slot(GuiGraphicsExtractor g, int x, int y) {
		g.blit(RenderPipelines.GUI_TEXTURED, RECIPE, x, y, 0, 0, 18, 18, 64, 48);
	}

	void bigSlot(GuiGraphicsExtractor g, int x, int y) {
		g.blit(RenderPipelines.GUI_TEXTURED, RECIPE, x, y, 18, 0, 26, 26, 64, 48);
	}

	void arrow(GuiGraphicsExtractor g, int x, int y) {
		g.blit(RenderPipelines.GUI_TEXTURED, RECIPE, x, y, 0, 26, 22, 15, 64, 48);
	}

	void image(GuiGraphicsExtractor g, Identifier texture, int x, int y, int w, int h) {
		g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, w, h, w, h);
	}

	/** Una ventana en 3D dentro de una página, en coordenadas de la doble página. */
	void view(boolean right, int x, int y, int w, int h, List<ScenePip.Drawable> drawables, Quaternionf camera, Vector3f centre,
			float scale) {
		int x0 = Math.round(left + x * f), y0 = Math.round(top + y * f);
		int x1 = Math.round(left + (x + w) * f), y1 = Math.round(top + (y + h) * f);
		g3d(right ? new RightView(drawables, camera, centre, scale * f, x0, y0, x1, y1)
				: new LeftView(drawables, camera, centre, scale * f, x0, y0, x1, y1));
	}

	private GuiGraphicsExtractor graphics;

	private void g3d(View view) {
		graphics.guiRenderState.addPicturesInPictureState(view);
	}

	/** A qué pantalla volver desde una que se abra encima: desde la esquina, a la que estaba. */
	Screen returnTo() {
		return pinned ? minecraft.screen : this;
	}

	// ------------------------------------------------------------------ moverse por el libro

	private void rebuild() {
		if (pages == null) {
			return;
		}
		sides = switch (place.kind()) {
			case "category" -> pages.category(content.categories.get(place.id()));
			case "entry" -> {
				ManualContent.Entry entry = content.entries.get(place.id());
				yield unlocked(entry.unlock()) ? pages.entry(entry) : pages.locked(entry);
			}
			case "search" -> pages.search(query);
			case "notes" -> pages.notes();
			default -> pages.home();
		};
		int spreads = Math.max(1, (sides.size() + 1) / 2);
		if (place.spread() >= spreads) {
			place = new Place(place.kind(), place.id(), spreads - 1);
		}
		side = Math.clamp(side, 0, Math.max(0, sides.size() - 1));
	}

	/** Cambia de sitio pasando la hoja hacia delante o hacia atrás. */
	private void go(Place next, int direction) {
		saveNotes();
		before = sides;
		beforeSpread = place.spread();
		place = next;
		focus = -1;
		side = pinned ? next.spread() * 2 : side;
		rebuild();
		if (turns.size() >= 4) {
			turns.removeFirst();
		}
		turns.add(new Turn(Util.getMillis(), direction));
		sound(SoundEvents.BOOK_PAGE_TURN, 1.05f + (float) Math.random() * 0.15f, 0.9f);
	}

	private void visit(Place next) {
		if (next.kind().equals(place.kind()) && next.id().equals(place.id())) {
			return;
		}
		history.push(place);
		go(next, 1);
	}

	void openCategory(String id) {
		visit(new Place("category", id, 0));
	}

	void openEntry(String id) {
		ManualContent.Entry entry = content.entries.get(id);
		if (entry == null) {
			return;
		}
		if (unlocked(entry.unlock()) && !read(id)) {
			save(progress.reading(id));
		}
		visit(new Place("entry", id, 0));
	}

	void openSearch() {
		query = "";
		visit(new Place("search", "", 0));
	}

	void openNotes() {
		visit(new Place("notes", "", 0));
		focus = 0;
	}

	void toggleAnimation() {
		save(progress.animation(!progress.animated()));
	}

	private void back() {
		if (!history.isEmpty()) {
			go(history.pop(), -1);
		} else if (place.kind().equals("entry")) {
			go(new Place("category", content.entries.get(place.id()).category(), 0), -1);
		} else if (!place.kind().equals("home")) {
			go(Place.HOME, -1);
		}
	}

	private boolean canGoBack() {
		return !history.isEmpty() || !place.kind().equals("home");
	}

	private void page(int by) {
		int spread = place.spread() + by;
		if (spread >= 0 && spread * 2 < sides.size()) {
			go(new Place(place.kind(), place.id(), spread), by);
		}
	}

	private void save(ManualProgress now) {
		progress = now;
		if (minecraft == null || minecraft.player == null) {
			return;
		}
		minecraft.player.setAttached(Manual.PROGRESS, now);
		if (ClientPlayNetworking.canSend(ManualProgressPayload.TYPE)) {
			ClientPlayNetworking.send(new ManualProgressPayload(now));
		}
	}

	/** Deja la construcción de la escena en el mundo como holograma y cierra el libro. */
	void placeInWorld(SceneModel model) {
		ManualGhost.start(model);
		remember();
		minecraft.setScreen(null);
	}

	private void remember() {
		if (!place.kind().equals("search")) {
			save(progress.at(place.encode()));
		}
	}

	@Override
	public void onClose() {
		if (phase == Phase.LEAVE || phase == Phase.HAND_CLOSE) {
			done();
			return;
		}
		remember();
		saveNotes();
		if (!progress.animated() || phase == Phase.HAND_OPEN) {
			sound(SoundEvents.BOOK_PUT, 0.8f, 1f);
			done();
			return;
		}
		phase = Phase.LEAVE;
		phaseStart = Util.getMillis();
		turns.clear();
		focus = -1;
		sound(SoundEvents.BOOK_PAGE_TURN, 0.8f, 0.8f);
	}

	private void done() {
		minecraft.setScreen(parent);
	}

	@Override
	public void removed() {
		saveNotes();
		super.removed();
	}

	@Override
	public void tick() {
		if (++ticks % 40 == 0) {
			saveNotes();
		}
	}

	private void sound(SoundEvent sound, float pitch, float volume) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
	}

	// ------------------------------------------------------------------ el libro en la mano

	private float phaseSeconds() {
		return (Util.getMillis() - phaseStart) / 1000f;
	}

	private static float ease(float x) {
		float t = Math.clamp(x, 0f, 1f);
		return t * t * (3f - 2f * t);
	}

	static float length(String animation) {
		MechAnimations.Animation found = MechAnimations.book(animation);
		return found == null ? 0f : found.length();
	}

	/** El libro se ve en la mano (también mientras se lee, con las manos debajo). */
	boolean holdsInHand() {
		return fromHand && handShows();
	}

	/** Lo que hay que dibujar en la mano ahora, o null si ya está la doble página. */
	Held held() {
		float t = phaseSeconds();
		if (phase == Phase.HAND_OPEN) {
			return new Held("abrir", Math.clamp(t - LIFT * 0.7f, 0f, length("abrir")), ease(t / LIFT));
		}
		if (phase == Phase.HAND_CLOSE) {
			return new Held("cerrar", Math.min(t, length("cerrar")), 1f - ease((t - length("cerrar")) / DROP));
		}
		return null;
	}

	int oxidation() {
		return oxidation;
	}

	/** El centro y el tamaño de la doble página, con lo que asoman las tapas, en píxeles de la pantalla. */
	float[] spreadRect() {
		return new float[] { homeLeft + SPREAD_W * homeF / 2f, homeTop + SPREAD_H * homeF / 2f, (SPREAD_W + 12) * homeF,
				(SPREAD_H + 8) * homeF };
	}

	/**
	 * Para que el libro abierto cuadre con la doble página (asomando un poco las tapas): cuántos píxeles mide un bloque y
	 * cuánto se estira en vertical. Y los bordes de las tapas abiertas.
	 */
	record Fit(float scale, float stretch, Vector3f min, Vector3f max) {
		Vector3f centre() {
			return new Vector3f(min).add(max).mul(0.5f);
		}
	}

	static Fit fit() {
		MechAnimations.Animation open = MechAnimations.book("abrir");
		Vector3f[] covers = ManualMesh.get().bounds(open, open.length(), bone -> bone.startsWith("tapa_"));
		float w = Math.max(0.01f, covers[1].x - covers[0].x), h = Math.max(0.01f, covers[1].y - covers[0].y);
		float scale = (SPREAD_W + 12) / w;
		return new Fit(scale, (SPREAD_H + 8) / h / scale, covers[0], covers[1]);
	}

	/** El libro cerrado y en reposo: su centro. */
	static Vector3f shut() {
		Vector3f[] shut = ManualMesh.get().bounds(null, 0f, bone -> !bone.startsWith("hoja_"));
		return new Vector3f(shut[0]).add(shut[1]).mul(0.5f);
	}

	/** Cuánto está abierto el libro en ese instante (0 cerrado, 1 abierto del todo). */
	static float openness(MechAnimations.Animation animation, float time) {
		MechAnimations.Animation open = MechAnimations.book("abrir");
		ManualMesh mesh = ManualMesh.get();
		float most = mesh.turned(open, "tapa_delantera", open.length());
		return most <= 0f ? 1f : Math.clamp(mesh.turned(animation, "tapa_delantera", time) / most, 0f, 1f);
	}

	/** Los primeros instantes en que una pieza empieza a moverse, para poner los sonidos a tiempo. */
	private float moves(String animation, String bone) {
		MechAnimations.Animation found = MechAnimations.book(animation);
		if (found == null) {
			return Float.MAX_VALUE;
		}
		var keys = found.rotations().get(bone);
		if (keys == null) {
			return Float.MAX_VALUE;
		}
		for (int i = 1; i < keys.size(); i++) {
			MechAnimations.Key a = keys.get(i - 1), b = keys.get(i);
			if (Math.abs(a.x() - b.x()) + Math.abs(a.y() - b.y()) + Math.abs(a.z() - b.z()) > 0.5f) {
				return a.time();
			}
		}
		return Float.MAX_VALUE;
	}

	private void openingEvents(float t) {
		if (!clasped && t >= moves("abrir", "broche_1")) {
			clasped = true;
			sound(SoundEvents.COPPER_TRAPDOOR_OPEN, 1.5f, 0.6f);
			sound(SoundEvents.FIRE_EXTINGUISH, 1.9f, 0.15f);
			steam(t);
		}
		if (!opened && t >= moves("abrir", "tapa_delantera")) {
			opened = true;
			sound(SoundEvents.COPPER_DOOR_OPEN, 0.8f, 0.5f);
		}
		float flip = moves("abrir", "hoja_1");
		if (flips < 3 && t >= flip + flips * 0.12f) {
			flips++;
			sound(SoundEvents.BOOK_PAGE_TURN, 0.95f + flips * 0.1f, 0.8f);
		}
	}

	/** Dos nubecillas de vapor donde saltan los broches. */
	private void steam(float t) {
		ManualMesh mesh = ManualMesh.get();
		MechAnimations.Animation open = MechAnimations.book("abrir");
		Vector3f centre = shut();
		float scale = fit().scale() * CLOSED;
		Random random = new Random(5);
		for (String clasp : List.of("broche_1", "broche_2")) {
			Vector3f[] at = mesh.bounds(open, t, clasp::equals);
			float x = SPREAD_W / 2f + ((at[0].x + at[1].x) / 2f - centre.x) * scale;
			float y = SPREAD_H / 2f - ((at[0].y + at[1].y) / 2f - centre.y) * scale;
			for (int i = 0; i < 7; i++) {
				puffs.add(new Puff(x, y, 6f + random.nextFloat() * 30f, -10f - random.nextFloat() * 26f, Util.getMillis()));
			}
		}
	}

	private void drawPuffs(GuiGraphicsExtractor g) {
		long now = Util.getMillis();
		puffs.removeIf(puff -> now - puff.born() > 600);
		for (Puff puff : puffs) {
			float age = (now - puff.born()) / 600f;
			int size = 2 + (int) (age * 6f), alpha = (int) (170 * (1f - age));
			int x = (int) (puff.x() + puff.vx() * age), y = (int) (puff.y() + puff.vy() * age);
			g.fill(x - size / 2, y - size / 2, x + size / 2 + 1, y + size / 2 + 1, alpha << 24 | 0xE8E4DC);
		}
	}

	// ------------------------------------------------------------------ dibujo

	private float arriveTime() {
		return fromHand ? ARRIVE : ARRIVE_FAR;
	}

	/** Un velo que entra y sale con el libro, sin desenfocar: así no hay salto desde la mano. */
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int screenX, int screenY, float partialTick) {
		float dim = switch (phase) {
			case HAND_OPEN, HAND_CLOSE -> 0f;
			case ARRIVE -> Math.clamp(phaseSeconds() / arriveTime(), 0f, 1f);
			case LEAVE -> 1f - Math.clamp(phaseSeconds() / LEAVE, 0f, 1f);
			case READING -> 1f;
		};
		if (dim > 0f) {
			g.fillGradient(0, 0, width, height, (int) (0x90 * dim) << 24 | 0x101010, (int) (0xB0 * dim) << 24 | 0x101010);
		}
	}

	/** La doble página creciendo hasta su sitio (desde donde estaba el libro en la mano, o desde abajo). */
	private void layout(float shown) {
		float from = fromHand ? 1.035f : 0.7f;
		f = homeF * (from + (1f - from) * shown);
		float cx = homeLeft + SPREAD_W * homeF / 2f, cy = homeTop + SPREAD_H * homeF / 2f + (fromHand ? 0f : (1f - shown) * 40f);
		left = cx - SPREAD_W * f / 2f;
		top = cy - SPREAD_H * f / 2f;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int screenX, int screenY, float partialTick) {
		graphics = g;
		zones.clear();
		float t = phaseSeconds();
		if (phase == Phase.HAND_OPEN) {
			float time = t - LIFT * 0.7f;
			if (time < length("abrir") && handShows()) {
				openingEvents(Math.max(0f, time));
				drawHandOver(g, (time - (length("abrir") - 0.35f)) / 0.3f);
				layout(1f);
				push(g);
				drawPuffs(g);
				g.pose().popMatrix();
				return;
			}
			phase = Phase.ARRIVE;
			phaseStart = Util.getMillis();
			t = 0f;
		}
		if (phase == Phase.HAND_CLOSE) {
			if (t >= length("cerrar") + DROP || !handShows()) {
				sound(SoundEvents.CHISELED_BOOKSHELF_INSERT, 0.7f, 1f);
				done();
				return;
			}
			drawHandOver(g, 1f - t / 0.2f);
			return;
		}
		if (phase == Phase.ARRIVE && t >= arriveTime()) {
			phase = Phase.READING;
		}
		if (phase == Phase.LEAVE && t >= LEAVE) {
			if (parent == null && holdsInHand() && MechAnimations.book("cerrar") != null) {
				phase = Phase.HAND_CLOSE;
				phaseStart = Util.getMillis();
				puffs.clear();
			} else {
				sound(SoundEvents.CHISELED_BOOKSHELF_INSERT, 0.7f, 1f);
				done();
			}
			return;
		}
		layout(switch (phase) {
			case ARRIVE -> ease(t / arriveTime());
			case LEAVE -> 1f - ease(t / LEAVE);
			default -> 1f;
		});
		mouseX = (screenX - left) / f;
		mouseY = (screenY - top) / f;
		long now = Util.getMillis();
		turns.removeIf(turn -> (now - turn.start()) / 1000f >= PASS);

		push(g);
		drawRibbons(g);
		g.blit(RenderPipelines.GUI_TEXTURED, SPREAD, 0, 0, 0, 0, SPREAD_W, SPREAD_H, SPREAD_W, SPREAD_H);
		drawSides(g);
		drawLeaf(g);
		g.nextStratum();
		drawButtons(g);
		drawPuffs(g);
		g.pose().popMatrix();
		if (phase == Phase.READING) {
			tooltip(g, screenX, screenY);
		}
	}

	/**
	 * La doble página dibujada encima del libro de la mano, apareciendo (o yéndose): se dibuja en la pantalla y no en la
	 * mano para que tenga exactamente los mismos colores que al leer.
	 */
	private void drawHandOver(GuiGraphicsExtractor g, float alpha) {
		if (alpha <= 0.02f) {
			return;
		}
		layout(0f);
		push(g);
		int colour = (int) (Math.min(1f, alpha) * 255f) << 24 | 0xFFFFFF;
		g.blit(RenderPipelines.GUI_TEXTURED, SPREAD, 0, 0, 0f, 0f, SPREAD_W, SPREAD_H, SPREAD_W, SPREAD_H, colour);
		g.pose().popMatrix();
	}

	/** La hoja dibujada que cruza de un lado al otro; hacia atrás, los mismos dibujos al revés. */
	private void drawLeaf(GuiGraphicsExtractor g) {
		if (turns.isEmpty()) {
			return;
		}
		long now = Util.getMillis();
		g.nextStratum();
		for (Turn turn : turns) {
			int frame = Math.clamp((int) ((now - turn.start()) / 1000f / PASS * LEAF_FRAMES), 0, LEAF_FRAMES - 1);
			if (turn.direction() < 0) {
				frame = LEAF_FRAMES - 1 - frame;
			}
			g.blit(RenderPipelines.GUI_TEXTURED, LEAF, 0, 0, frame * SPREAD_W, 0, SPREAD_W, SPREAD_H, SPREAD_W * LEAF_FRAMES,
					SPREAD_H);
		}
	}

	// ------------------------------------------------------------------ el libro en la esquina

	/**
	 * Dibuja un lado del libro en su marco, en ({@code x}, {@code y}) y a {@code k} de su tamaño. Con ratón (inventario
	 * abierto) se puede pulsar lo que sale en él.
	 */
	void drawCorner(GuiGraphicsExtractor g, float x, float y, float k, int screenX, int screenY, boolean cursor) {
		if (pages == null) {
			pages = new ManualPages(this, content, font);
			rebuild();
		}
		reloadNotes();
		graphics = g;
		zones.clear();
		turns.clear();
		left = x + CORNER_PAD * k;
		top = y + CORNER_PAD * k;
		f = k;
		mouseX = cursor ? (screenX - left) / f : -1000;
		mouseY = cursor ? (screenY - top) / f : -1000;
		g.pose().pushMatrix();
		g.pose().translate(left, top);
		g.pose().scale(k, k);
		g.blit(RenderPipelines.GUI_TEXTURED, CORNER, -CORNER_PAD, -CORNER_PAD, 0, 0, CORNER_W, CORNER_H, CORNER_W, CORNER_H);
		if (side < sides.size()) {
			ManualPages.Ctx ctx = new ManualPages.Ctx(this, font, 0, 0, false);
			for (ManualPages.Part part : sides.get(side).parts) {
				part.draw(g, ctx);
			}
		}
		g.nextStratum();
		Component count = Component.translatable("manual.copperworks.notes.page", side + 1, sides.size());
		g.text(font, count, (ManualPages.W - font.width(count)) / 2, ManualPages.H + 1, 0xFFF0D9B0, false);
		cornerButton(g, 18, ManualPages.H + 1, "‹", () -> flip(-1));
		cornerButton(g, ManualPages.W - 24, ManualPages.H + 1, "›", () -> flip(1));
		cornerButton(g, ManualPages.W, -CORNER_PAD + 1, "✕", ManualPin::unpin);
		g.pose().popMatrix();
		if (cursor) {
			tooltip(g, screenX, screenY);
		}
	}

	private void cornerButton(GuiGraphicsExtractor g, int x, int y, String label, Runnable click) {
		boolean over = hovering(x - 2, y - 1, 10, 10);
		g.text(font, label, x, y, over ? 0xFFFFFFFF : 0xFFF0D9B0, false);
		zone(x - 2, y - 1, 10, 10, click, null);
	}

	/** Un clic sobre el libro de la esquina; devuelve si ha caído en él (para que no haga nada detrás). */
	boolean clickCorner(double screenX, double screenY) {
		double mx = (screenX - left) / f, my = (screenY - top) / f;
		if (mx < -CORNER_PAD || my < -CORNER_PAD || mx >= CORNER_W - CORNER_PAD || my >= CORNER_H - CORNER_PAD) {
			return false;
		}
		mouseX = mx;
		mouseY = my;
		for (int i = zones.size() - 1; i >= 0; i--) {
			Zone zone = zones.get(i);
			if (zone.has(mx, my) && zone.click() != null) {
				zone.click().run();
				break;
			}
		}
		return true;
	}

	/** Pasa de lado en la esquina. */
	void flip(int by) {
		if (side + by >= 0 && side + by < sides.size()) {
			side += by;
			sound(SoundEvents.BOOK_PAGE_TURN, 1.2f, 0.6f);
		}
	}

	/** Dónde se quedó la esquina, para volver a abrir el libro ahí. */
	String cornerPlace() {
		return new Place(place.kind(), place.id(), side / 2).encode();
	}

	/** El libro que se dibuja en la esquina, sin llegar a abrirse. */
	static ManualScreen forCorner(String where, int side) {
		ManualScreen book = new ManualScreen(null, 0, Place.decode(where), false);
		book.side = side;
		book.pinned = true;
		return book;
	}

	/** Vuelve a abrir el libro donde estaba la esquina. */
	static ManualScreen at(String where) {
		return new ManualScreen(null, 0, Place.decode(where), true);
	}

	// ------------------------------------------------------------------ las notas

	private MultilineTextField field(int page) {
		if (fields[page] == null) {
			MultilineTextField field = new MultilineTextField(font, NOTE_W);
			field.setCharacterLimit(ManualNotesPayload.PAGE_LENGTH);
			field.setLineLimit(NOTE_LINES);
			field.setValue(notes.get(page), true);
			field.setValueListener(value -> {
				notes.set(page, value);
				notesDirty = true;
			});
			fields[page] = field;
		}
		return fields[page];
	}

	/** Las notas que tenga ahora el jugador (la esquina no las escribe: solo las enseña). */
	private void reloadNotes() {
		if (minecraft.player == null) {
			return;
		}
		List<String> saved = minecraft.player.getAttachedOrElse(Manual.NOTES, List.of());
		for (int i = 0; i < ManualNotesPayload.PAGES; i++) {
			String page = i < saved.size() ? saved.get(i) : "";
			if (!notes.get(i).equals(page)) {
				notes.set(i, page);
				fields[i] = null;
			}
		}
	}

	private void saveNotes() {
		if (!notesDirty || minecraft == null || minecraft.player == null) {
			return;
		}
		notesDirty = false;
		List<String> saved = List.copyOf(notes);
		minecraft.player.setAttached(Manual.NOTES, saved);
		if (ClientPlayNetworking.canSend(ManualNotesPayload.TYPE)) {
			ClientPlayNetworking.send(new ManualNotesPayload(saved));
		}
	}

	/** Las líneas tal como las parte la caja de texto: principio y final de cada una. */
	private List<int[]> noteLines(String value) {
		List<int[]> lines = new ArrayList<>();
		if (value.isEmpty()) {
			lines.add(new int[] { 0, 0 });
			return lines;
		}
		font.getSplitter().splitLines(value, NOTE_W, Style.EMPTY, false, (style, begin, end) -> lines.add(new int[] { begin, end }));
		if (value.charAt(value.length() - 1) == '\n') {
			lines.add(new int[] { value.length(), value.length() });
		}
		return lines;
	}

	/** Una página de notas: sus renglones, lo escrito y el cursor. */
	void notesPage(GuiGraphicsExtractor g, ManualPages.Ctx c, int page) {
		g.blit(RenderPipelines.GUI_TEXTURED, NOTES_PAPER, c.x(), c.y(), page % 2 == 0 ? LEFT_PAGE : RIGHT_PAGE, PAGE_TOP,
				ManualPages.W, ManualPages.H, SPREAD_W, SPREAD_H);
		MultilineTextField field = field(page);
		String value = field.value();
		boolean writing = focus == page && !pinned && !muted;
		if (value.isEmpty() && !writing && !pinned) {
			g.text(font, Component.translatable("manual.copperworks.notes.hint"), c.x() + 2, c.y() + 1, 0xFF8C6F55, false);
		}
		List<int[]> lines = noteLines(value);
		int cursor = field.cursor(), at = 0;
		for (int i = 0; i < lines.size(); i++) {
			if (lines.get(i)[0] <= cursor) {
				at = i;
			}
		}
		for (int i = 0; i < Math.min(lines.size(), NOTE_LINES); i++) {
			int[] line = lines.get(i);
			g.text(font, value.substring(line[0], line[1]), c.x() + 2, c.y() + 1 + i * 10, RichText.INK, false);
			if (writing && i == at && (int) (seconds() * 2) % 2 == 0) {
				int x = c.x() + 2 + font.width(value.substring(line[0], Math.clamp(cursor, line[0], line[1])));
				g.fill(x, c.y() + i * 10, x + 1, c.y() + 10 + i * 10, RichText.STRONG);
			}
		}
		Component number = Component.literal(String.valueOf(page + 1));
		g.text(font, number, c.x() + (ManualPages.W - font.width(number)) / 2, c.y() + 172, 0xFF8C6F55, false);
	}

	/** Un clic en una página de notas pone ahí el cursor. */
	private boolean clickNotes(double mx, double my) {
		int which = mx >= LEFT_PAGE && mx < LEFT_PAGE + ManualPages.W ? 0
				: mx >= RIGHT_PAGE && mx < RIGHT_PAGE + ManualPages.W ? 1 : -1;
		if (which < 0 || my < PAGE_TOP || my >= PAGE_TOP + ManualPages.H) {
			return false;
		}
		focus = place.spread() * 2 + which;
		MultilineTextField field = field(focus);
		String value = field.value();
		List<int[]> lines = noteLines(value);
		int[] line = lines.get(Math.clamp((int) ((my - PAGE_TOP) / 10), 0, lines.size() - 1));
		int x = (int) (mx - (which == 0 ? LEFT_PAGE : RIGHT_PAGE) - 2);
		int column = font.plainSubstrByWidth(value.substring(line[0], line[1]), Math.max(0, x + 3)).length();
		field.setSelecting(false);
		field.seekCursor(Whence.ABSOLUTE, line[0] + column);
		return true;
	}

	private void push(GuiGraphicsExtractor g) {
		g.pose().pushMatrix();
		g.pose().translate(left, top);
		g.pose().scale(f, f);
	}

	private void drawSides(GuiGraphicsExtractor g) {
		Turn last = turns.isEmpty() ? null : turns.getLast();
		for (int side = 0; side < 2; side++) {
			// Mientras cruza la hoja, el lado adonde va sigue enseñando lo de antes.
			boolean old = last != null && (side == 0 ? last.direction() > 0 : last.direction() < 0);
			List<ManualPages.Side> from = old ? before : sides;
			int index = (old ? beforeSpread : place.spread()) * 2 + side;
			if (index >= from.size()) {
				continue;
			}
			muted = old;
			ManualPages.Ctx ctx = new ManualPages.Ctx(this, font, side == 0 ? LEFT_PAGE : RIGHT_PAGE, PAGE_TOP, side == 1);
			for (ManualPages.Part part : from.get(index).parts) {
				part.draw(g, ctx);
			}
			muted = false;
		}
	}

	private void drawRibbons(GuiGraphicsExtractor g) {
		List<String> marks = progress.marks();
		for (int i = 0; i < marks.size(); i++) {
			ManualContent.Entry entry = content.entries.get(marks.get(i));
			if (entry == null) {
				continue;
			}
			int x = 196 + i * 18;
			boolean over = hovering(x, -14, 12, 16);
			int y = over ? -17 : -14;
			g.blit(RenderPipelines.GUI_TEXTURED, RIBBONS, x, y, i * 12, 0, 12, 32, 72, 32);
			zone(x, -17, 12, 19, () -> {
				if (minecraft.hasShiftDown()) {
					save(progress.toggle(entry.id()));
				} else {
					openEntry(entry.id());
				}
			}, Component.translatable("manual.copperworks.ribbon", entry.title()));
		}
	}

	private void drawButtons(GuiGraphicsExtractor g) {
		if (canGoBack()) {
			button(g, 4, 2, BACK, this::back, Component.translatable("manual.copperworks.back"));
		}
		if (place.spread() > 0) {
			button(g, 8, 201, PREV, () -> page(-1), Component.translatable("manual.copperworks.previous"));
		}
		if ((place.spread() + 1) * 2 < sides.size()) {
			button(g, 316, 201, NEXT, () -> page(1), Component.translatable("manual.copperworks.next"));
		}
		if (place.kind().equals("entry") && unlocked(content.entries.get(place.id()).unlock())) {
			boolean marked = progress.marks().contains(place.id());
			boolean full = !marked && progress.marks().size() >= ManualProgress.MAX_MARKS;
			button(g, 320, 2, BOOKMARK, () -> save(progress.toggle(place.id())), Component.translatable(marked
					? "manual.copperworks.bookmark.remove" : full ? "manual.copperworks.bookmark.full" : "manual.copperworks.bookmark.add"));
		}
		if (!place.kind().equals("search") && !place.kind().equals("home") && parent == null) {
			button(g, 301, 2, PIN, this::pin, Component.translatable("manual.copperworks.pin.add"));
		}
	}

	private void tooltip(GuiGraphicsExtractor g, int screenX, int screenY) {
		Zone over = null;
		for (Zone zone : zones) {
			if (zone.has(mouseX, mouseY)) {
				over = zone;
			}
		}
		Component link = over != null && over.link() ? Component.literal(over.x() + " " + over.y()) : null;
		if (link != null && !link.equals(hoveredLink)) {
			sound(SoundEvents.NOTE_BLOCK_HAT.value(), 1.8f, 0.25f);
		}
		hoveredLink = link;
		if (over == null) {
			return;
		}
		if (!over.stack().isEmpty()) {
			g.setTooltipForNextFrame(font, over.stack(), screenX, screenY);
		} else if (over.tooltip() != null) {
			g.setTooltipForNextFrame(font, over.tooltip(), screenX, screenY);
		}
	}

	// ------------------------------------------------------------------ ratón y teclado

	/** Cualquier tecla o clic se salta la apertura. */
	private boolean skipOpening() {
		if (phase != Phase.HAND_OPEN) {
			return false;
		}
		phase = Phase.READING;
		puffs.clear();
		return true;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (skipOpening()) {
			return true;
		}
		if (phase != Phase.READING) {
			return true;
		}
		double mx = (event.x() - left) / f, my = (event.y() - top) / f;
		if (place.kind().equals("notes") && clickNotes(mx, my)) {
			return true;
		}
		for (int i = zones.size() - 1; i >= 0; i--) {
			Zone zone = zones.get(i);
			if (!zone.has(mx, my)) {
				continue;
			}
			if (zone.turner() != null) {
				held = zone.turner();
				return true;
			}
			if (zone.click() != null) {
				zone.click().run();
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (held == null) {
			return super.mouseDragged(event, dx, dy);
		}
		held.drag(dx, dy);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		held = null;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (phase == Phase.READING && scrollY != 0) {
			page(scrollY < 0 ? 1 : -1);
			return true;
		}
		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_ESCAPE) {
			onClose();
			return true;
		}
		if (skipOpening()) {
			return true;
		}
		if (event.key() == InputConstants.KEY_PAGEUP || event.key() == InputConstants.KEY_PAGEDOWN) {
			page(event.key() == InputConstants.KEY_PAGEDOWN ? 1 : -1);
			return true;
		}
		// Escribiendo una nota, todas las teclas son de la caja de texto.
		if (place.kind().equals("notes") && focus >= 0) {
			field(focus).keyPressed(event);
			return true;
		}
		boolean typing = place.kind().equals("search");
		if (event.key() == InputConstants.KEY_BACKSPACE) {
			if (typing && !query.isEmpty()) {
				query = query.substring(0, query.offsetByCodePoints(query.length(), -1));
				place = new Place("search", "", 0);
				rebuild();
			} else {
				back();
			}
		} else if (event.key() == InputConstants.KEY_RIGHT) {
			page(1);
		} else if (event.key() == InputConstants.KEY_LEFT) {
			page(-1);
		} else if (!typing && minecraft.options.keyInventory.matches(event)) {
			onClose();
		} else {
			return super.keyPressed(event);
		}
		return true;
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (phase == Phase.READING && place.kind().equals("notes") && focus >= 0 && event.isAllowedChatCharacter()) {
			field(focus).insertText(event.codepointAsString());
			return true;
		}
		if (phase == Phase.READING && place.kind().equals("search") && event.isAllowedChatCharacter() && query.length() < 24) {
			query += event.codepointAsString();
			place = new Place("search", "", 0);
			rebuild();
			return true;
		}
		return super.charTyped(event);
	}
}

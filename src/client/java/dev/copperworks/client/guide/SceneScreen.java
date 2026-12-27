package dev.copperworks.client.guide;

import java.util.Arrays;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import dev.copperworks.CopperWorks;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * La ventana de una escena: la maqueta en 3D, el texto del paso y los botones para ir y volver. Los pasos avanzan solos;
 * arrastrando la maqueta se gira.
 */
public final class SceneScreen extends Screen {
	private static final Identifier WINDOW = CopperWorks.id("textures/gui/guide/scene.png");
	private static final int WIDTH = 248, HEIGHT = 200, SHEET = 256;
	/** Dónde se dibuja la maqueta, dentro de la ventana. */
	private static final int VIEW_X = 10, VIEW_Y = 24, VIEW_W = 228, VIEW_H = 115;
	private static final int INK = 0xFFF3E1C2;

	private final Screen parent;
	private final Scene scene;
	private final Vector3f centre;
	private final float scale;
	private float yaw, pitch;

	private Stage stage;
	private int step;
	private boolean paused;
	private boolean dragging;
	/** Ticks de animación (parados en pausa), del paso actual y reales. */
	private float motion, stepTime, clock;
	private long last;
	/** Cuándo empezó cada paso, en ticks reales: de ahí sale la caída de lo recién puesto. */
	private final float[] since;
	/** Y en ticks de animación, para lo que empieza a moverse al ponerlo. */
	private final float[] from;
	private int left, top;

	public SceneScreen(Scene scene, Screen parent) {
		super(Component.translatable(scene.titleKey()));
		this.scene = scene;
		this.parent = parent;
		this.yaw = scene.yaw();
		this.pitch = scene.pitch();
		this.since = new float[scene.steps().size()];
		this.from = new float[scene.steps().size()];

		// El encuadre sale de la escena completa, para que la cámara no salte de un paso a otro.
		Stage whole = build(scene.steps().size() - 1);
		centre = new Vector3f(whole.min).add(whole.max).mul(0.5f);
		Vector3f size = new Vector3f(whole.max).sub(whole.min);
		float cos = Math.abs((float) Math.cos(yaw)), sin = Math.abs((float) Math.sin(yaw));
		float wide = cos * size.x + sin * size.z;
		float tall = (float) (Math.cos(pitch) * size.y + Math.sin(pitch) * (sin * size.x + cos * size.z));
		scale = Math.min(44f, Math.min(VIEW_W * 0.94f / wide, VIEW_H * 0.94f / tall));
		show(0);
	}

	private Stage build(int upTo) {
		Stage built = new Stage();
		for (int i = 0; i <= upTo; i++) {
			built.step(i);
			scene.steps().get(i).accept(built);
		}
		return built;
	}

	private void show(int next) {
		step = next;
		stage = build(step);
		stepTime = 0f;
		since[step] = clock;
		from[step] = motion;
	}

	@Override
	protected void init() {
		left = (width - WIDTH) / 2;
		top = (height - HEIGHT) / 2;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}

	private Component text() {
		return Component.translatable(scene.stepKey(step));
	}

	/** Lo que dura un paso: más cuanto más haya que leer. */
	private float duration() {
		return Math.max(90f, text().getString().length() * 1.7f);
	}

	private boolean finished() {
		return step == scene.steps().size() - 1 && stepTime >= duration();
	}

	private void advance() {
		long now = Util.getMillis();
		float passed = last == 0L ? 0f : Math.min(5f, (now - last) / 50f);
		last = now;
		clock += passed;
		if (!paused) {
			motion += passed;
			stepTime += passed;
			if (stepTime >= duration() && step < scene.steps().size() - 1) {
				show(step + 1);
			}
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		advance();
		blit(g, 0, 0, 0, 0, WIDTH, HEIGHT);

		var camera = new Quaternionf().rotateZ((float) Math.PI).rotateX(-pitch).rotateY(yaw + (float) Math.PI);
		var scissor = g.scissorStack.peek();
		int x0 = left + VIEW_X, y0 = top + VIEW_Y, x1 = x0 + VIEW_W, y1 = y0 + VIEW_H;
		g.guiRenderState.addPicturesInPictureState(new ScenePip.State(stage.draw(motion, clock, since, from), camera, centre, scale, x0, y0, x1,
				y1, scissor, PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissor)));

		g.centeredText(font, title, left + WIDTH / 2, top + 6, INK);
		drawDots(g);
		List<FormattedCharSequence> lines = font.split(text(), 224);
		int shown = Math.min(3, lines.size());
		int y = top + 163 - shown * 9 / 2;
		for (int i = 0; i < shown; i++) {
			g.centeredText(font, lines.get(i), left + WIDTH / 2, y + i * 9, INK);
		}
		drawButton(g, mouseX, mouseY, 232, 3, 12, 72);
		drawButton(g, mouseX, mouseY, 92, 180, 18, 0);
		drawButton(g, mouseX, mouseY, 115, 180, 18, paused || finished() ? 18 : 36);
		drawButton(g, mouseX, mouseY, 138, 180, 18, 54);
	}

	private void drawDots(GuiGraphicsExtractor g) {
		// La ventana trae puntos de muestra dibujados: se tapan con un trozo liso y se ponen los de verdad.
		blit(g, 102, 142, 20, 142, 50, 6);
		int count = scene.steps().size();
		int x = WIDTH / 2 - (count * 8 - 3) / 2;
		for (int i = 0; i < count; i++) {
			blit(g, x + i * 8, 143, i <= step ? 96 : 90, 204, 5, 5);
		}
	}

	private void drawButton(GuiGraphicsExtractor g, int mouseX, int mouseY, int x, int y, int size, int u) {
		blit(g, x, y, u, over(mouseX, mouseY, x, y, size, size) ? 222 : 204, size, size);
	}

	private void blit(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
		g.blit(RenderPipelines.GUI_TEXTURED, WINDOW, left + x, top + y, u, v, w, h, SHEET, SHEET);
	}

	private boolean over(double mouseX, double mouseY, int x, int y, int w, int h) {
		return mouseX >= left + x && mouseX < left + x + w && mouseY >= top + y && mouseY < top + y + h;
	}

	private void click() {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
	}

	private void previous() {
		show(Math.max(0, step - 1));
		click();
	}

	private void next() {
		if (step < scene.steps().size() - 1) {
			show(step + 1);
			click();
		}
	}

	private void playPause() {
		if (finished()) {
			paused = false;
			show(0);
		} else {
			paused = !paused;
		}
		click();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double x = event.x(), y = event.y();
		if (over(x, y, 232, 3, 12, 12)) {
			click();
			onClose();
		} else if (over(x, y, 92, 180, 18, 18)) {
			previous();
		} else if (over(x, y, 115, 180, 18, 18)) {
			playPause();
		} else if (over(x, y, 138, 180, 18, 18)) {
			next();
		} else if (over(x, y, VIEW_X, VIEW_Y, VIEW_W, VIEW_H)) {
			dragging = true;
		} else {
			return super.mouseClicked(event, doubleClick);
		}
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (!dragging) {
			return super.mouseDragged(event, dx, dy);
		}
		yaw += (float) dx * 0.012f;
		pitch = Math.clamp(pitch + (float) dy * 0.008f, 0.05f, 1.45f);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_LEFT) {
			previous();
		} else if (event.key() == InputConstants.KEY_RIGHT) {
			next();
		} else if (event.key() == InputConstants.KEY_SPACE) {
			playPause();
		} else if (GuideKeys.matches(event) || minecraft.options.keyInventory.matches(event)) {
			onClose();
		} else {
			return super.keyPressed(event);
		}
		return true;
	}

	/** Para las pruebas: saltar a un paso y verlo ya asentado, parado a media animación. */
	public void jumpTo(int target) {
		jumpTo(target, 22f);
	}

	/** Lo mismo, a {@code age} ticks de haber empezado. */
	public void jumpTo(int target, float age) {
		show(target);
		since[target] = clock - 100f;
		Arrays.fill(from, 0f);
		motion = age;
		paused = true;
	}
}

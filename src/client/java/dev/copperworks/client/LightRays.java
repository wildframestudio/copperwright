package dev.copperworks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.copperworks.CopperWorks;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;

/** Rayos de luz rectos (paralelos a un eje): marcan la zona de la cantera. */
final class LightRays {
	private static final Identifier WHITE = CopperWorks.id("textures/misc/light_ray.png");
	private static final float CORE = 1f / 32f, GLOW = 3f / 32f;

	private LightRays() {
	}

	/** El contorno del rectángulo que pasa por esos dos puntos opuestos, a la altura {@code y}, con un rayo vertical en cada esquina. */
	static void rectangle(PoseStack pose, SubmitNodeCollector collector, float x0, float y, float z0, float x1, float z1, float pulse) {
		int core = 0xE0FFC060;
		int glow = (int) (60 + 30 * Math.sin(pulse)) << 24 | 0xFF8A20;
		collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(WHITE), (matrix, buffer) -> {
			for (int layer = 0; layer < 2; layer++) {
				float r = layer == 0 ? CORE : GLOW;
				int color = layer == 0 ? core : glow;
				box(matrix, buffer, x0 - r, y - r, z0 - r, x1 + r, y + r, z0 + r, color);
				box(matrix, buffer, x0 - r, y - r, z1 - r, x1 + r, y + r, z1 + r, color);
				box(matrix, buffer, x0 - r, y - r, z0 + r, x0 + r, y + r, z1 - r, color);
				box(matrix, buffer, x1 - r, y - r, z0 + r, x1 + r, y + r, z1 - r, color);
				for (float x : new float[] { x0, x1 }) {
					for (float z : new float[] { z0, z1 }) {
						box(matrix, buffer, x - r, y + r, z - r, x + r, y + 2f, z + r, color);
					}
				}
			}
		});
	}

	private static void box(PoseStack.Pose matrix, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, int color) {
		quad(matrix, buffer, color, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
		quad(matrix, buffer, color, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
		quad(matrix, buffer, color, 0, 0, -1, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
		quad(matrix, buffer, color, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
		quad(matrix, buffer, color, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
		quad(matrix, buffer, color, 1, 0, 0, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
	}

	private static void quad(PoseStack.Pose matrix, VertexConsumer buffer, int color, float nx, float ny, float nz, float... v) {
		for (int i = 0; i < 4; i++) {
			buffer.addVertex(matrix, v[i * 3], v[i * 3 + 1], v[i * 3 + 2]).setColor(color).setUv(i == 1 || i == 2 ? 1f : 0f, i >= 2 ? 1f : 0f)
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(matrix, nx, ny, nz);
		}
	}
}

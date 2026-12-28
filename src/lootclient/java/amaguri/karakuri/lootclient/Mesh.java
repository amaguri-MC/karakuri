package amaguri.karakuri.lootclient;

import amaguri.karakuri.Karakuri;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** 色つきの四角形の集まりを描く。 */
final class Mesh {
	/** v は4頂点の xyz（表から見て反時計回り）。 */
	record Quad(int color, float[] v) {}

	private static final Identifier WHITE = Karakuri.id("textures/entity/loot_white.png");

	private Mesh() {}

	static Quad q(int color, float... v) {
		return new Quad(color, v);
	}

	static void submit(SubmitNodeCollector out, PoseStack poseStack, Quad[] quads, int light) {
		out.submitCustomGeometry(poseStack, RenderTypes.entityCutout(WHITE), (pose, vc) -> {
			for (Quad q : quads) {
				float[] v = q.v();
				float ax = v[6] - v[0], ay = v[7] - v[1], az = v[8] - v[2];
				float bx = v[9] - v[3], by = v[10] - v[4], bz = v[11] - v[5];
				float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
				float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
				if (len < 1.0e-9f) continue;
				for (int i = 0; i < 12; i += 3) {
					vc.addVertex(pose, v[i], v[i + 1], v[i + 2]).setColor(q.color()).setUv(0.5f, 0.5f)
						.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx / len, ny / len, nz / len);
				}
			}
		});
	}
}

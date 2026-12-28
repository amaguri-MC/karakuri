package amaguri.karakuri.bossclient;

import amaguri.karakuri.Karakuri;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;

/** 骨組みの面を頂点にする。 */
final class Solid {
	private static final Identifier WHITE = Karakuri.id("textures/entity/loot_white.png");

	/** 光る面の色と明るさを決める。 */
	interface Glow {
		int color(int part, int index, int color);
	}

	private Solid() {}

	static RenderType type() {
		return RenderTypes.entityCutout(WHITE);
	}

	/** m は 3x4（行優先）。flash は白へ寄せる割合。 */
	static void part(PoseStack.Pose pose, VertexConsumer vc, List<Rig.Quad> quads, int part, float[] m, int light, float flash, Glow glow) {
		float[] v = new float[12];
		for (int n = 0; n < quads.size(); n++) {
			Rig.Quad q = quads.get(n);
			float[] s = q.v();
			for (int i = 0; i < 12; i += 3) {
				v[i] = m[0] * s[i] + m[1] * s[i + 1] + m[2] * s[i + 2] + m[3];
				v[i + 1] = m[4] * s[i] + m[5] * s[i + 1] + m[6] * s[i + 2] + m[7];
				v[i + 2] = m[8] * s[i] + m[9] * s[i + 1] + m[10] * s[i + 2] + m[11];
			}
			float ax = v[6] - v[0], ay = v[7] - v[1], az = v[8] - v[2], bx = v[9] - v[3], by = v[10] - v[4], bz = v[11] - v[5];
			float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
			float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
			if (len < 1.0e-9f) continue;
			int color = q.glow() && glow != null ? glow.color(part, n, q.color()) : q.color();
			// 暗くした明かりは、ふつうの面として塗る
			boolean lit = q.glow() && (glow == null || color >>> 24 == 255);
			color = white(color | 0xFF000000, flash);
			for (int i = 0; i < 12; i += 3) {
				vc.addVertex(pose, v[i], v[i + 1], v[i + 2]).setColor(color).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY)
					.setLight(lit ? LightCoordsUtil.FULL_BRIGHT : light).setNormal(pose, nx / len, ny / len, nz / len);
			}
		}
	}

	private static int white(int c, float k) {
		if (k <= 0) return c;
		int out = 0xFF000000;
		for (int s = 0; s <= 16; s += 8) {
			int v = c >> s & 255;
			out |= (int) (v + (255 - v) * k) << s;
		}
		return out;
	}
}

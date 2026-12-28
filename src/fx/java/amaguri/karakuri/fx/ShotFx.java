package amaguri.karakuri.fx;

import amaguri.karakuri.Weapon;
import amaguri.karakuri.weapon.ShotPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** 撃った・振った知らせから、武器ごとの軌跡を作る。 */
final class ShotFx {
	private ShotFx() {}

	private static int color(Weapon w) {
		return switch (w) {
			case SAMIDARE -> 0xFFD070;
			case ENRAI -> 0x90D8FF;
			case TAIRIN -> 0xFF8050;
			case TOORIAME -> 0xB8C8E0;
			case HAYAUCHI -> 0xFFE8A0;
			case MAWARI -> 0xF0B040;
			case NEMURI -> 0x80C080;
			case YOBISUZU -> 0xFFD840;
			case KURONEKO -> 0xC0A0FF;
			case TACHIKIRI -> 0xFF7060;
			case FURIKO -> 0xFFC850;
			case KAZEKIRI -> 0x90FFD8;
			case RYUTO -> 0x7CC8F4;
			case KENKA -> 0xFFB040;
			case KUMODE -> 0xD8C0FF;
			case SOMATO -> 0xFFC860;
			case ORIZURU -> 0xFFF0D8;
			case ICHIBAN -> 0xFFC040;
			case HINOKO -> 0xFF8A30;
			case FUKUWA -> 0xF4DC98;
			case UCHIDE -> 0xFFD060;
			case JUSSHAKU -> 0xE8D098;
			case HITOFUDE -> 0x8078C0;
			case MAKUHIKI -> 0xFF9070;
		};
	}

	static void accept(ShotPayload s) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || s.weapon() < 0 || s.weapon() >= Weapon.values().length) return;
		Weapon w = Weapon.values()[s.weapon()];
		boolean own = s.entity() == mc.player.getId();
		int color = color(w);
		if (StrikeFx.accept(s, w, own, color)) return;
		switch (s.kind()) {
			case ShotPayload.TRACER -> tracer(s, w, own, color);
			case ShotPayload.BLAST -> {
				Effects.flash(s.to(), 2.6f, color, 220);
				Effects.sparks(s.to(), 40, 0.55, 0xFFC060);
				Effects.chips(s.to(), 18, 0x6A5848);
				double d = mc.player.position().distanceTo(s.to());
				if (d < 12) Shake.add((float) (2.4 * (1 - d / 12)));
			}
			case ShotPayload.TAKEDOWN -> takedown(s, w, color);
			default -> swing(s, w, own, color);
		}
	}

	private static void tracer(ShotPayload s, Weapon w, boolean own, int color) {
		float width = switch (w) {
			case ENRAI -> 0.09f;
			case TOORIAME -> 0.018f;
			case NEMURI -> 0.012f;
			case MAWARI -> 0.07f;
			case KUMODE -> 0.045f;
			case FUKUWA -> 0.02f;
			default -> 0.03f;
		};
		Effects.streak(s.from(), s.to(), width, color, w == Weapon.ENRAI || w == Weapon.KUMODE ? 260 : w == Weapon.MAWARI ? 220 : 130);
		if (w != Weapon.NEMURI && w != Weapon.YOBISUZU && w != Weapon.MAWARI) {
			Effects.flash(s.from(), w == Weapon.ENRAI || w == Weapon.TAIRIN ? 0.42f : 0.2f, color, 60);
			if (own) Shake.add(switch (w) {
				case ENRAI -> 1.6f;
				case TAIRIN -> 1.1f;
				case TOORIAME -> 0.8f;
				case HAYAUCHI -> 0.35f;
				case KUMODE -> 0.5f;
				default -> 0.15f;
			});
		}
		if (s.arg() == 1) {
			// 壁に当たった: 火花と破片
			Vec3 at = s.to().add(s.from().subtract(s.to()).normalize().scale(0.05));
			Effects.sparks(at, w == Weapon.TOORIAME ? 3 : 8, 0.22, 0xFFD890);
			Effects.chips(at, w == Weapon.TOORIAME ? 1 : 4, 0x8A7460);
		} else if (s.arg() == 2) {
			Effects.sparks(s.to(), w == Weapon.TOORIAME ? 3 : 10, 0.28, color);
		}
	}

	/** 不意打ち。from は人形の胸、to は怪盗から人形への向き。arg は 0=触れた 1=止め。 */
	private static void takedown(ShotPayload s, Weapon w, int color) {
		Vec3 at = s.from(), front = s.to().multiply(1, 0, 1);
		front = front.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : front.normalize();
		Vec3 right = new Vec3(-front.z, 0, front.x), back = at.subtract(front.scale(0.35));
		boolean end = s.arg() == 1;
		switch (w) {
			case TACHIKIRI -> {
				// 頭の上の糸が切れて、切れ端が落ちる
				Vec3 top = at.add(0, 1.15, 0);
				if (end) break;
				Effects.flash(top, 0.4f, 0xFFFFFF, 90);
				for (int i = -1; i <= 1; i++) {
					Vec3 cut = top.add(right.scale(i * 0.35));
					Effects.streak(cut.add(0, 0.9, 0), cut.add(right.scale(i * 0.25)).add(0, 1.9, 0), 0.012f, 0xFFE6B4, 260);
					Effects.streak(cut, cut.add(right.scale(i * 0.2)).add(0, -0.9, 0), 0.012f, 0xFFE6B4, 420);
				}
				Effects.streak(top.subtract(right.scale(0.9)), top.add(right.scale(0.9)), 0.035f, color, 130);
			}
			case FURIKO -> {
				// 鎖の輪が締まる・ほどける
				ring(at, end ? 1.5 : 0.55, end ? 0.03f : 0.05f, color, end ? 260 : 380);
				if (!end) ring(at.add(0, 0.25, 0), 0.5, 0.04f, color, 420);
			}
			case KAZEKIRI -> {
				Vec3 floor = at.add(0, -0.75, 0);
				if (end) ring(floor, 1.6, 0.05f, color, 300);
				else for (int i = 0; i < 8; i++) {
					double a = Math.PI * 2 * i / 8;
					Vec3 foot = floor.add(right.scale(Math.cos(a) * 0.55)).add(front.scale(Math.sin(a) * 0.55));
					Effects.streak(foot, foot.add(0, 1.7 + 0.3 * (i % 3), 0), 0.02f, color, 300 + 40 * (i % 3));
				}
			}
			default -> {
				// 背の穴から火花。抜けた時はぜんまいの帯が四方へ跳ねる
				Effects.flash(back, end ? 0.3f : 0.22f, color, 110);
				if (end) for (int i = 0; i < 7; i++) {
					double a = Math.PI * 2 * i / 7 + 0.3;
					Vec3 go = right.scale(Math.cos(a)).add(0, Math.sin(a), 0).subtract(front.scale(0.6));
					Effects.streak(back, back.add(go.scale(0.7 + 0.15 * (i % 3))), 0.022f, 0xFFC860, 240);
				}
			}
		}
		if (!end) Effects.sparks(w == Weapon.TACHIKIRI ? at.add(0, 1.15, 0) : back, 7, 0.16, color);
	}

	/** 水平の輪。 */
	private static void ring(Vec3 at, double radius, float width, int color, int life) {
		int n = 10;
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
			Effects.streak(at.add(Math.cos(a) * radius, 0, Math.sin(a) * radius), at.add(Math.cos(b) * radius, 0, Math.sin(b) * radius), width, color, life);
		}
	}

	/** 斬撃の帯。from は足元、to は向き。 */
	private static void swing(ShotPayload s, Weapon w, boolean own, int color) {
		Vec3 aim = s.to();
		Vec3 front = aim.multiply(1, 0, 1);
		front = front.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : front.normalize();
		Vec3 right = new Vec3(-front.z, 0, front.x);
		Vec3 up = new Vec3(0, 1, 0);
		double reach = w.range * s.reach();
		int id = s.entity();
		double half = Math.toRadians(70);
		switch (s.kind()) {
			case ShotPayload.HEAVY -> {
				Effects.arc(id, 1.1, front, right.scale(0.94).add(up.scale(0.34)), reach * 0.35, reach + 0.8,
					-Math.PI, Math.PI * 0.7, color, 160, 320);
				Effects.arc(id, 1.0, front, right, reach * 0.6, reach + 0.6, -Math.PI, Math.PI * 0.7, 0xFFFFFF, 160, 240);
				if (own) Shake.add(1.8f);
			}
			case ShotPayload.AIR -> {
				Effects.arc(id, 0.7, front, right, reach * 0.4, reach + 0.6, -Math.PI, Math.PI, color, 110, 280);
				Effects.arc(id, 0.15, front, right, reach * 0.8, reach + 1.4, 0, Math.PI * 2, 0xC8B8A0, 180, 340);
				if (own) Shake.add(1.4f);
			}
			case ShotPayload.SLIDE -> Effects.arc(id, 0.45, front, right, reach * 0.35, reach + 0.5, -half * 1.3, half * 1.3, color, 120, 260);
			default -> {
				// 1段目は右から左、2段目は左から右へ斜め、3段目は振り下ろし
				if (w == Weapon.FURIKO) {
					Effects.arc(id, 1.0, front, s.stage() == 2 ? right.scale(-1) : right, reach * 0.7, reach,
						-Math.PI, Math.PI, color, 160, 300);
				} else if (s.stage() >= 3) {
					Effects.arc(id, 1.1, front, up, reach * 0.35, reach + 0.3, Math.toRadians(110), Math.toRadians(-50), color, 90, 280);
				} else {
					double side = s.stage() == 2 ? -1 : 1;
					Vec3 v = right.scale(0.92).add(up.scale(0.39 * side));
					Effects.arc(id, 1.05, front, v.normalize(), reach * 0.4, reach, half * side, -half * side, color, 80, 220);
				}
				if (own) Shake.add(s.stage() >= 3 ? 0.7f : 0.2f);
			}
		}
	}
}

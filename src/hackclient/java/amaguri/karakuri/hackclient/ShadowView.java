package amaguri.karakuri.hackclient;

import amaguri.karakuri.hack.ShadowBoard;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.BitSet;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;

/** 影の鍵穴。左が灯りの当たる鍵穴、右が3枚の板の操作。 */
final class ShadowView implements HackView {
	private static final int CELL = 13;
	private static final int N = ShadowBoard.SIZE;
	private static final int GX = 12;
	private static final int GY = 43;
	private static final int[] COLORS = {0x2F9E8A, 0xC8502F, 0x5560C8};
	private static final String[] NAMES = {"一の板", "二の板", "三の板"};
	private static final int LIST_X = 164;
	private static final int BUTTON_Y = 124;

	private final HackScreen screen;
	private final ShadowBoard board;
	private final float[] turn = new float[3];
	private final float[] turnTo = new float[3];
	private final float[] slide = new float[3];
	private int selected;
	private int matched;

	ShadowView(HackScreen screen, ShadowBoard board) {
		this.screen = screen;
		this.board = board;
		for (int p = 0; p < 3; p++) {
			turn[p] = turnTo[p] = (float) (board.rotation(p) * Math.PI / 2);
			slide[p] = board.shift(p);
		}
		selected = board.pinned == 0 ? 1 : 0;
		matched = score();
	}

	@Override
	public String help(int line) {
		return line == 0 ? "3枚の板を回し、ずらして、影を金枠の鍵の形に重ねよう。" : "全部の枠が埋まり、赤い×（はみ出し）が消えれば開く。";
	}

	@Override
	public String controls() {
		return "W/S 板　A/D ずらす　Space 回す（R 逆回し）";
	}

	/** 合っているマス − はみ出し。 */
	private int score() {
		BitSet s = board.shadow();
		int v = 0;
		for (int i = s.nextSetBit(0); i >= 0; i = s.nextSetBit(i + 1)) v += board.isTarget(i) ? 1 : -1;
		return v;
	}

	private void act(int op) {
		if (selected == board.pinned) {
			Paint.sound(SoundEvents.VILLAGER_NO, 1.2f);
			return;
		}
		if (!screen.move(selected * 4 + op)) return;
		if (op == 0) turnTo[selected] += (float) (Math.PI / 2);
		if (op == 1) turnTo[selected] -= (float) (Math.PI / 2);
		Paint.sound(op < 2 ? SoundEvents.SPYGLASS_USE : SoundEvents.IRON_PLACE, op < 2 ? 1.3f : 1.5f);
		int now = score();
		if (now > matched) {
			Paint.sound(SoundEvents.NOTE_BLOCK_CHIME, 0.7f + Math.max(0, now) / (float) board.targetCount());
			// ある程度まとめて重なった時だけ揺らす
			if (now - matched >= 3) screen.shake();
		}
		matched = now;
	}

	private void select(int p) {
		if (p == selected) return;
		selected = p;
		Paint.sound(SoundEvents.LEVER_CLICK, 1.4f + p * 0.2f);
	}

	@Override
	public void click(double x, double y, int button) {
		if (x >= LIST_X && x < LIST_X + 132) {
			for (int p = 0; p < 3; p++) if (y >= 45 + p * 25 && y < 45 + p * 25 + 23) select(p);
			if (y >= BUTTON_Y && y < BUTTON_Y + 28) {
				int i = (int) (x - LIST_X) / 33;
				// 並びは 左回し・右回し・左へ・右へ
				if (i >= 0 && i < 4 && x - LIST_X - i * 33 < 31) act(i == 0 ? 1 : i == 1 ? 0 : i);
			}
			return;
		}
		int cx = (int) Math.floor((x - GX) / CELL), cy = (int) Math.floor((y - GY) / CELL);
		if (cx < 0 || cy < 0 || cx >= N || cy >= N) return;
		// 盤の上のクリック: その場所の板を選ぶ。右クリックは選んでいる板を回す
		if (button == 1) {
			act(0);
			return;
		}
		for (int k = 1; k <= 3; k++) {
			int p = (selected + k) % 3;
			if (covers(p, cy * N + cx)) {
				select(p);
				return;
			}
		}
	}

	private boolean covers(int plate, int cell) {
		for (int c : board.cells(plate)) {
			int x = c % N, y = c / N;
			for (int i = 0; i < board.rotation(plate); i++) {
				int nx = N - 1 - y;
				y = x;
				x = nx;
			}
			if (y * N + x + board.shift(plate) == cell) return true;
		}
		return false;
	}

	@Override
	public void scroll(boolean up) {
		act(up ? 1 : 0);
	}

	@Override
	public boolean key(int key) {
		if (key == InputConstants.KEY_W || key == InputConstants.KEY_UP) select((selected + 2) % 3);
		else if (key == InputConstants.KEY_S || key == InputConstants.KEY_DOWN) select((selected + 1) % 3);
		else if (key == InputConstants.KEY_A || key == InputConstants.KEY_LEFT) act(2);
		else if (key == InputConstants.KEY_D || key == InputConstants.KEY_RIGHT) act(3);
		else if (key == InputConstants.KEY_SPACE) act(0);
		else if (key == InputConstants.KEY_R) act(1);
		else return false;
		return true;
	}

	@Override
	public void draw(GuiGraphicsExtractor g, double mx, double my, float dt, long now) {
		float k = 1 - (float) Math.exp(-dt * 18);
		for (int p = 0; p < 3; p++) {
			turn[p] += (turnTo[p] - turn[p]) * k;
			slide[p] += (board.shift(p) - slide[p]) * k;
		}
		int size = N * CELL;
		Paint.plate(g, GX - 4, GY - 3, size + 8, size + 6, 0xFFEBD9AC);
		// 灯り
		for (int r = 66; r > 20; r -= 14) Paint.disc(g, GX + size / 2, GY + size / 2, r, 0x18FFF6D0);
		for (int i = 0; i < N * N; i++) {
			int x = GX + i % N * CELL, y = GY + i / N * CELL;
			if (board.isTarget(i)) {
				g.fill(x, y, x + CELL, y + CELL, 0x40906818);
				g.outline(x, y, CELL, CELL, 0xFF8A6414);
			} else {
				g.fill(x + CELL / 2, y + CELL / 2, x + CELL / 2 + 1, y + CELL / 2 + 1, 0x60604820);
			}
		}

		float centre = N * CELL / 2f;
		for (int p = 0; p < 3; p++) {
			g.pose().pushMatrix();
			g.pose().translate(GX + centre + slide[p] * CELL, GY + centre);
			g.pose().rotate(turn[p]);
			g.pose().translate(-centre, -centre);
			for (int c : board.cells(p)) {
				int x = c % N * CELL, y = c / N * CELL;
				g.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, Paint.alpha(COLORS[p], p == selected ? 0.75 : 0.5));
				if (p == selected) g.outline(x, y, CELL, CELL, Paint.WOOD_DARK);
			}
			g.pose().popMatrix();
		}

		BitSet s = board.shadow();
		int inside = 0, outside = 0;
		for (int i = s.nextSetBit(0); i >= 0; i = s.nextSetBit(i + 1)) {
			int cx = GX + i % N * CELL + CELL / 2, cy = GY + i / N * CELL + CELL / 2;
			if (board.isTarget(i)) {
				inside++;
				g.fill(cx - 2, cy - 1, cx + 3, cy + 2, Paint.WOOD_DARK);
				g.fill(cx - 1, cy - 2, cx + 2, cy + 3, Paint.WOOD_DARK);
				g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFFE070);
			} else {
				outside++;
				for (int d = -3; d <= 3; d++) {
					g.fill(cx + d, cy + d, cx + d + 2, cy + d + 1, 0xFFB01808);
					g.fill(cx + d, cy - d, cx + d + 2, cy - d + 1, 0xFFB01808);
				}
			}
		}

		for (int p = 0; p < 3; p++) {
			int y = 45 + p * 25;
			boolean on = p == selected;
			Paint.plate(g, LIST_X, y, 132, 23, on ? 0xFF4A6A60 : 0xFF24363A);
			g.fill(LIST_X + 7, y + 5, LIST_X + 20, y + 18, Paint.alpha(COLORS[p], 1));
			Paint.text(g, NAMES[p], LIST_X + 26, y + 8, Paint.CREAM);
			if (p == board.pinned) {
				Paint.text(g, "鋲で固定", LIST_X + 82, y + 8, Paint.BRASS_LIGHT);
			} else {
				// ずれの位置
				for (int i = -1; i <= 1; i++) Paint.disc(g, LIST_X + 104 + i * 12, y + 11, board.shift(p) == i ? 4 : 1, Paint.BRASS_LIGHT);
			}
		}

		boolean locked = selected == board.pinned;
		for (int i = 0; i < 4; i++) {
			int x = LIST_X + i * 33;
			boolean hover = !locked && mx >= x && mx < x + 31 && my >= BUTTON_Y && my < BUTTON_Y + 28;
			Paint.plate(g, x, BUTTON_Y, 31, 28, hover ? 0xFF4A6A60 : 0xFF24363A);
			int c = locked ? 0xFF6A6458 : Paint.CREAM;
			if (i < 2) Paint.turnArrow(g, x + 15, BUTTON_Y + 14, 7, i == 1, c);
			else arrow(g, x + 15, BUTTON_Y + 14, i == 2 ? -1 : 1, c);
		}

		String count = "影 " + inside + "/" + board.targetCount();
		Paint.text(g, count, LIST_X + 2, 159, Paint.CREAM);
		String over = "はみ出し " + outside;
		Paint.text(g, over, LIST_X + 130 - Paint.width(over), 159, outside > 0 ? Paint.RED : Paint.GREEN);
		g.fill(LIST_X, 171, LIST_X + 132, 179, Paint.WOOD_DARK);
		g.fill(LIST_X + 1, 172, LIST_X + 1 + 130 * inside / Math.max(1, board.targetCount()), 178, outside > 0 ? Paint.BRASS : Paint.GREEN);
	}

	private static void arrow(GuiGraphicsExtractor g, int cx, int cy, int dir, int color) {
		g.fill(cx - 7, cy - 1, cx + 7, cy + 2, color);
		for (int i = 0; i < 6; i++) g.fill(cx + dir * (8 - i), cy - i, cx + dir * (8 - i) + 1, cy + i + 1, color);
	}
}

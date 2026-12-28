package amaguri.karakuri.hackclient;

import amaguri.karakuri.hack.GearBoard;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;

/** 歯車列。左のぜんまいから軸の歯車箱を通して右の錠へ。下の替えの箱と入れ替える。 */
final class GearView implements HackView {
	private static final int BOX_W = 38;
	private static final int BOX_H = 42;
	private static final int SOCKET_Y = 80;
	private static final int TRAY_Y = 145;
	private static final int AXIS = SOCKET_Y + BOX_H / 2;

	private final HackScreen screen;
	private final GearBoard board;
	/** 各区間の軸の回転角。 */
	private final float[] angle = new float[6];
	/** 入れ替えた箱が飛んでくる動き。[段][列]{dx,dy} */
	private final float[][][] fly = new float[2][4][2];
	private int row;
	private int col;
	private int heldRow = -1;
	private int heldCol;
	/** 最後に入れ替えてからの秒数と、ヒントの手（-1 は未計算）。 */
	private float idle;
	private int hintMove = -1;
	private boolean finalOk;
	private boolean midOk;

	GearView(HackScreen screen, GearBoard board) {
		this.screen = screen;
		this.board = board;
		finalOk = finalOk();
		midOk = midOk();
	}

	@Override
	public String help(int line) {
		if (line == 0) return "上の箱の数字を全部掛けて、目標と同じ速さ・向きにしよう。";
		return board.mid < 0 ? "上と下の箱を入れ替える。「逆」が奇数個なら逆回り。赤は回しすぎ。"
			: "中の留め金も同時に合わせる。「逆」が奇数個なら逆回り。赤は回しすぎ。";
	}

	@Override
	public String controls() {
		return "クリック・ドラッグで交換　WASDで移動 Spaceで決定";
	}

	private int socketX(int i) {
		int n = board.sockets;
		int gap = (222 - n * BOX_W) / (n + 1);
		int used = n * BOX_W + (n - 1) * gap;
		return 40 + (222 - used) / 2 + i * (BOX_W + gap);
	}

	private int trayX(int i) {
		int n = board.spares;
		return 152 - (n * (BOX_W + 10) - 10) / 2 + i * (BOX_W + 10);
	}

	private int count(int r) {
		return r == 0 ? board.sockets : board.spares;
	}

	private int x(int r, int c) {
		return r == 0 ? socketX(c) : trayX(c);
	}

	private static int y(int r) {
		return r == 0 ? SOCKET_Y : TRAY_Y;
	}

	/** 座標の下の箱。{段, 列} か null。 */
	private int[] at(double px, double py) {
		for (int r = 0; r < 2; r++) {
			for (int c = 0; c < count(r); c++) {
				if (px >= x(r, c) && px < x(r, c) + BOX_W && py >= y(r) && py < y(r) + BOX_H) return new int[] {r, c};
			}
		}
		return null;
	}

	/** 1つ目を持ち上げ、反対の段を選んだら入れ替える。 */
	private void pick(int r, int c) {
		row = r;
		col = c;
		if (heldRow < 0 || heldRow == r) {
			if (heldRow == r && heldCol == c) {
				heldRow = -1;
			} else {
				heldRow = r;
				heldCol = c;
				Paint.sound(SoundEvents.LEVER_CLICK, 1.6f);
			}
			return;
		}
		int socket = r == 0 ? c : heldCol;
		int spare = r == 1 ? c : heldCol;
		heldRow = -1;
		if (!screen.move(socket * board.spares + spare)) return;
		idle = 0;
		hintMove = -1;
		row = 0;
		col = socket;
		fly[0][socket][0] = trayX(spare) - socketX(socket);
		fly[0][socket][1] = TRAY_Y - SOCKET_Y;
		fly[1][spare][0] = socketX(socket) - trayX(spare);
		fly[1][spare][1] = SOCKET_Y - TRAY_Y;
		Paint.sound(SoundEvents.IRON_PLACE, 1.3f);
		boolean f = finalOk(), m = midOk();
		if (f && !finalOk || m && !midOk) {
			screen.shake();
			Paint.sound(SoundEvents.NOTE_BLOCK_BELL, f && m ? 1.4f : 1.0f);
		}
		finalOk = f;
		midOk = m;
	}

	@Override
	public void click(double px, double py, int button) {
		if (button != 0) {
			heldRow = -1;
			return;
		}
		int[] hit = at(px, py);
		if (hit != null) pick(hit[0], hit[1]);
	}

	@Override
	public void release(double px, double py, int button) {
		int[] hit = at(px, py);
		// ドラッグして反対の段で離した
		if (button == 0 && hit != null && heldRow >= 0 && hit[0] != heldRow) pick(hit[0], hit[1]);
	}

	@Override
	public boolean key(int key) {
		if (key == InputConstants.KEY_A || key == InputConstants.KEY_LEFT) col = Math.floorMod(col - 1, count(row));
		else if (key == InputConstants.KEY_D || key == InputConstants.KEY_RIGHT) col = (col + 1) % count(row);
		else if (key == InputConstants.KEY_W || key == InputConstants.KEY_UP) row = 0;
		else if (key == InputConstants.KEY_S || key == InputConstants.KEY_DOWN) row = 1;
		else if (key == InputConstants.KEY_SPACE || key == InputConstants.KEY_RETURN) {
			pick(row, col);
			// 持ち上げたら、交換先の段へ移る
			if (heldRow >= 0) row = 1 - heldRow;
		} else return false;
		col = Math.min(col, count(row) - 1);
		return true;
	}

	private boolean finalOk() {
		for (int i = 1; i <= board.sockets; i++) if (board.overheatedAt(i)) return false;
		return board.expAfter(board.sockets) == board.targetExp() && board.reverseAfter(board.sockets) == board.targetReverse();
	}

	private boolean midOk() {
		if (board.mid < 0) return true;
		return board.expAfter(board.mid) == board.midExp() && board.reverseAfter(board.mid) == board.midReverse();
	}

	private static String speed(int exp) {
		return exp >= 0 ? "×" + (1 << Math.min(exp, 8)) : "×1/" + (1 << Math.min(-exp, 8));
	}

	@Override
	public void draw(GuiGraphicsExtractor g, double mx, double my, float dt, long now) {
		int n = board.sockets;
		boolean jam = false;
		for (int i = 0; i <= n; i++) {
			jam |= i > 0 && board.overheatedAt(i);
			// 焼き付いた先の軸は止まって震える
			if (!jam) angle[i] += dt * 2.2f * (float) Math.pow(2, board.expAfter(i)) * (board.reverseAfter(i) ? -1 : 1);
		}

		jam = false;
		for (int i = 0; i <= n; i++) {
			jam |= i > 0 && board.overheatedAt(i);
			int from = i == 0 ? 34 : socketX(i - 1) + BOX_W;
			int to = i == n ? 262 : socketX(i);
			rod(g, from, to, angle[i], jam);
			// 軸の今の速さと向き
			int cx = (from + to) / 2;
			Paint.gear(g, cx, 54, 6, angle[i], jam ? Paint.RED : Paint.STEEL);
			Paint.centered(g, speed(board.expAfter(i)), cx, 65, 30, jam ? Paint.RED : Paint.CREAM);
		}

		// ぜんまい
		Paint.plate(g, 10, AXIS - 22, 26, 44, Paint.WOOD_DARK);
		Paint.gear(g, 23, AXIS, 10, angle[0], Paint.COPPER);
		Paint.centered(g, "ぜんまい", 24, AXIS + 26, 36, Paint.BRASS_LIGHT);
		Paint.turnArrow(g, 23, AXIS - 32, 5, true, Paint.BRASS_LIGHT);

		// 右の錠と目標
		boolean f = finalOk();
		Paint.plate(g, 262, AXIS - 22, 32, 44, f ? 0xFF2C5A38 : Paint.WOOD_DARK);
		Paint.gear(g, 278, AXIS, 11, angle[n], f ? Paint.BRASS_LIGHT : Paint.BRASS);
		target(g, 276, 123, board.targetExp(), board.targetReverse(), f);
		Paint.centered(g, "目標", 276, 149, 30, Paint.BRASS_LIGHT);
		// 今の値を目標のすぐ下に並べる
		int e = board.expAfter(n);
		boolean rv = board.reverseAfter(n);
		Paint.centered(g, "今", 276, 162, 30, Paint.BRASS_LIGHT);
		Paint.centered(g, speed(e), 276, 172, 32, e == board.targetExp() ? Paint.GREEN : Paint.CREAM);
		Paint.centered(g, rv ? "逆" : "順", 276, 182, 32, rv == board.targetReverse() ? Paint.GREEN : Paint.CREAM);
		hint(g, dt);
		Paint.centered(g, "錠", 278, AXIS - 33, 30, Paint.BRASS_LIGHT);

		if (board.mid >= 0) {
			int cx = (socketX(board.mid - 1) + BOX_W + socketX(board.mid)) / 2;
			boolean ok = midOk();
			g.fill(cx - 1, AXIS + 4, cx + 1, 124, ok ? Paint.GREEN : Paint.BRASS_DARK);
			target(g, cx, 123, board.midExp(), board.midReverse(), ok);
		}

		for (int r = 0; r < 2; r++) {
			for (int c = 0; c < count(r); c++) {
				float[] f2 = fly[r][c];
				float k = (float) Math.exp(-dt * 16);
				f2[0] *= k;
				f2[1] *= k;
			}
		}
		Paint.text(g, "替え箱", 12, TRAY_Y + 17, Paint.BRASS_LIGHT);
		for (int r = 1; r >= 0; r--) {
			for (int c = 0; c < count(r); c++) {
				int bx = x(r, c), by = y(r);
				boolean held = heldRow == r && heldCol == c;
				boolean hover = mx >= bx && mx < bx + BOX_W && my >= by && my < by + BOX_H;
				int lift = held ? 3 : 0;
				float spin = r == 0 ? angle[c + 1] : 0;
				int box = r == 0 ? board.socket(c) : board.spare(c);
				g.pose().pushMatrix();
				g.pose().translate(fly[r][c][0], fly[r][c][1] - lift);
				cassette(g, bx, by, box, spin, held ? 0xFF4A6A60 : hover ? 0xFF35484A : 0xFF24363A);
				g.pose().popMatrix();
				if (held) g.outline(bx - 2, by - 2 - lift, BOX_W + 4, BOX_H + 4, Paint.GREEN);
				if (row == r && col == c) {
					g.fill(bx + 8, by + BOX_H + 1, bx + BOX_W - 8, by + BOX_H + 3, Paint.CREAM);
				}
			}
		}
	}

	/** しばらく手が止まったら、次に入れ替える2つの箱を光らせる。 */
	private void hint(GuiGraphicsExtractor g, float dt) {
		idle += dt;
		if (idle < 9 || heldRow >= 0 || board.solved()) return;
		if (hintMove < 0) {
			int[] path = board.solve();
			if (path.length == 0) return;
			hintMove = path[0];
		}
		int a = hintMove / board.spares, b = hintMove % board.spares;
		int glow = ((int) (70 + 60 * Math.sin(idle * 5)) << 24) | 0xFFE080;
		g.fill(socketX(a) - 4, SOCKET_Y - 4, socketX(a) + BOX_W + 4, SOCKET_Y + BOX_H + 4, glow);
		g.fill(trayX(b) - 4, TRAY_Y - 4, trayX(b) + BOX_W + 4, TRAY_Y + BOX_H + 4, glow);
	}

	/** 回る軸。縞の流れる向きが回る向き。 */
	private static void rod(GuiGraphicsExtractor g, int from, int to, float angle, boolean hot) {
		g.fill(from, AXIS - 4, to, AXIS + 4, Paint.WOOD_DARK);
		g.fill(from, AXIS - 3, to, AXIS + 3, hot ? 0xFF9A3A28 : Paint.STEEL);
		int shift = Math.floorMod((int) (angle * 4), 6);
		for (int s = -3 + shift; s < 3; s += 6) g.fill(from, AXIS + s, to, AXIS + s + 1, 0xC0243030);
		g.fill(from, AXIS - 3, to, AXIS - 2, 0x60FFFFFF);
	}

	/** 目標の札。速さと向き、合えば緑の地。 */
	private static void target(GuiGraphicsExtractor g, int cx, int y, int exp, boolean reverse, boolean ok) {
		Paint.plate(g, cx - 18, y, 36, 24, ok ? 0xFF2C5A38 : 0xFF5A3A20);
		Paint.centered(g, speed(exp), cx, y + 3, 32, ok ? Paint.GREEN : Paint.CREAM);
		Paint.centered(g, reverse ? "逆" : "順", cx, y + 13, 32, ok ? Paint.GREEN : reverse ? Paint.COPPER : Paint.BRASS_LIGHT);
	}

	/** 歯車箱。大きい歯車ほど速くする。2つ並びは向きそのまま、1つは反転。 */
	private static void cassette(GuiGraphicsExtractor g, int x, int y, int box, float spin, int inside) {
		int e = GearBoard.exp(box);
		boolean rev = GearBoard.reverses(box);
		Paint.plate(g, x, y, BOX_W, BOX_H, inside);
		int cx = x + BOX_W / 2, cy = y + 16;
		if (rev) {
			Paint.gear(g, cx, cy, 7 + e * 3, spin, Paint.COPPER);
		} else {
			int a = 6 + e * 2, b = 6 - e * 2;
			int start = cx - (a + b + 1);
			Paint.gear(g, start + a, cy, a, spin, Paint.BRASS);
			Paint.gear(g, start + a * 2 + b + 2, cy, b, -spin * a / b, Paint.BRASS_DARK);
		}
		String s = speed(e) + (rev ? "逆" : "順");
		Paint.centered(g, s, cx, y + 30, BOX_W - 4, rev ? 0xFFFFB090 : Paint.CREAM);
	}
}

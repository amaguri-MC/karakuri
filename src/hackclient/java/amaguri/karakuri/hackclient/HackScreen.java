package amaguri.karakuri.hackclient;

import amaguri.karakuri.Alert;
import amaguri.karakuri.client.ClientState;
import amaguri.karakuri.hack.GearBoard;
import amaguri.karakuri.hack.HackBoard;
import amaguri.karakuri.hack.ShadowBoard;
import amaguri.karakuri.net.HackMovePayload;
import amaguri.karakuri.net.HackOpenPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * からくり錠の画面の共通部分。304×216の機械を画面の中央に置き、世界は止めない。
 * 周りには警戒度と被弾を出す。成功はサーバーの返事が来てから。
 */
final class HackScreen extends Screen {
	static final int W = 304;
	static final int H = 216;
	/** 手を送る間隔の下限（ミリ秒）。 */
	private static final long THROTTLE = 80;

	private final HackOpenPayload data;
	private final HackBoard board;
	private final HackView view;
	private final long openedAt = System.currentTimeMillis();
	private long lastSend;
	private long lastFrame = openedAt;
	private long endedAt;
	private int end;
	private long shakeAt;
	private long hurtAt;
	private float health = -1;
	private float scale = 1;
	private int left, top;

	HackScreen(HackOpenPayload data) {
		super(Component.literal("からくり錠"));
		this.data = data;
		this.board = HackBoard.create(data.seed(), data.level());
		this.view = board.kind() == HackBoard.GEARS ? new GearView(this, (GearBoard) board) : new ShadowView(this, (ShadowBoard) board);
	}

	@Override
	protected void init() {
		scale = Math.max(0.5f, Math.min(1.7f, Math.min((width - 12f) / W, (height - 16f) / H)));
		left = Math.round((width - W * scale) / 2);
		top = Math.round((height - H * scale) / 2);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** 盤を1手動かしてサーバーに送る。通らない手は false。 */
	boolean move(int move) {
		long now = System.currentTimeMillis();
		if (end != 0 || board.solved() || now - lastSend < THROTTLE) return false;
		if (!board.apply(move)) {
			Paint.sound(SoundEvents.VILLAGER_NO, 1.2f);
			return false;
		}
		lastSend = now;
		ClientPlayNetworking.send(new HackMovePayload(data.session(), move));
		return true;
	}

	/** はまった手応え。 */
	void shake() {
		shakeAt = System.currentTimeMillis();
	}

	void finish(int session, int state) {
		if (session != data.session() || end != 0) return;
		end = state;
		endedAt = System.currentTimeMillis();
		if (state == 1) {
			shake();
			Paint.sound(SoundEvents.IRON_DOOR_OPEN, 1.2f);
			Paint.sound(SoundEvents.NOTE_BLOCK_BELL, 1.6f);
		} else {
			Paint.sound(SoundEvents.NOTE_BLOCK_BASS, 0.6f);
			// 中断は襲われた時なので、すぐに手を空ける
			if (state == 3) onClose();
		}
	}

	@Override
	public void removed() {
		if (end == 0 && Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.canSend(HackMovePayload.TYPE)) {
			ClientPlayNetworking.send(new HackMovePayload(data.session(), -1));
		}
		super.removed();
	}

	@Override
	public void tick() {
		if (end != 0 && System.currentTimeMillis() - endedAt > (end == 1 ? 1100 : 800)) onClose();
	}

	private double localX(double x) {
		return (x - left) / scale;
	}

	private double localY(double y) {
		return (y - top) / scale;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (end == 0) view.click(localX(e.x()), localY(e.y()), e.button());
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (end == 0) view.release(localX(e.x()), localY(e.y()), e.button());
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sx, double sy) {
		if (end == 0 && sy != 0) view.scroll(sy > 0);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (end == 0 && view.key(e.key())) return true;
		return super.keyPressed(e);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		// 周りが見えるように薄く
		g.fill(0, 0, width, height, 0x40100A06);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		long now = System.currentTimeMillis();
		float dt = Math.min(0.1f, (now - lastFrame) / 1000f);
		lastFrame = now;
		var player = Minecraft.getInstance().player;
		float hp = player == null ? 20 : player.getHealth() + player.getAbsorptionAmount();
		if (hp < health - 0.01f) hurtAt = now;
		health = hp;

		Alert[] all = Alert.values();
		Alert alert = ClientState.mission.active() ? all[Math.max(0, Math.min(all.length - 1, ClientState.mission.alert()))] : Alert.CALM;
		edges(g, alert, now);

		float shake = Math.max(0, 1 - (now - shakeAt) / 220f);
		float ox = (float) Math.sin(now / 17.0) * 3 * shake;
		float oy = (float) Math.cos(now / 23.0) * 2 * shake;
		float rise = Math.max(0, 1 - (now - openedAt) / 180f);
		g.pose().pushMatrix();
		g.pose().translate(left + ox, top + oy + rise * rise * 30);
		g.pose().scale(scale, scale);
		machine(g, alert, now);
		view.draw(g, localX(mx), localY(my), dt, now);
		Paint.glare(g, 8, 40, W - 16, 150);
		if (end == 1) unlocked(g, now - endedAt);
		else if (end == 2) stopped(g, "時間切れ");
		g.pose().popMatrix();
	}

	private void machine(GuiGraphicsExtractor g, Alert alert, long now) {
		Paint.plate(g, 0, 0, W, H, Paint.WOOD);
		for (int y = 7; y < H - 6; y += 9) g.fill(4, y, W - 4, y + 1, 0x18000000);
		int[][] rivets = {{6, 6}, {W - 7, 6}, {6, H - 7}, {W - 7, H - 7}};
		for (int[] r : rivets) {
			Paint.disc(g, r[0], r[1], 2, Paint.BRASS_DARK);
			g.fill(r[0] - 1, r[1] - 1, r[0], r[1], Paint.BRASS_LIGHT);
		}
		String title = data.title().isEmpty() ? "からくり錠" : data.title();
		Paint.centered(g, title, 50, 7, 76, Paint.BRASS_LIGHT);
		for (int i = 0; i < 3; i++) Paint.disc(g, 98 + i * 9, 11, 3, i < board.level ? Paint.COPPER : Paint.WOOD_DARK);
		String word = "警戒 " + alert.jaName;
		int color = alert == Alert.ALARM ? Paint.RED : alert == Alert.SEARCH ? 0xFFF0B040 : Paint.CREAM;
		Paint.text(g, word, W - 14 - Paint.width(word), 7, color);
		Paint.centered(g, view.help(0), W / 2f, 19, W - 18, Paint.CREAM);
		Paint.centered(g, view.help(1), W / 2f, 29, W - 18, 0xFFCDB98E);
		Paint.plate(g, 5, 39, W - 10, 152, 0xFF1C2A2C);

		Paint.centered(g, view.controls(), W / 2f, 194, W - 20, 0xFFCDB98E);
		// ぜんまい切れまでの時間
		float total = data.limit() * 50f;
		float remain = Math.max(0, total - ((end == 0 ? now : endedAt) - openedAt));
		float part = total <= 0 ? 0 : remain / total;
		int bar = part > 0.35f ? Paint.BRASS_LIGHT : now / 200 % 2 == 0 ? Paint.RED : 0xFFF0B040;
		g.fill(12, 204, W - 40, 211, Paint.WOOD_DARK);
		g.fill(13, 205, 13 + (int) ((W - 54) * part), 210, bar);
		for (int x = 17; x < W - 41; x += 6) g.fill(x, 205, x + 1, 210, 0x60241810);
		Paint.text(g, (int) Math.ceil(remain / 1000f) + "秒", W - 34, 204, bar);
	}

	/** 画面の端。警戒度の色の縁と、被弾の赤。 */
	private void edges(GuiGraphicsExtractor g, Alert alert, long now) {
		if (alert != Alert.CALM) {
			double pulse = 0.5 + 0.5 * Math.sin(now / (alert == Alert.ALARM ? 110.0 : 300.0));
			int base = alert == Alert.ALARM ? 0xFF3020 : 0xF0A020;
			for (int i = 0; i < 4; i++) {
				int c = Paint.alpha(base, (0.35 + 0.5 * pulse) * (4 - i) / 4);
				g.fill(i, i, width - i, i + 1, c);
				g.fill(i, height - i - 1, width - i, height - i, c);
				g.fill(i, i + 1, i + 1, height - i - 1, c);
				g.fill(width - i - 1, i + 1, width - i, height - i - 1, c);
			}
		}
		float hit = 1 - (now - hurtAt) / 500f;
		if (hit > 0) {
			int c = Paint.alpha(0xD01010, 0.7 * hit);
			g.fillGradient(0, 0, width, height / 4, c, 0x00D01010);
			g.fillGradient(0, height * 3 / 4, width, height, 0x00D01010, c);
		}
	}

	/** 解けた瞬間。掛け金が跳ね上がって火花が散る。 */
	private void unlocked(GuiGraphicsExtractor g, long age) {
		float t = Math.min(1, age / 250f);
		g.fill(8, 42, W - 8, 188, Paint.alpha(0x100A06, 0.6 * t));
		int cx = W / 2, cy = 116;
		for (int i = 0; i < 16; i++) {
			g.pose().pushMatrix();
			g.pose().translate(cx, cy);
			g.pose().rotate((float) (Math.PI * 2 * i / 16 + age / 900.0));
			int from = 28 + (int) (Math.min(1, age / 500f) * 36);
			g.fill(from, -1, from + 10 - (int) Math.min(8, age / 100), 1, i % 2 == 0 ? Paint.BRASS_LIGHT : Paint.CREAM);
			g.pose().popMatrix();
		}
		int lift = (int) (12 * t * t);
		g.fill(cx - 13, cy - 24 - lift, cx - 8, cy - 2 - lift / 3, Paint.STEEL);
		g.fill(cx + 8, cy - 24 - lift, cx + 13, cy - 2 - lift, Paint.STEEL);
		g.fill(cx - 10, cy - 29 - lift, cx + 10, cy - 24 - lift, Paint.STEEL);
		Paint.plate(g, cx - 20, cy - 4, 40, 32, Paint.BRASS_LIGHT);
		Paint.disc(g, cx, cy + 9, 4, Paint.WOOD_DARK);
		g.fill(cx - 2, cy + 9, cx + 2, cy + 20, Paint.WOOD_DARK);
		Paint.centered(g, "開錠！", cx, cy + 36, 120, Paint.BRASS_LIGHT);
	}

	private void stopped(GuiGraphicsExtractor g, String word) {
		g.fill(8, 42, W - 8, 188, 0xB0200806);
		Paint.centered(g, word, W / 2f, 110, 200, Paint.RED);
	}
}

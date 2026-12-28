package amaguri.karakuri.fx;

import amaguri.karakuri.Karakuri;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** 画面の揺れ。強さは 0 / 50 / 100% をキーで切り替えて保存する。 */
public final class Shake {
	private static final int[] LEVELS = {100, 50, 0};
	private static final double DECAY = 160;

	private static int level = 100;
	private static float power;
	private static long bornAt;

	private Shake() {}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("karakuri_shake.txt");
	}

	static void load() {
		try {
			if (Files.exists(file())) level = Math.max(0, Math.min(100, Integer.parseInt(Files.readString(file()).trim())));
		} catch (IOException | NumberFormatException e) {
			Karakuri.LOGGER.warn("揺れの設定を読めません", e);
		}
	}

	/** 次の段へ。新しい強さ(%)を返す。 */
	static int cycle() {
		int i = 0;
		while (i < LEVELS.length && LEVELS[i] != level) i++;
		level = LEVELS[(i + 1) % LEVELS.length];
		try {
			Files.writeString(file(), Integer.toString(level));
		} catch (IOException e) {
			Karakuri.LOGGER.warn("揺れの設定を保存できません", e);
		}
		return level;
	}

	/** 揺れ幅（度）。強い方を残し、足し合わせない。 */
	public static void add(float degrees) {
		if (degrees > current()) {
			power = degrees;
			bornAt = System.currentTimeMillis();
		}
	}

	private static float current() {
		return (float) (power * Math.exp(-(System.currentTimeMillis() - bornAt) / DECAY));
	}

	/** カメラへ足す角度 {横, 縦}。 */
	public static float[] offset() {
		float a = current() * level / 100f;
		if (a < 0.02f) return null;
		double t = (System.currentTimeMillis() % 100000) / 1000.0;
		return new float[] {(float) Math.sin(t * 71) * a * 0.6f, (float) Math.sin(t * 97 + 1.3) * a};
	}

	static void reset() {
		power = 0;
	}
}

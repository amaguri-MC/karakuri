package amaguri.karakuri.panel;

import amaguri.karakuri.Karakuri;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** config/karakuri.json の設定。options.txt には何も書かない。 */
public final class PanelConfig {
	/** しゃがみとダッシュのキーを入れ替える。 */
	public static boolean swapSneakSprint = false;
	/** 操り糸を描くか（人形の描画側が読む）。 */
	public static boolean strings = true;
	/** ダメージ数字を出すか。 */
	public static boolean damageNumbers = true;
	/** カメラを背中固定にするか（view が読む）。false なら自由に回り込む。 */
	public static boolean cameraFixed = false;

	private static JsonObject json = new JsonObject();

	private PanelConfig() {}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("karakuri.json");
	}

	static void load() {
		try {
			if (!Files.exists(file())) return;
			json = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
			swapSneakSprint = flag("swapSneakSprint", false);
			strings = flag("strings", true);
			amaguri.karakuri.outfitclient.Puppets.threads = strings;
			damageNumbers = flag("damageNumbers", true);
			cameraFixed = flag("cameraFixed", false);
		} catch (IOException | RuntimeException e) {
			Karakuri.LOGGER.warn("設定を読めません", e);
		}
	}

	private static boolean flag(String name, boolean fallback) {
		return json.has(name) ? json.get(name).getAsBoolean() : fallback;
	}

	static void save() {
		json.addProperty("swapSneakSprint", swapSneakSprint);
		json.addProperty("strings", strings);
		json.addProperty("damageNumbers", damageNumbers);
		json.addProperty("cameraFixed", cameraFixed);
		try {
			Files.writeString(file(), json.toString());
		} catch (IOException e) {
			Karakuri.LOGGER.warn("設定を保存できません", e);
		}
	}

	// ===== 画面の揺れは fx の設定につなぐ（自分のMOD内なので名前で呼べる） =====

	/** 今の揺れの強さ(%)。読めなければ -1。 */
	static int shake() {
		try {
			Field f = Class.forName("amaguri.karakuri.fx.Shake").getDeclaredField("level");
			f.setAccessible(true);
			return f.getInt(null);
		} catch (ReflectiveOperationException e) {
			return -1;
		}
	}

	/** 100 → 50 → 0 の順に切り替える（保存は fx 側）。 */
	static void cycleShake() {
		try {
			Method m = Class.forName("amaguri.karakuri.fx.Shake").getDeclaredMethod("cycle");
			m.setAccessible(true);
			m.invoke(null);
		} catch (ReflectiveOperationException e) {
			Karakuri.LOGGER.warn("揺れの設定を切り替えられません", e);
		}
	}
}

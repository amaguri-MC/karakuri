package amaguri.karakuri.outfit;

import amaguri.karakuri.Tune;
import java.util.UUID;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** 続く効果1つ。使った人が切断・死亡・脱落・次元移動すると end() して消える。 */
abstract class Effect {
	UUID owner;
	final ResourceKey<Level> dim;
	final int duration;
	/** 使った時の歯車の効き。 */
	Tune tune;
	int age;
	boolean dead;

	Effect(ServerPlayer player, int duration) {
		this.owner = player.getUUID();
		this.dim = player.level().dimension();
		this.duration = duration;
		this.tune = Tune.of(player);
	}

	/** 毎 tick。false で終了。 */
	boolean tick(ServerLevel level, ServerPlayer player) {
		return true;
	}

	/** 時間いっぱいで終わった時だけ（ためる技の発動）。 */
	void finish(ServerLevel level, ServerPlayer player) {}

	/** どんな終わり方でも必ず呼ぶ片付け。 */
	void end() {}
}

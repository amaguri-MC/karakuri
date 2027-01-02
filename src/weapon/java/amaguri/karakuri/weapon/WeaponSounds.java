package amaguri.karakuri.weapon;

import amaguri.karakuri.Weapon;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** バニラの音を重ねて、武器ごとの低音・金属・余韻を作る。 */
final class WeaponSounds {
	private WeaponSounds() {}

	private static void play(ServerLevel level, Vec3 at, SoundEvent s, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, volume, pitch);
	}

	/** 撃つ・振る音。power はためた割合や連撃の段で 0〜1。 */
	static void use(ServerLevel level, Vec3 at, Weapon w, float power) {
		switch (w) {
			case SAMIDARE -> {
				play(level, at, SoundEvents.CROSSBOW_SHOOT, 0.45f, 1.5f);
				play(level, at, SoundEvents.TRIPWIRE_CLICK_OFF, 0.5f, 1.7f);
				play(level, at, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.25f, 1.4f);
			}
			case ENRAI -> {
				play(level, at, SoundEvents.GENERIC_EXPLODE.value(), 0.3f + 0.4f * power, 1.7f - 0.5f * power);
				play(level, at, SoundEvents.ANVIL_LAND, 0.25f, 1.8f);
				play(level, at, SoundEvents.FIREWORK_ROCKET_BLAST, 1.2f, 1.1f - 0.5f * power);
			}
			case TAIRIN -> {
				play(level, at, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.0f, 0.7f);
				play(level, at, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 1.0f, 0.5f);
				play(level, at, SoundEvents.PISTON_EXTEND, 0.4f, 1.4f);
			}
			case TOORIAME -> {
				play(level, at, SoundEvents.GENERIC_EXPLODE.value(), 0.4f, 1.9f);
				play(level, at, SoundEvents.DISPENSER_LAUNCH, 1.0f, 0.6f);
				play(level, at, SoundEvents.IRON_TRAPDOOR_CLOSE, 0.6f, 0.8f);
			}
			case HAYAUCHI -> {
				play(level, at, SoundEvents.DISPENSER_LAUNCH, 0.8f, 1.4f);
				play(level, at, SoundEvents.IRON_TRAPDOOR_CLOSE, 0.45f, 1.8f);
				play(level, at, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.6f, 0.9f);
			}
			case MAWARI -> {
				play(level, at, SoundEvents.TRIDENT_THROW.value(), 0.5f, 1.3f);
				play(level, at, SoundEvents.CHAIN_HIT, 0.8f, 1.6f);
				play(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.6f, 0.8f);
			}
			case NEMURI -> {
				play(level, at, SoundEvents.SNOWBALL_THROW, 0.2f, 2.0f);
				play(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.15f, 1.9f);
			}
			case YOBISUZU -> {
				play(level, at, SoundEvents.SNOWBALL_THROW, 0.3f, 1.2f);
				play(level, at, SoundEvents.BELL_BLOCK, 0.3f, 1.9f);
			}
			case KURONEKO -> {
				play(level, at, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5f, 1.7f + 0.2f * power);
				play(level, at, SoundEvents.PLAYER_ATTACK_STRONG, 0.6f, 1.3f);
				play(level, at, SoundEvents.TRIPWIRE_CLICK_OFF, 0.5f, 0.8f);
			}
			case TACHIKIRI -> {
				play(level, at, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.6f);
				play(level, at, SoundEvents.SHEEP_SHEAR, 1.0f, 0.6f);
				play(level, at, SoundEvents.ANVIL_PLACE, 0.15f + 0.2f * power, 1.5f);
			}
			case FURIKO -> {
				play(level, at, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 0.8f);
				play(level, at, SoundEvents.CHAIN_HIT, 1.0f, 0.7f);
				play(level, at, SoundEvents.BELL_BLOCK, 0.25f + 0.2f * power, 0.7f);
			}
			case KAZEKIRI -> {
				play(level, at, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 1.5f);
				play(level, at, SoundEvents.BREEZE_JUMP, 0.6f, 1.4f);
				play(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.4f, 1.4f);
			}
			// 帯の3つは引いている間くり返すので、小さく重ねて途切れなく聞かせる
			case RYUTO -> {
				play(level, at, SoundEvents.BUCKET_EMPTY, 0.35f, 1.5f);
				play(level, at, SoundEvents.PLAYER_SPLASH, 0.12f, 1.8f);
				play(level, at, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 0.25f, 1.7f);
			}
			case SOMATO -> {
				// 強まるほど回り灯籠の音が上がる
				play(level, at, SoundEvents.AMETHYST_BLOCK_HIT, 0.35f, 0.7f + power);
				play(level, at, SoundEvents.LADDER_STEP, 0.25f, 1.2f + 0.7f * power);
			}
			case HINOKO -> {
				play(level, at, SoundEvents.FLINTANDSTEEL_USE, 0.35f, 1.5f);
				play(level, at, SoundEvents.FIRE_AMBIENT, 0.6f, 1.7f);
				play(level, at, SoundEvents.BLAZE_SHOOT, 0.12f, 1.6f);
			}
			case KENKA -> {
				play(level, at, SoundEvents.CROSSBOW_SHOOT, 0.7f, 0.8f);
				play(level, at, SoundEvents.FISHING_BOBBER_RETRIEVE, 0.8f, 1.5f);
				play(level, at, SoundEvents.GRINDSTONE_USE, 0.35f, 1.7f);
			}
			case KUMODE -> {
				play(level, at, SoundEvents.CROSSBOW_SHOOT, 0.5f, 1.2f);
				play(level, at, SoundEvents.LEAD_TIED, 0.9f, 1.4f);
				play(level, at, SoundEvents.NOTE_BLOCK_BANJO.value(), 0.5f, 0.7f);
			}
			case ORIZURU -> {
				play(level, at, SoundEvents.BOOK_PAGE_TURN, 1.0f, 1.5f);
				play(level, at, SoundEvents.PHANTOM_FLAP, 0.25f, 1.9f);
			}
			case ICHIBAN -> {
				play(level, at, SoundEvents.FISHING_BOBBER_THROW, 0.6f, 1.1f);
				play(level, at, SoundEvents.BAMBOO_WOOD_HIT, 0.5f, 1.5f);
			}
			case FUKUWA -> {
				play(level, at, SoundEvents.EGG_THROW, 0.5f, 1.7f);
				play(level, at, SoundEvents.BAMBOO_HIT, 0.6f, 1.6f);
				play(level, at, SoundEvents.NOTE_BLOCK_HAT.value(), 0.3f, 1.2f);
			}
			// 近接の新しい4種は Strikes が鳴らす
			default -> {}
		}
	}

	/** 不意打ちが触れた時。人形に聞こえる音とは別で、密偵の耳元だけの小さな音。 */
	static void grab(ServerLevel level, Vec3 at, Weapon w) {
		switch (w) {
			case TACHIKIRI -> {
				play(level, at, SoundEvents.SHEEP_SHEAR, 0.45f, 0.75f);
				play(level, at, SoundEvents.TRIPWIRE_DETACH, 0.5f, 1.7f);
			}
			case FURIKO -> {
				play(level, at, SoundEvents.CHAIN_PLACE, 0.45f, 1.3f);
				play(level, at, SoundEvents.TRIPWIRE_CLICK_ON, 0.35f, 1.5f);
			}
			case KAZEKIRI -> {
				play(level, at, SoundEvents.PHANTOM_FLAP, 0.4f, 1.5f);
				play(level, at, SoundEvents.WOOD_HIT, 0.35f, 1.4f);
			}
			case UCHIDE -> {
				play(level, at, SoundEvents.WOOD_HIT, 0.5f, 1.1f);
				play(level, at, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.4f, 1.3f);
			}
			case JUSSHAKU -> {
				play(level, at, SoundEvents.WOODEN_TRAPDOOR_OPEN, 0.3f, 1.7f);
				play(level, at, SoundEvents.TRIPWIRE_CLICK_ON, 0.5f, 1.2f);
			}
			case HITOFUDE -> {
				play(level, at, SoundEvents.BRUSH_GENERIC, 0.6f, 0.8f);
				play(level, at, SoundEvents.INK_SAC_USE, 0.3f, 1.3f);
			}
			case MAKUHIKI -> {
				play(level, at, SoundEvents.CHERRY_WOOD_HIT, 0.6f, 1.6f);
				play(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.3f, 0.7f);
			}
			default -> {
				play(level, at, SoundEvents.TRIPWIRE_CLICK_ON, 0.5f, 0.8f);
				play(level, at, SoundEvents.GRINDSTONE_USE, 0.25f, 1.9f);
			}
		}
	}

	/** 不意打ちの止め。 */
	static void fell(ServerLevel level, Vec3 at, Weapon w) {
		play(level, at, SoundEvents.WOOD_FALL, 0.45f, 0.7f);
		switch (w) {
			case TACHIKIRI -> play(level, at, SoundEvents.SHEARS_SNIP, 0.5f, 0.6f);
			case FURIKO -> play(level, at, SoundEvents.CHAIN_BREAK, 0.4f, 1.3f);
			case KAZEKIRI -> play(level, at, SoundEvents.BREEZE_JUMP, 0.35f, 0.8f);
			case UCHIDE -> play(level, at, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.6f, 0.6f);
			case JUSSHAKU -> play(level, at, SoundEvents.WOODEN_TRAPDOOR_CLOSE, 0.4f, 1.4f);
			case HITOFUDE -> play(level, at, SoundEvents.PLAYER_ATTACK_SWEEP, 0.25f, 1.8f);
			case MAKUHIKI -> play(level, at, SoundEvents.CHERRY_WOOD_HIT, 0.7f, 1.1f);
			default -> play(level, at, SoundEvents.TRIPWIRE_CLICK_OFF, 0.6f, 0.6f);
		}
	}

	/** ため・空中の一撃が出た時の重い音。 */
	static void impact(ServerLevel level, Vec3 at) {
		play(level, at, SoundEvents.MACE_SMASH_GROUND, 0.8f, 0.9f);
		play(level, at, SoundEvents.ANVIL_LAND, 0.3f, 0.7f);
		play(level, at, SoundEvents.BELL_RESONATE, 0.4f, 1.4f);
	}
}

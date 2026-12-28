package amaguri.karakuri.outfit;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 効果の一覧と、演出用の実体。サーバースレッド専用。 */
final class Effects {
	static final String TAG = "karakuri_skill";
	private static final List<Effect> ALL = new ArrayList<>();
	static final Set<UUID> LIVE = new HashSet<>();
	/** 前の起動などで残った実体。次の tick で消す。 */
	static final List<Entity> ORPHANS = new ArrayList<>();

	private Effects() {}

	static void add(Effect e) {
		ALL.add(e);
	}

	static <T extends Effect> List<T> all(Class<T> type) {
		List<T> out = new ArrayList<>();
		for (Effect e : ALL) if (!e.dead && type.isInstance(e)) out.add(type.cast(e));
		return out;
	}

	static <T extends Effect> boolean has(Class<T> type, UUID owner) {
		for (T e : all(type)) if (e.owner.equals(owner)) return true;
		return false;
	}

	static void remove(Effect e) {
		if (e.dead) return;
		e.dead = true;
		e.end();
		ALL.remove(e);
	}

	static <T extends Effect> void drop(Class<T> type, UUID owner) {
		for (T e : all(type)) if (e.owner.equals(owner)) remove(e);
	}

	/** 同じ人の同じ技は1つだけ。作った時点で相手に変化を与える技は、先に drop すること。 */
	static <T extends Effect> void replace(T e, Class<T> type) {
		drop(type, e.owner);
		add(e);
	}

	static void clear(UUID owner) {
		for (Effect e : List.copyOf(ALL)) if (e.owner.equals(owner)) remove(e);
	}

	static void clearAll() {
		for (Effect e : List.copyOf(ALL)) remove(e);
		LIVE.clear();
		ORPHANS.clear();
	}

	static void tick(MinecraftServer server) {
		if (!ORPHANS.isEmpty()) {
			for (Entity e : ORPHANS) e.discard();
			ORPHANS.clear();
		}
		for (Effect e : List.copyOf(ALL)) {
			if (e.dead) continue;
			ServerPlayer p = server.getPlayerList().getPlayer(e.owner);
			if (p == null || !p.isAlive() || p.isSpectator() || !p.level().dimension().equals(e.dim)) {
				remove(e);
				continue;
			}
			ServerLevel level = p.level();
			e.age++;
			if (!e.tick(level, p)) {
				remove(e);
			} else if (e.age >= e.duration) {
				e.finish(level, p);
				remove(e);
			}
		}
	}

	// ===== 演出 =====

	static Display.ItemDisplay prop(ServerLevel level, Vec3 pos, Item item) {
		Display.ItemDisplay d = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
		d.getSlot(0).set(new ItemStack(item));
		d.setPos(pos.x, pos.y, pos.z);
		d.addTag(TAG);
		LIVE.add(d.getUUID());
		level.addFreshEntity(d);
		return d;
	}

	static void discard(Entity e) {
		LIVE.remove(e.getUUID());
		if (!e.isRemoved()) e.discard();
	}

	static void particles(ServerLevel level, ParticleOptions type, Vec3 at, int count, double spread, double speed) {
		level.sendParticles(type, at.x, at.y, at.z, count, spread, spread, spread, speed);
	}

	static void ring(ServerLevel level, ParticleOptions type, Vec3 center, double radius) {
		// 広い輪でも途切れて見えないように
		int n = (int) Math.max(28, Math.min(90, radius * 5));
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			level.sendParticles(type, center.x + Math.cos(a) * radius, center.y + 0.2, center.z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
		}
	}

	static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
	}

	static boolean visible(ServerLevel level, Vec3 from, Vec3 to, Entity who) {
		return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who)).getType() == HitResult.Type.MISS;
	}
}

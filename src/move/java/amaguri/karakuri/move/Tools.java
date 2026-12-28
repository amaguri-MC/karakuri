package amaguri.karakuri.move;

import amaguri.karakuri.Anim;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.Outfit;
import amaguri.karakuri.Stat;
import amaguri.karakuri.Tune;
import amaguri.karakuri.net.AbilityPayload;
import amaguri.karakuri.net.EnergyPayload;
import amaguri.karakuri.outfit.Marks;
import amaguri.karakuri.outfit.OutfitInit;
import amaguri.karakuri.outfit.Trick;
import amaguri.karakuri.outfit.TrickPayload;
import amaguri.karakuri.outfit.SkillMath;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 怪盗の道具とからくり力。 */
final class Tools {
	private static final String DECOY_TAG = "karakuri_decoy";
	/** 大技（力60以上）を、歯車で続けて撃てるようになった時の間（tick）。 */
	private static final int BIG_COST = 60, BIG_REST = 160;

	private record Zone(UUID owner, ResourceKey<Level> level, Vec3 center, double radius, Tune tune, long until, int art) {
		boolean covers(ServerLevel l, Vec3 pos) {
			return MoveServer.now < until && l.dimension().equals(level) && pos.distanceToSqr(center) <= radius * radius;
		}
	}

	private record Decoy(UUID owner, ArmorStand stand, ResourceKey<Level> level, Vec3 pos, Tune tune, long until, int art) {}

	private static final List<Zone> SMOKES = new ArrayList<>();
	private static final List<Zone> SLOWS = new ArrayList<>();
	private static final List<Decoy> DECOYS = new ArrayList<>();
	private static final Set<UUID> LIVE_DECOYS = new HashSet<>();
	/** 前の起動などで残った人形。次の tick で消す。 */
	private static final List<Entity> ORPHANS = new ArrayList<>();

	/** 途中の片付けで見た目を消すため。 */
	private static MinecraftServer server;

	private Tools() {}

	static void register() {
		ServerPlayNetworking.registerGlobalReceiver(AbilityPayload.TYPE, (p, c) -> use(c.player(), p.ability()));
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
			entity.entityTags().contains(DECOY_TAG) ? InteractionResult.FAIL : InteractionResult.PASS);
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof ArmorStand && entity.entityTags().contains(DECOY_TAG) && !LIVE_DECOYS.contains(entity.getUUID())) {
				ORPHANS.add(entity);
			}
		});
	}

	static boolean inSmoke(ServerLevel level, Vec3 pos) {
		for (Zone z : SMOKES) if (z.covers(level, pos)) return true;
		return false;
	}

	static boolean inSlow(ServerLevel level, Vec3 pos) {
		for (Zone z : SLOWS) if (z.covers(level, pos)) return true;
		return false;
	}

	/** 煙の中の怪盗が受ける傷の割合（威力の歯車で減る）。 */
	static double smokeWard(ServerPlayer p) {
		double ward = 1;
		for (Zone z : SMOKES) if (z.covers(p.level(), p.position())) ward = Math.min(ward, SkillMath.veiled(z.tune));
		return ward;
	}

	/** 時の淀みの中の人形が受ける傷の倍率（威力の歯車で増える）。 */
	static double slowFrailty(Entity guard, boolean boss) {
		if (SLOWS.isEmpty() || !(guard.level() instanceof ServerLevel level)) return 1;
		double k = 1;
		for (Zone z : SLOWS) if (z.covers(level, guard.position())) k = Math.max(k, SkillMath.slowFrail(z.tune, boss));
		return k;
	}

	static Vec3 decoyNear(ServerLevel level, Vec3 pos, double r) {
		Vec3 best = null;
		double bestSq = Double.MAX_VALUE;
		for (Decoy d : DECOYS) {
			if (MoveServer.now >= d.until || !level.dimension().equals(d.level)) continue;
			double sq = pos.distanceToSqr(d.pos);
			// 歯車で、歯車なしの12mより遠く（近く）の人形まで寄って来る
			double reach = r * SkillMath.decoyLure(d.tune) / 12;
			if (sq <= reach * reach && sq < bestSq) {
				bestSq = sq;
				best = d.pos;
			}
		}
		return best;
	}

	static void regen(ServerPlayer player, MoveServer.State s) {
		float max = Loadout.energyMax(player);
		s.energy = Math.min(max, s.energy + (float) (3.0 / 20.0 * Loadout.stat(player, Stat.ENERGY_REGEN)));
		if (MoveServer.now % 10 == 0) sync(player, s);
	}

	static void addEnergy(ServerPlayer player, float amount) {
		MoveServer.State s = MoveServer.state(player);
		s.energy = Math.min(Loadout.energyMax(player), s.energy + amount);
		sync(player, s);
	}

	private static void sync(ServerPlayer player, MoveServer.State s) {
		if (ServerPlayNetworking.canSend(player, EnergyPayload.TYPE)) {
			ServerPlayNetworking.send(player, new EnergyPayload(s.energy, Loadout.energyMax(player)));
		}
	}

	private static void use(ServerPlayer player, int index) {
		if (!player.isAlive() || player.isSpectator() || amaguri.karakuri.boss.BossInit.busy(player)) return;
		Outfit outfit = Outfit.get(player);
		if (index < 0 || index >= outfit.skills.length) return;
		MoveServer.State s = MoveServer.state(player);
		if (MoveServer.now < s.nextAbility) return;
		s.nextAbility = MoveServer.now + 10;
		if (outfit == Outfit.KITE && index == 0 && OutfitInit.dismount(player)) return;
		int cost = Loadout.cost(player, outfit.skills[index]);
		if (s.energy < cost) {
			Marks.miss(player, "からくり力が足りない");
			return;
		}
		Marks.begin();
		boolean big = outfit.skills[index].cost() >= BIG_COST && (cost < outfit.skills[index].cost() || Loadout.energyMax(player) > Loadout.ENERGY || Loadout.stat(player, Stat.ENERGY_REGEN) > 1);
		if (big && MoveServer.now < s.nextBig) {
			player.sendOverlayMessage(Component.literal("大技のぜんまいがまだ熱い（あと" + (s.nextBig - MoveServer.now + 19) / 20 + "秒）"));
			return;
		}
		boolean used = outfit == Outfit.NOVICE ? switch (index) {
			case 0 -> smoke(player);
			case 1 -> decoy(player);
			case 2 -> wire(player, s);
			default -> slow(player);
		} : OutfitInit.use(player, outfit, index);
		if (used) {
			s.energy -= cost;
			if (big) s.nextBig = MoveServer.now + BIG_REST;
			sync(player, s);
			Anim.play(player, Anim.SKILL, MoveMath.skillTicks(outfit.ordinal(), index), MoveMath.skillClip(outfit.ordinal(), index));
			MoveInit.onAbility.accept(player);
		} else {
			Marks.failed(player);
		}
	}

	/** 途切れずに使い続けられないように、煙とおとりは1分のうち合わせて45秒まで（それぞれ）。 */
	private static final amaguri.karakuri.outfit.Budget SMOKE_TIME = new amaguri.karakuri.outfit.Budget(1200, 900), DECOY_TIME = new amaguri.karakuri.outfit.Budget(1200, 900);

	private static boolean smoke(ServerPlayer player) {
		ServerLevel level = player.level();
		Tune tune = Tune.of(player);
		if (SMOKE_TIME.room(player.getUUID(), MoveServer.now) < 40) return Marks.no("煙玉がまだ乾いていない");
		int ticks = SMOKE_TIME.grant(player.getUUID(), MoveServer.now, SkillMath.smokeTicks(tune, Loadout.stat(player, Stat.SMOKE_TIME)));
		int art = Trick.show(level, TrickPayload.SMOKE, player.getId(), ticks, player.position(), player.getYRot(), SkillMath.smokeRadius(tune), 0);
		SMOKES.add(new Zone(player.getUUID(), level.dimension(), player.position(), SkillMath.smokeRadius(tune), tune, MoveServer.now + ticks, art));
		// 開いた瞬間の煙を浴びた人形は、相手を見失う
		OutfitInit.dazzle(player, player.getEyePosition(), SkillMath.smokeRadius(tune), SkillMath.SMOKE_BLIND);
		sound(level, player.position(), SoundEvents.FIRE_EXTINGUISH, 1.2f, 0.7f);
		sound(level, player.position(), SoundEvents.FIREWORK_ROCKET_BLAST, 0.9f, 0.6f);
		sound(level, player.position(), SoundEvents.BREEZE_WHIRL, 0.8f, 0.7f);
		return true;
	}

	private static boolean slow(ServerPlayer player) {
		ServerLevel level = player.level();
		Tune tune = Tune.of(player);
		double radius = SkillMath.slowRadius(tune);
		int ticks = SkillMath.slowTicks(tune);
		int art = Trick.show(level, TrickPayload.SLOW, player.getId(), ticks, player.position(), player.getYRot(), radius, 0);
		SLOWS.add(new Zone(player.getUUID(), level.dimension(), player.position(), radius, tune, MoveServer.now + ticks, art));
		// はじめの一瞬は、時が完全に止まる
		OutfitInit.halt(player, player.position(), radius, SkillMath.SLOW_HALT);
		OutfitInit.stagnate(level, player.position(), radius);
		sound(level, player.position(), SoundEvents.BEACON_DEACTIVATE, 1.6f, 0.5f);
		sound(level, player.position(), SoundEvents.BELL_BLOCK, 1.6f, 0.5f);
		sound(level, player.position(), SoundEvents.SPYGLASS_USE, 1.6f, 0.5f);
		return true;
	}

	private static boolean decoy(ServerPlayer player) {
		ServerLevel level = player.level();
		removeDecoys(player.getUUID());
		DECOY_TIME.cut(player.getUUID(), MoveServer.now);
		if (DECOY_TIME.room(player.getUUID(), MoveServer.now) < 40) return Marks.no("おとりのぜんまいを巻いている");
		ArmorStand stand = new ArmorStand(level, player.getX(), player.getY(), player.getZ());
		stand.setYRot(player.getYRot());
		stand.setShowArms(true);
		stand.setNoBasePlate(true);
		stand.setInvulnerable(true);
		// 形は画面側で描く（NightArt）。当たりと置き場所だけの、見えない台
		stand.setInvisible(true);
		stand.addTag(DECOY_TAG);
		LIVE_DECOYS.add(stand.getUUID());
		if (!level.addFreshEntity(stand)) {
			LIVE_DECOYS.remove(stand.getUUID());
			return false;
		}
		// おとりは1人1体
		removeDecoys(player.getUUID());
		Tune tune = Tune.of(player);
		int ticks = DECOY_TIME.grant(player.getUUID(), MoveServer.now, SkillMath.decoyTicks(tune));
		int art = Trick.show(level, TrickPayload.DECOY, stand.getId(), ticks, player.position(), player.getYRot(), SkillMath.decoyLure(tune), Outfit.get(player).ordinal());
		DECOYS.add(new Decoy(player.getUUID(), stand, level.dimension(), player.position(), tune, MoveServer.now + ticks, art));
		sound(level, player.position(), SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.7f, 1.6f);
		sound(level, player.position(), SoundEvents.NOTE_BLOCK_BIT.value(), 1f, 1.2f);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_STAND_PLACE, SoundSource.PLAYERS, 1.0f, 1.0f);
		return true;
	}

	private static boolean wire(ServerPlayer player, MoveServer.State s) {
		if (player.isPassenger()) return Marks.no("ここでは使えない");
		ServerLevel level = player.level();
		Tune tune = Tune.of(player);
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(amaguri.karakuri.Aim.dir(player).scale(SkillMath.wireRange(tune)));
		BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		if (hit.getType() == HitResult.Type.MISS) return Marks.no("かぎが届かない");
		Vec3 target = hit.getLocation();
		Vec3 d = target.subtract(player.position());
		double dh = d.horizontalDistance();
		double[] v = MoveMath.wireVelocity(dh, d.y, player.onGround());
		double nx = dh < 1.0e-4 ? 0 : d.x / dh;
		double nz = dh < 1.0e-4 ? 0 : d.z / dh;
		player.setDeltaMovement(nx * v[0], v[1], nz * v[0]);
		player.hurtMarked = true;
		player.resetFallDistance();
		s.safeUntil = Math.max(s.safeUntil, MoveServer.now + 50);
		s.dodgeUntil = Math.max(s.dodgeUntil, MoveServer.now + SkillMath.wireDodge(tune));
		OutfitInit.pop(player, target, SkillMath.WIRE_BLAST, SkillMath.wireHook(tune));
		Vec3 line = target.subtract(eye);
		// size は長さ、data は傾き（ミリラジアン+2000）
		Trick.show(level, TrickPayload.WIRE, player.getId(), 20, target, amaguri.karakuri.guard.Tactics.yawTo(line.x, line.z), line.length(),
			(int) Math.round((Math.asin(Math.max(-1, Math.min(1, line.y / Math.max(0.01, line.length())))) + 2) * 1000));
		sound(level, target, SoundEvents.TRIDENT_HIT_GROUND, 1.2f, 1.5f);
		sound(level, player.position(), SoundEvents.CHAIN_FALL, 1.2f, 1.6f);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 1.0f, 0.8f);
		return true;
	}

	static void tick(MinecraftServer running) {
		server = running;
		if (!ORPHANS.isEmpty()) {
			for (Entity e : ORPHANS) e.discard();
			ORPHANS.clear();
		}
		long now = MoveServer.now;
		SMOKES.removeIf(z -> now >= z.until);
		SLOWS.removeIf(z -> now >= z.until);
		DECOYS.removeIf(d -> {
			if (now < d.until && !d.stand.isRemoved()) return false;
			ServerPlayer owner = server.getPlayerList().getPlayer(d.owner);
			// 時間いっぱいまで立っていたおとりは、威力の歯車があれば弾ける
			if (now >= d.until && owner != null && owner.level().dimension().equals(d.level)) OutfitInit.pop(owner, d.pos.add(0, 1, 0), SkillMath.DECOY_BLAST, SkillMath.decoyBurst(d.tune));
			discard(d);
			return true;
		});
		if (now % 20 == 0) for (Decoy d : DECOYS) {
			ServerLevel level = server.getLevel(d.level);
			if (level != null) sound(level, d.pos, now % 40 == 0 ? SoundEvents.NOTE_BLOCK_HAT.value() : SoundEvents.NOTE_BLOCK_XYLOPHONE.value(), 1.2f, now % 40 == 0 ? 1.4f : 1f);
		}
		if (now % 10 == 0) for (Zone z : SLOWS) {
			ServerLevel level = server.getLevel(z.level);
			if (level == null) continue;
			OutfitInit.stagnate(level, z.center, z.radius);
			if (now % 20 == 0) sound(level, z.center, SoundEvents.LEVER_CLICK, 1.4f, now % 40 == 0 ? 0.5f : 0.6f);
		}
	}

	private static void sound(ServerLevel level, Vec3 at, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
	}

	/** 途中で消す時の、見た目の片付け。 */
	private static void hide(MinecraftServer server, ResourceKey<Level> key, int art, int data) {
		ServerLevel level = server == null ? null : server.getLevel(key);
		if (level != null) Trick.end(level, art, data);
	}

	private static void discard(Decoy d) {
		LIVE_DECOYS.remove(d.stand.getUUID());
		if (!d.stand.isRemoved()) d.stand.discard();
		if (d.stand.level() instanceof ServerLevel level) Trick.end(level, d.art, 1);
	}

	private static void removeDecoys(UUID owner) {
		DECOYS.removeIf(d -> {
			if (!d.owner.equals(owner)) return false;
			discard(d);
			return true;
		});
	}

	static void clear(UUID owner) {
		removeDecoys(owner);
		for (List<Zone> zones : List.of(SMOKES, SLOWS)) zones.removeIf(z -> {
			if (!z.owner.equals(owner)) return false;
			hide(server, z.level, z.art, 1);
			return true;
		});
	}

	static void clearAll() {
		for (Decoy d : DECOYS) discard(d);
		DECOYS.clear();
		LIVE_DECOYS.clear();
		ORPHANS.clear();
		SMOKES.clear();
		SLOWS.clear();
		server = null;
	}
}

package amaguri.karakuri.move;

import amaguri.karakuri.Anim;
import amaguri.karakuri.Loadout;
import amaguri.karakuri.Outfit;
import amaguri.karakuri.Stat;
import amaguri.karakuri.net.AbilityPayload;
import amaguri.karakuri.net.EnergyPayload;
import amaguri.karakuri.outfit.OutfitInit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 怪盗の道具とからくり力。 */
final class Tools {
	private static final String DECOY_TAG = "karakuri_decoy";
	private static final double SMOKE_RADIUS = 4;
	private static final int SMOKE_TICKS = 120;
	private static final double SLOW_RADIUS = 8;
	private static final int SLOW_TICKS = 100;
	private static final int DECOY_TICKS = 160;
	private static final double WIRE_RANGE = 24;

	private record Zone(UUID owner, ResourceKey<Level> level, Vec3 center, long until) {
		boolean covers(ServerLevel l, Vec3 pos, double radius) {
			return MoveServer.now < until && l.dimension().equals(level) && pos.distanceToSqr(center) <= radius * radius;
		}
	}

	private record Decoy(UUID owner, ArmorStand stand, ResourceKey<Level> level, Vec3 pos, long until) {}

	private static final List<Zone> SMOKES = new ArrayList<>();
	private static final List<Zone> SLOWS = new ArrayList<>();
	private static final List<Decoy> DECOYS = new ArrayList<>();
	private static final Set<UUID> LIVE_DECOYS = new HashSet<>();
	/** 前の起動などで残った人形。次の tick で消す。 */
	private static final List<Entity> ORPHANS = new ArrayList<>();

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
		for (Zone z : SMOKES) if (z.covers(level, pos, SMOKE_RADIUS)) return true;
		return false;
	}

	static boolean inSlow(ServerLevel level, Vec3 pos) {
		for (Zone z : SLOWS) if (z.covers(level, pos, SLOW_RADIUS)) return true;
		return false;
	}

	static Vec3 decoyNear(ServerLevel level, Vec3 pos, double r) {
		Vec3 best = null;
		double bestSq = r * r;
		for (Decoy d : DECOYS) {
			if (MoveServer.now >= d.until || !level.dimension().equals(d.level)) continue;
			double sq = pos.distanceToSqr(d.pos);
			if (sq <= bestSq) {
				bestSq = sq;
				best = d.pos;
			}
		}
		return best;
	}

	static void regen(ServerPlayer player, MoveServer.State s) {
		if (s.energy < 100f) {
			s.energy = Math.min(100f, s.energy + (float) (2.0 / 20.0 * Loadout.stat(player, Stat.ENERGY_REGEN)));
		}
		if (MoveServer.now % 10 == 0) sync(player, s);
	}

	static void addEnergy(ServerPlayer player, float amount) {
		MoveServer.State s = MoveServer.state(player);
		s.energy = Math.min(100f, s.energy + amount);
		sync(player, s);
	}

	private static void sync(ServerPlayer player, MoveServer.State s) {
		if (ServerPlayNetworking.canSend(player, EnergyPayload.TYPE)) {
			ServerPlayNetworking.send(player, new EnergyPayload(s.energy));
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
		int cost = outfit.skills[index].cost();
		if (s.energy < cost) return;
		boolean used = outfit == Outfit.NOVICE ? switch (index) {
			case 0 -> smoke(player);
			case 1 -> decoy(player);
			case 2 -> wire(player, s);
			default -> slow(player);
		} : OutfitInit.use(player, outfit, index);
		if (used) {
			s.energy -= cost;
			sync(player, s);
			Anim.play(player, Anim.SKILL, MoveMath.skillTicks(outfit.ordinal(), index), MoveMath.skillClip(outfit.ordinal(), index));
			MoveInit.onAbility.accept(player);
		}
	}

	private static boolean smoke(ServerPlayer player) {
		ServerLevel level = player.level();
		int ticks = (int) Math.round(SMOKE_TICKS * Loadout.stat(player, Stat.SMOKE_TIME));
		SMOKES.add(new Zone(player.getUUID(), level.dimension(), player.position(), MoveServer.now + ticks));
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6f, 0.8f);
		return true;
	}

	private static boolean slow(ServerPlayer player) {
		ServerLevel level = player.level();
		SLOWS.add(new Zone(player.getUUID(), level.dimension(), player.position(), MoveServer.now + SLOW_TICKS));
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.8f, 0.6f);
		return true;
	}

	private static boolean decoy(ServerPlayer player) {
		ServerLevel level = player.level();
		ArmorStand stand = new ArmorStand(level, player.getX(), player.getY(), player.getZ());
		stand.setYRot(player.getYRot());
		stand.setShowArms(true);
		stand.setNoBasePlate(true);
		stand.setInvulnerable(true);
		stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
		stand.setCustomName(Component.literal("おとり人形"));
		stand.addTag(DECOY_TAG);
		LIVE_DECOYS.add(stand.getUUID());
		if (!level.addFreshEntity(stand)) {
			LIVE_DECOYS.remove(stand.getUUID());
			return false;
		}
		// おとりは1人1体
		removeDecoys(player.getUUID());
		DECOYS.add(new Decoy(player.getUUID(), stand, level.dimension(), player.position(), MoveServer.now + DECOY_TICKS));
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_STAND_PLACE, SoundSource.PLAYERS, 1.0f, 1.0f);
		return true;
	}

	private static boolean wire(ServerPlayer player, MoveServer.State s) {
		if (player.isPassenger()) return false;
		ServerLevel level = player.level();
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(amaguri.karakuri.Aim.dir(player).scale(WIRE_RANGE));
		BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		if (hit.getType() == HitResult.Type.MISS) return false;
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
		Vec3 line = target.subtract(eye);
		for (int i = 1; i <= 20; i++) {
			Vec3 p = eye.add(line.scale(i / 20.0));
			level.sendParticles(ParticleTypes.CRIT, p.x, p.y - 0.3, p.z, 1, 0, 0, 0, 0);
		}
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 1.0f, 0.8f);
		return true;
	}

	static void tick(MinecraftServer server) {
		if (!ORPHANS.isEmpty()) {
			for (Entity e : ORPHANS) e.discard();
			ORPHANS.clear();
		}
		long now = MoveServer.now;
		SMOKES.removeIf(z -> now >= z.until);
		SLOWS.removeIf(z -> now >= z.until);
		DECOYS.removeIf(d -> {
			if (now < d.until && !d.stand.isRemoved()) return false;
			discard(d);
			return true;
		});
		if (now % 4 != 0) return;
		for (Zone z : SMOKES) {
			ServerLevel level = server.getLevel(z.level);
			if (level != null) level.sendParticles(ParticleTypes.LARGE_SMOKE, z.center.x, z.center.y + 1.2, z.center.z, 60, 1.8, 0.8, 1.8, 0.01);
		}
		for (Zone z : SLOWS) {
			ServerLevel level = server.getLevel(z.level);
			if (level == null) continue;
			for (int i = 0; i < 24; i++) {
				double a = Math.PI * 2 * i / 24;
				level.sendParticles(ParticleTypes.END_ROD, z.center.x + Math.cos(a) * SLOW_RADIUS, z.center.y + 0.2,
					z.center.z + Math.sin(a) * SLOW_RADIUS, 1, 0, 0, 0, 0);
			}
		}
	}

	private static void discard(Decoy d) {
		LIVE_DECOYS.remove(d.stand.getUUID());
		if (!d.stand.isRemoved()) d.stand.discard();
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
		SMOKES.removeIf(z -> z.owner.equals(owner));
		SLOWS.removeIf(z -> z.owner.equals(owner));
	}

	static void clearAll() {
		for (Decoy d : DECOYS) discard(d);
		DECOYS.clear();
		LIVE_DECOYS.clear();
		ORPHANS.clear();
		SMOKES.clear();
		SLOWS.clear();
	}
}

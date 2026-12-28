package amaguri.karakuri.weapon;

import amaguri.karakuri.Weapon;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 帯・玉・糸・豆の共通部分。演出の送り先と、少し遅れて鳴る音。サーバースレッド専用。 */
final class Arts {
	private static final double SEEN = 72;

	private record Note(long at, ResourceKey<Level> level, Vec3 pos, SoundEvent sound, float volume, float pitch) {}

	private static final List<Note> NOTES = new ArrayList<>();
	private static int serial;
	private static MinecraftServer server;

	private Arts() {}

	/** 玉と豆の番号。 */
	static int id() {
		return serial = serial + 1 & 0x3FFFFFFF;
	}

	static void send(ServerLevel level, Vec3 at, Weapon w, int kind, int id, int a, int b, Vec3 from, Vec3 to) {
		ArtPayload payload = new ArtPayload(w.ordinal(), kind, id, a, b, from, to);
		for (ServerPlayer p : level.players()) if (p.position().distanceToSqr(at) < SEEN * SEEN) send(p, payload);
	}

	static void send(ServerPlayer p, ArtPayload payload) {
		if (p.connection != null && ServerPlayNetworking.canSend(p, ArtPayload.TYPE)) ServerPlayNetworking.send(p, payload);
	}

	/** 今も技を続けられる持ち主。死亡・観戦・切断・別の次元なら null。 */
	static ServerPlayer owner(MinecraftServer server, UUID id, ResourceKey<Level> level) {
		ServerPlayer p = server.getPlayerList().getPlayer(id);
		return p == null || !p.isAlive() || p.isSpectator() || !p.level().dimension().equals(level) ? null : p;
	}

	/** 動いているサーバーの、その次元。無ければ null。 */
	static ServerLevel level(ResourceKey<Level> level) {
		return server == null || level == null ? null : server.getLevel(level);
	}

	static ServerPlayer player(UUID id) {
		return server == null ? null : server.getPlayerList().getPlayer(id);
	}

	static void later(long at, ServerLevel level, Vec3 pos, SoundEvent sound, float volume, float pitch) {
		if (NOTES.size() < 64) NOTES.add(new Note(at, level.dimension(), pos, sound, volume, pitch));
	}

	static void tick(MinecraftServer running, long now) {
		server = running;
		NOTES.removeIf(n -> {
			if (now < n.at) return false;
			ServerLevel level = server.getLevel(n.level);
			if (level != null) Combat.sound(level, n.pos, n.sound, n.volume, n.pitch);
			return true;
		});
		Beams.tick(server, now);
		Flyers.tick(server);
		Kendama.tick(server, now);
		Webs.tick(server, now);
		Beans.tick(server, now);
	}

	/** この怪盗が残した物を全部片付ける。 */
	static void clear(UUID id) {
		Beams.clear(id);
		Flyers.clear(id);
		Kendama.clear(id);
		Webs.clear(id);
		Beans.clear(id);
	}

	static void clearAll() {
		server = null;
		NOTES.clear();
		Beams.clearAll();
		Flyers.clearAll();
		Kendama.clearAll();
		Webs.clearAll();
		Beans.clearAll();
	}
}

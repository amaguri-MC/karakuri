package amaguri.karakuri.lootclient;

import amaguri.karakuri.loot.LootKind;
import amaguri.karakuri.loot.LootPickupPayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** 画面の右端の「+体力」などの小さな知らせ。 */
final class LootHud implements HudElement {
	private static final long SHOW_MS = 1800;

	private static final class Note {
		LootKind kind;
		int amount;
		long born;
	}

	private static final List<Note> NOTES = new ArrayList<>();

	static void add(LootPickupPayload p) {
		LootKind kind = LootKind.byIndex(p.kind());
		long now = System.currentTimeMillis();
		Note note = null;
		// 続けて拾った同じ物はまとめる
		for (Note n : NOTES) if (n.kind.jaName.equals(kind.jaName) && now - n.born < 900) note = n;
		if (note == null) {
			note = new Note();
			note.kind = kind;
			NOTES.add(note);
			if (NOTES.size() > 5) NOTES.remove(0);
		}
		note.amount += p.amount();
		note.born = now;
		sound(kind);
	}

	private static void sound(LootKind kind) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		if (kind.heal()) {
			play(mc, SoundEvents.NOTE_BLOCK_CHIME.value(), 0.6f, kind == LootKind.HEAL_L ? 1.0f : 1.3f);
		} else if (kind.energy()) {
			play(mc, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, kind == LootKind.ENERGY_L ? 1.0f : 1.4f);
		} else if (kind == LootKind.OIL) {
			play(mc, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.4f, 0.7f);
		} else {
			play(mc, SoundEvents.NOTE_BLOCK_BELL.value(), 0.8f, 1.6f);
		}
	}

	private static void play(Minecraft mc, net.minecraft.sounds.SoundEvent s, float volume, float pitch) {
		mc.level.playLocalSound(mc.player.getX(), mc.player.getY() + 1, mc.player.getZ(), s, SoundSource.PLAYERS, volume, pitch, false);
	}

	static void clear() {
		NOTES.clear();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		NOTES.removeIf(n -> now - n.born >= SHOW_MS);
		if (mc.player == null || mc.gui.hud.isHidden()) return;
		int y = (int) (g.guiHeight() * 0.56f);
		for (Note n : NOTES) {
			long age = now - n.born;
			float in = Math.min(1, age / 120f);
			int alpha = (int) (255 * Math.min(1, (SHOW_MS - age) / 300f));
			if (alpha < 8) continue;
			String text = "+" + n.kind.jaName + " " + n.amount;
			int w = mc.font.width(text) + 16;
			int x = g.guiWidth() - 6 - w + (int) ((1 - in) * 20);
			g.fill(x, y - 3, x + w, y + 11, (alpha * 150 / 255) << 24 | 0x1E140C);
			g.fill(x + w - 2, y - 3, x + w, y + 11, alpha << 24 | n.kind.color);
			g.fill(x + 4, y + 2, x + 8, y + 6, alpha << 24 | n.kind.color);
			g.fill(x + 5, y + 1, x + 7, y + 7, alpha << 24 | n.kind.color);
			g.text(mc.font, text, x + 11, y, alpha << 24 | 0xFFF4DC, true);
			y += 16;
		}
	}
}

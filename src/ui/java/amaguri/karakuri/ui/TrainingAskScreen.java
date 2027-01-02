package amaguri.karakuri.ui;

import amaguri.karakuri.net.TrainingPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** 「稽古場へ行く？」の誘い。初めて船に来た時と、船の稽古場の入口で開く。 */
final class TrainingAskScreen extends Screen {
	private int x, y, w;

	TrainingAskScreen() {
		super(Component.literal("稽古場"));
	}

	@Override
	protected void init() {
		w = Math.min(230, width - 16);
		x = (width - w) / 2;
		y = Math.max(4, (height - 108) / 2);
		addRenderableWidget(Button.builder(Component.literal("行く"), b -> {
			ClientPlayNetworking.send(new TrainingPayload(0));
			Draw.sound(SoundEvents.NOTE_BLOCK_BELL, 1f);
			onClose();
		}).bounds(width / 2 - 92, y + 80, 88, 20).build());
		addRenderableWidget(Button.builder(Component.literal("あとで"), b -> onClose())
			.bounds(width / 2 + 4, y + 80, 88, 20).build());
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		g.fill(0, 0, width, height, 0xB0100A06);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		Draw.paper(g, x, y, w, 108);
		Draw.centered(g, "稽古場へ行く？", x + w / 2f, y + 8, w - 16, 1.5f, Draw.RED);
		g.fill(x + 10, y + 24, x + w - 10, y + 25, Draw.BRASS);
		Draw.wrapped(g, "密偵の技を体で覚える舞台裏の稽古。6〜8分、慣れた人は飛ばせる。", x + 10, y + 29, w - 20, 3, Draw.INK);
		Draw.centered(g, "初めて終えると 油60と歯車2個", x + w / 2f, y + 64, w - 16, 1f, Draw.INK_SOFT);
		super.extractRenderState(g, mx, my, partial);
	}
}

package amaguri.karakuri.hackclient;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** パズルごとの描画と操作。座標は機械（304×216）の中のもの。 */
interface HackView {
	/** 説明の行（0と1）。 */
	String help(int line);

	/** 下の操作の案内。 */
	String controls();

	void draw(GuiGraphicsExtractor g, double mx, double my, float dt, long now);

	void click(double x, double y, int button);

	default void release(double x, double y, int button) {}

	default void scroll(boolean up) {}

	boolean key(int key);
}

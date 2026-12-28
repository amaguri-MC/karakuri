package amaguri.karakuri.outfitclient;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** PuppetData の表から人形のモデルを組む。 */
final class PuppetMeshes {
	private PuppetMeshes() {}

	/** 表の箱の種類。box=体、glow=いつも光る面（炎・行灯の紙・硝子）、lit=道具を使うと光る所、clear=透ける所。 */
	static final String[] KINDS = {"box", "glow", "lit", "clear"};
	static final int BOX = 0, GLOW = 1, LIT = 2, CLEAR = 3;

	/** その種類の箱を持つ人形か。 */
	static boolean has(int outfit, int kind) {
		return PuppetData.TABLE[outfit].contains("\n" + KINDS[kind] + " ");
	}

	/** 1種類の箱だけのモデル。骨組みはどれも同じ。 */
	static LayerDefinition create(int outfit, int kind) {
		MeshDefinition mesh = new MeshDefinition();
		Map<String, PartDefinition> parts = new HashMap<>();
		String[] head = null;
		CubeListBuilder cubes = null;
		for (String line : (PuppetData.TABLE[outfit].strip() + "\npart end").split("\n")) {
			String[] w = line.strip().split("\\s+");
			if (w[0].equals("part")) {
				if (head != null) {
					PartDefinition parent = head[2].equals("-") ? mesh.getRoot() : parts.get(head[2]);
					parts.put(head[1], parent.addOrReplaceChild(head[1], cubes,
						PartPose.offsetAndRotation(f(head[3]), f(head[4]), f(head[5]), f(head[6]), f(head[7]), f(head[8]))));
				}
				head = w;
				cubes = CubeListBuilder.create();
			} else if (w[0].equals(KINDS[kind])) {
				cubes.texOffs(Integer.parseInt(w[1]), Integer.parseInt(w[2]))
					.addBox(f(w[3]), f(w[4]), f(w[5]), f(w[6]), f(w[7]), f(w[8]));
			}
		}
		return LayerDefinition.create(mesh, PuppetData.SIZE[outfit][0] / PuppetData.SCALE, PuppetData.SIZE[outfit][1] / PuppetData.SCALE);
	}

	private static float f(String s) {
		return Float.parseFloat(s);
	}
}

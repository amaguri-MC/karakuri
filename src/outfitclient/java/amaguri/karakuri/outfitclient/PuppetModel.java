package amaguri.karakuri.outfitclient;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** 人形のモデル。描画は後回しで呼ばれるので、1体ごとに計算済みの姿勢を受け取って写すだけにする。 */
final class PuppetModel extends Model<PuppetModel.Frame> {
	/** 1体の1コマ分。bones は PuppetRig.BONES の順。 */
	record Frame(double[][] bones, PuppetSway.In sway) {}

	private final ModelPart[] bones = new ModelPart[PuppetRig.BONES.length];
	private final Map<String, ModelPart> small = new HashMap<>();

	PuppetModel(ModelPart root) {
		super(root, RenderTypes::entityCutout);
		for (int i = 0; i < bones.length; i++) {
			bones[i] = root.getChild(PuppetRig.BONES[i]);
			collect(bones[i]);
		}
	}

	private void collect(ModelPart parent) {
		for (String name : PuppetSway.PARTS) {
			if (!parent.hasChild(name)) continue;
			ModelPart part = parent.getChild(name);
			small.put(name, part);
			collect(part);
		}
	}

	@Override
	public void setupAnim(Frame f) {
		super.setupAnim(f);
		for (int i = 0; i < bones.length; i++) {
			double[] b = f.bones[i];
			bones[i].setPos((float) b[0], (float) b[1], (float) b[2]);
			bones[i].setRotation((float) b[3], (float) b[4], (float) b[5]);
		}
		PuppetSway.apply(f.bones, f.sway, (name, x, y, z, rx, ry, rz) -> {
			ModelPart part = small.get(name);
			if (part == null) return;
			part.x += (float) x;
			part.y += (float) y;
			part.z += (float) z;
			part.xRot += (float) rx;
			part.yRot += (float) ry;
			part.zRot += (float) rz;
		});
	}
}

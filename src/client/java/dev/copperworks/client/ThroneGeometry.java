package dev.copperworks.client;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** El trono del Caballero. Sale tal cual del proyecto de Blockbench: no editar a mano. */
final class ThroneGeometry {
	private static final String[] BONES = {
			"throne" };

	private ThroneGeometry() {
	}

	/** Los huesos por nombre. */
	static Map<String, ModelPart> bones(ModelPart root) {
		Map<String, ModelPart> parts = new HashMap<>();
		for (String path : BONES) {
			ModelPart part = root;
			String last = "";
			for (String step : path.split("/")) {
				part = part.getChild(step);
				last = step;
			}
			parts.put(last, part);
		}
		return parts;
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition throne = partdefinition.addOrReplaceChild("throne", CubeListBuilder.create().texOffs(394, 0).addBox(18.0F, -3.0F, -20.0F, 6.0F, 3.0F, 36.0F, new CubeDeformation(0.0F))
		.texOffs(134, 0).addBox(14.0F, -26.0F, -14.0F, 6.0F, 23.0F, 23.0F, new CubeDeformation(0.0F))
		.texOffs(239, 77).addBox(13.5F, -27.5F, -14.5F, 7.0F, 1.5F, 27.0F, new CubeDeformation(0.0F))
		.texOffs(166, 135).addBox(14.5F, -31.0F, -14.0F, 5.0F, 3.5F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(226, 135).addBox(15.5F, -33.0F, -13.0F, 3.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(0, 0).addBox(16.0F, -70.0F, 9.0F, 5.0F, 67.5F, 9.0F, new CubeDeformation(0.0F))
		.texOffs(341, 116).addBox(15.5F, -32.0F, 8.5F, 6.0F, 2.0F, 10.0F, new CubeDeformation(0.0F))
		.texOffs(373, 116).addBox(15.5F, -52.0F, 8.5F, 6.0F, 2.0F, 10.0F, new CubeDeformation(0.0F))
		.texOffs(187, 116).addBox(15.0F, -72.0F, 8.0F, 7.0F, 2.0F, 11.0F, new CubeDeformation(0.0F))
		.texOffs(90, 116).addBox(16.5F, -80.0F, 9.5F, 4.0F, 8.0F, 8.0F, new CubeDeformation(0.0F))
		.texOffs(22, 135).addBox(17.5F, -86.0F, 11.0F, 2.0F, 6.0F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(202, 135).addBox(18.0F, -91.0F, 12.5F, 1.0F, 5.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(469, 116).addBox(9.0F, -71.0F, 10.5F, 6.0F, 7.0F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(138, 135).addBox(10.0F, -77.0F, 11.5F, 4.0F, 6.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(218, 135).addBox(11.5F, -81.0F, 12.5F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(0, 116).addBox(15.0F, -28.5F, -10.0F, 4.5F, 1.0F, 18.0F, new CubeDeformation(0.0F))
		.texOffs(0, 77).addBox(-24.0F, -3.0F, -20.0F, 6.0F, 3.0F, 36.0F, new CubeDeformation(0.0F))
		.texOffs(192, 0).addBox(-20.0F, -26.0F, -14.0F, 6.0F, 23.0F, 23.0F, new CubeDeformation(0.0F))
		.texOffs(307, 77).addBox(-20.5F, -27.5F, -14.5F, 7.0F, 1.5F, 27.0F, new CubeDeformation(0.0F))
		.texOffs(184, 135).addBox(-19.5F, -31.0F, -14.0F, 5.0F, 3.5F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(236, 135).addBox(-18.5F, -33.0F, -13.0F, 3.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(28, 0).addBox(-21.0F, -70.0F, 9.0F, 5.0F, 67.5F, 9.0F, new CubeDeformation(0.0F))
		.texOffs(405, 116).addBox(-21.5F, -32.0F, 8.5F, 6.0F, 2.0F, 10.0F, new CubeDeformation(0.0F))
		.texOffs(437, 116).addBox(-21.5F, -52.0F, 8.5F, 6.0F, 2.0F, 10.0F, new CubeDeformation(0.0F))
		.texOffs(223, 116).addBox(-22.0F, -72.0F, 8.0F, 7.0F, 2.0F, 11.0F, new CubeDeformation(0.0F))
		.texOffs(114, 116).addBox(-20.5F, -80.0F, 9.5F, 4.0F, 8.0F, 8.0F, new CubeDeformation(0.0F))
		.texOffs(36, 135).addBox(-19.5F, -86.0F, 11.0F, 2.0F, 6.0F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(208, 135).addBox(-19.0F, -91.0F, 12.5F, 1.0F, 5.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(0, 135).addBox(-15.0F, -71.0F, 10.5F, 6.0F, 7.0F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(152, 135).addBox(-14.0F, -77.0F, 11.5F, 4.0F, 6.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(222, 135).addBox(-12.5F, -81.0F, 12.5F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(45, 116).addBox(-19.5F, -28.5F, -10.0F, 4.5F, 1.0F, 18.0F, new CubeDeformation(0.0F))
		.texOffs(250, 0).addBox(-18.0F, -3.0F, -20.0F, 36.0F, 3.0F, 36.0F, new CubeDeformation(0.0F))
		.texOffs(60, 135).addBox(-16.0F, -1.5F, -27.0F, 32.0F, 1.5F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(360, 135).addBox(-16.5F, -2.0F, -21.0F, 33.0F, 0.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(141, 77).addBox(-14.0F, -18.0F, -12.0F, 28.0F, 15.0F, 21.0F, new CubeDeformation(0.0F))
		.texOffs(307, 135).addBox(-13.0F, -17.0F, -12.5F, 26.0F, 1.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(375, 77).addBox(-13.0F, -19.5F, -12.0F, 26.0F, 1.5F, 21.0F, new CubeDeformation(0.0F))
		.texOffs(56, 0).addBox(-16.0F, -64.0F, 9.0F, 32.0F, 61.0F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(92, 77).addBox(-12.0F, -58.0F, 8.5F, 24.0F, 36.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(253, 135).addBox(-13.0F, -60.0F, 8.0F, 26.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(84, 77).addBox(12.0F, -58.0F, 8.0F, 1.0F, 37.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(88, 77).addBox(-13.0F, -58.0F, 8.0F, 1.0F, 37.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(293, 116).addBox(-9.0F, -70.0F, 10.0F, 18.0F, 6.0F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(259, 116).addBox(-6.0F, -78.0F, 10.5F, 12.0F, 8.0F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(167, 116).addBox(-3.0F, -88.0F, 11.0F, 6.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(50, 135).addBox(-1.5F, -96.0F, 12.0F, 3.0F, 8.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(214, 135).addBox(-0.5F, -101.0F, 12.5F, 1.0F, 5.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 24.0F, 0.0F));

		return LayerDefinition.create(meshdefinition, 512, 512);
	}
}

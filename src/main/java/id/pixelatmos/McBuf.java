package id.pixelatmos;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

/** Writes effect geometry into a vertex buffer, converting world coordinates to camera-relative ones. */
final class McBuf extends Buf {
	private final PoseStack.Pose pose;
	private final VertexConsumer out;
	private final double camX, camY, camZ;

	McBuf(PoseStack.Pose pose, VertexConsumer out, double camX, double camY, double camZ) {
		this.pose = pose;
		this.out = out;
		this.camX = camX;
		this.camY = camY;
		this.camZ = camZ;
	}

	@Override
	void vertex(double x, double y, double z, int argb) {
		out.addVertex(pose, (float) (x - camX), (float) (y - camY), (float) (z - camZ)).setColor(argb);
	}
}

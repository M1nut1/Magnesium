package dev.magnesium.emf.models.animation.state;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import dev.magnesium.emf.EMFAnimationApi;
import dev.magnesium.emf.models.IEMFModel;
import dev.magnesium.emf.models.parts.EMFModelPartRoot;

public class EMFBipedPose {

    private final PosePart head;
    private final PosePart body;
    private final PosePart leftArm;
    private final PosePart rightArm;
    private final PosePart leftLeg;
    private final PosePart rightLeg;
    private final PosePart root;

    public boolean applyToSubmit = false;

    public EMFBipedPose(HumanoidModel<?> model) {
        this.head = new PosePart(model.head, vanillaInitialPose(model, model.head, "head"));
        this.body = new PosePart(model.body, vanillaInitialPose(model, model.body, "body"));
        this.leftArm = new PosePart(model.leftArm, vanillaInitialPose(model, model.leftArm, "left_arm"));
        this.rightArm = new PosePart(model.rightArm, vanillaInitialPose(model, model.rightArm, "right_arm"));
        this.leftLeg = new PosePart(model.leftLeg, vanillaInitialPose(model, model.leftLeg, "left_leg"));
        this.rightLeg = new PosePart(model.rightLeg, vanillaInitialPose(model, model.rightLeg, "right_leg"));



        this.root = null;

    }

    public void applyTo(HumanoidModel<?> model) {
        boolean cancel = false;
        for (EMFAnimationApi.EMFAnimationHook animationHook : EMFState.animationHooks) {
            boolean wantsToCancel = !animationHook.onBipedPoseCopyStart(this, model, cancel);
            if (wantsToCancel) cancel = true;
        }

        if (!cancel) {
            head.applyTo(model.head, vanillaInitialPose(model, model.head, "head"));
            body.applyTo(model.body, vanillaInitialPose(model, model.body, "body"));
            leftArm.applyTo(model.leftArm, vanillaInitialPose(model, model.leftArm, "left_arm"));
            rightArm.applyTo(model.rightArm, vanillaInitialPose(model, model.rightArm, "right_arm"));
            leftLeg.applyTo(model.leftLeg, vanillaInitialPose(model, model.leftLeg, "left_leg"));
            rightLeg.applyTo(model.rightLeg, vanillaInitialPose(model, model.rightLeg, "right_leg"));



        }

        boolean finalCancel = cancel;
        EMFState.animationHooks.forEach(hook -> hook.onBipedPoseCopyEnd(this, model, finalCancel));
    }

    /**
     * The vanilla default pose of a part, ignoring any jem changes.
     * <p>
     * The source model and the target model (e.g. an armor model) do not always share the same vanilla pivots,
     * e.g. in 26.1+ the baby zombie body mesh and the baby armor mesh are entirely different meshes.
     * Used to carry the vanilla pivot difference between the two models over when copying positions.
     */
    private static PartPose vanillaInitialPose(HumanoidModel<?> model, ModelPart part, String name) {
        if (model instanceof IEMFModel emfModel && emfModel.emf$isEMFModel()) {
            EMFModelPartRoot root = emfModel.emf$getEMFRootModel();
            if (root != null && root.vanillaRoot != null && root.vanillaRoot.hasChild(name)) {
                return root.vanillaRoot.getChild(name).getInitialPose();
            }
        }
        return part.getInitialPose();
    }

    private static float poseX(PartPose pose) {



        return pose.x;

    }

    private static float poseY(PartPose pose) {



        return pose.y;

    }

    private static float poseZ(PartPose pose) {



        return pose.z;

    }

    private static class PosePart {
        private final float xRot;
        private final float yRot;
        private final float zRot;

        private final float x;
        private final float y;
        private final float z;

        private final float xScale;
        private final float yScale;
        private final float zScale;

        // vanilla default pose of the source part, null to copy the position as is
        private final PartPose sourceVanillaPose;

        PosePart(ModelPart modelPart, PartPose sourceVanillaPose) {
            this.sourceVanillaPose = sourceVanillaPose;

            this.xRot = modelPart.xRot;
            this.yRot = modelPart.yRot;
            this.zRot = modelPart.zRot;

            this.x = modelPart.x;
            this.y = modelPart.y;
            this.z = modelPart.z;

            this.xScale = modelPart.xScale;
            this.yScale = modelPart.yScale;
            this.zScale = modelPart.zScale;
        }

        private void applyTo(ModelPart modelPart, PartPose targetVanillaPose) {
            modelPart.xRot = this.xRot;
            modelPart.yRot = this.yRot;
            modelPart.zRot = this.zRot;

            if (sourceVanillaPose != null && targetVanillaPose != null) {
                // Offset by the difference in vanilla pivots between the source and target models,
                // e.g. the 26.1+ baby zombie armor mesh has different pivots to the baby zombie body mesh
                modelPart.x = this.x + poseX(targetVanillaPose) - poseX(sourceVanillaPose);
                modelPart.y = this.y + poseY(targetVanillaPose) - poseY(sourceVanillaPose);
                modelPart.z = this.z + poseZ(targetVanillaPose) - poseZ(sourceVanillaPose);
            } else {
                modelPart.x = this.x;
                modelPart.y = this.y;
                modelPart.z = this.z;
            }

            modelPart.xScale = this.xScale;
            modelPart.yScale = this.yScale;
            modelPart.zScale = this.zScale;
        }
    }
}

package dev.magnesium.emf.models.parts;

import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.client.renderer.*;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import dev.magnesium.emf.EMF;
import dev.magnesium.emf.config.EMFConfig;
import dev.magnesium.emf.mod_compat.IrisShadowPassDetection;
import dev.magnesium.emf.models.animation.EMFAttachment;
import dev.magnesium.emf.models.animation.math.EMFMath;
import dev.magnesium.emf.models.animation.state.EMFState;
import dev.magnesium.emf.utils.EMFUtils;
import dev.magnesium.emf.utils.IEMFCuboidDataSupplier;
import dev.magnesium.etf.ETF;
import dev.magnesium.etf.features.state.ETFState;
import dev.magnesium.etf.features.texture_handlers.ETFTexture;
import dev.magnesium.etf.utils.ETFUtils2;
import dev.magnesium.etf.utils.ETFVertexConsumer;




import net.minecraft.util.FastColor;







import java.util.*;
import java.util.function.Consumer;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

import static dev.magnesium.etf.ETF.EYES_FEATURE_LIGHT_VALUE;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.magnesium.etf.utils.URenderTypeToVertexConsumer;

public abstract class EMFModelPart extends ModelPart {
    public ResourceLocation textureOverride;
//    protected long lastTextureOverride = -1L;

    public boolean isSetByAnimation = false;

    private final EMFModelPartRoot root;

    public EMFModelPartRoot getRoot() {
        return root;
    }

    public EMFModelPart(List<Cube> cuboids, Map<String, ModelPart> children, EMFModelPartRoot root) {
        super(cuboids, children);

        // re assert children and cuboids as modifiable
        // required for sodium post 0.5.4
        // this should not cause issues as emf does not allow these model parts to pass through sodium's unique renderer
        this.cubes = new ArrayList<>(cuboids);
        this.children = new HashMap<>(children);
        this.root = root;
    }

    protected @Nullable Consumer<PoseStack> getAttachmentPositioner(EMFAttachment.Type type) {
        for (ModelPart p : children.values()) {
            if (p instanceof EMFModelPart part) {
                var subConsumer = part.getAttachmentPositioner(type); // Only a part with the correct attachment will end this deep search
                if (subConsumer != null) {
                    return (stack) -> {
                        // Add this 'parent' to the cumulative stack transformation started by the child, and send it up the chain
                        this.translateAndRotate(stack);
                        subConsumer.accept(stack);
                    };
                }
            }
        }
        return null;
    }

    @Override
    public void render(final PoseStack matrices, final VertexConsumer vertices, final int light, final int overlay,



                       float red, float green, float blue, float alpha

    ) {
        try {
            if (ETFState.currentModelPartDepth != 0) {
                renderWithTextureOverride(matrices, vertices, light, overlay,



                        red, green, blue, alpha

                );
                return;
            }

            // This is the top level render

            var choice = EMF.config().getConfig().getRenderModeFor(EMFState.state());

            // Normal render
            if (choice == EMFConfig.RenderModeChoice.NORMAL) {
                renderWithTextureOverride(matrices, vertices, light, overlay,



                        red, green, blue, alpha

                );
                return;
            }

            // We want debug rendering but can we?

            // Check if only render debug when hovered
            if (EMF.config().getConfig().onlyDebugRenderOnHover && !EMFMath.isClientHovered()) {
                renderWithTextureOverride(matrices, vertices, light, overlay,



                        red, green, blue, alpha

                );
                return;
            }

            // Now lets debug render

            if (choice.allowsRegularDraw()) {
                renderWithTextureOverride(matrices, vertices, light, overlay,



                        red, green, blue, alpha

                );
            }

            // the debug lines are depth tested, so they must not be requested in the outline pass (it has no depth target)
            boolean isOutlinePass = vertices instanceof ETFVertexConsumer etfConsumer
                    && etfConsumer.etf$getRenderLayer() != null
                    && etfConsumer.etf$getRenderLayer().isOutline();
            if (!isOutlinePass) switch (choice) {
                case LINES ->{
                    if (vertices instanceof ETFVertexConsumer etfVertexConsumer) {
                        URenderTypeToVertexConsumer provider = etfVertexConsumer.etf$getProvider();
                        if (provider != null)
                            renderBoxes(matrices, provider.getBuffer(lines()), 1f);
                    }
                }
                case LINES_AND_TEXTURE -> {
                    if (vertices instanceof ETFVertexConsumer etfVertexConsumer) {
                        URenderTypeToVertexConsumer provider = etfVertexConsumer.etf$getProvider();
                        if (provider != null)
                            renderBoxes(matrices, provider.getBuffer(lines()), 1f);
                    }
                }
                case LINES_AND_TEXTURE_FLASH -> {
                    if (vertices instanceof ETFVertexConsumer etfVertexConsumer) {
                        URenderTypeToVertexConsumer provider = etfVertexConsumer.etf$getProvider();
                        if (provider != null) {
                            float flash = (Mth.sin(System.currentTimeMillis() / 1000f) + 1) / 2f;
                            renderBoxes(matrices, provider.getBuffer(lines()), flash);
                        }
                    }
                }
                case NONE -> {
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private RenderType lines() {



        return RenderType.lines();

    }

    private void renderDebugTinted(final PoseStack matrices, final VertexConsumer vertices, final int light, final int overlay,



                                   float red, float green, float blue, float alpha

    ) {
        float flash = Math.abs(Mth.sin(System.currentTimeMillis() / 1000f));

















        renderWithTextureOverride(matrices, vertices, light, overlay, flash, green, flash, alpha);

    }

    void renderWithTextureOverride(PoseStack matrices, VertexConsumer vertices, int light, int overlay,



                                   float red, float green, float blue, float alpha

    ) {
        if (textureOverride == null || (EMFState.isLayerPhase && getRoot().isMainModel)) {
            // || lastTextureOverride == EMFManager.getInstance().entityRenderCount // prevents texture overrides carrying over into feature renderers that reuse the base model
            //normal vertex consumer
            renderLikeETF(matrices, vertices, light, overlay,



                    red, green, blue, alpha

            );
        } else if (light != EYES_FEATURE_LIGHT_VALUE // this is only the case for EyesFeatureRenderer
                && !ETFState.isIsInSpecialRenderOverlayPhase() //do not allow new etf emissive rendering here
                //&& vertices instanceof ETFVertexConsumer etfVertexConsumer
        ) { //can restore to previous render layer

            // check if need to skip due to being in iris shadow pass
            // fixed weird bug with certain texture overrides rendering in first person as though from the sun's POV
            // downside is incorrect shadows for some model parts :/
            //todo triple check it is only block entities, I so far cannot recreate the bug for regular mobs
            var state = EMFState.state();
            if ((state != null && state.isBlockEntity())
                    && ETF.IRIS_DETECTED && IrisShadowPassDetection.getInstance().inShadowPass()) {
                //skip texture override
                renderLikeETF(matrices, vertices, light, overlay,



                        red, green, blue, alpha

                );
                return;
            }

            if (vertices instanceof ETFVertexConsumer etfVertexConsumer) {
                // if the texture override is the same as the current texture, render as normal
                var etfTextureTest = etfVertexConsumer.etf$getETFTexture();
                if (etfTextureTest != null && etfTextureTest.thisIdentifier.equals(textureOverride)) {
                    renderLikeETF(matrices, vertices, light, overlay,



                            red, green, blue, alpha

                    );
                    return;
                }

                RenderType originalLayer = etfVertexConsumer.etf$getRenderLayer();
                if (originalLayer == null) return;

                URenderTypeToVertexConsumer provider = etfVertexConsumer.etf$getProvider();
                if (provider == null) return;

                RenderType layerModified = EMFState.getLayerFromRecentFactoryOrETFOverrideOrTranslucent(textureOverride);
                if (originalLayer.isOutline()) {
                    // the outline pass must only receive outline layers, the regular layers are depth tested and the
                    // outline pass has no depth target (null pipeline crash on vulkan), so outline the override texture
                    layerModified = layerModified.outline().orElseGet(() ->



                            RenderType

                                    .outline(textureOverride));
                }








                renderTextureOverrideWithoutReset(provider, layerModified, matrices, light, overlay,



                        red, green, blue, alpha

                );

                //reset render settings
                provider.getBuffer(originalLayer);
            }else{
                // No ETF provider means we can't know which buffer source the caller's consumer belongs to.
                // Requesting the override layer from some other source either invalidates the caller's in-progress
                // builder, or puts the geometry in a batch drawn at the wrong time/pass, so skip the override instead.
                renderLikeETF(matrices, vertices, light, overlay,



                        red, green, blue, alpha

                );
            }
        }
        //else cancel out render
    }








    private void renderTextureOverrideWithoutReset(URenderTypeToVertexConsumer provider, RenderType layerModified, PoseStack matrices, int light, int overlay,



                                                   float red, float green, float blue, float alpha

    ){
        VertexConsumer newConsumer = provider.getBuffer(layerModified);

        renderLikeVanilla(matrices, newConsumer, light, overlay,



                red, green, blue, alpha

        );

        // no emissive or enchanted overlays in the outline pass
        if (!layerModified.isOutline() && newConsumer instanceof ETFVertexConsumer newETFConsumer) {
            ETFTexture etfTexture = newETFConsumer.etf$getETFTexture();
            if (etfTexture == null) return;
            ETFUtils2.RenderMethodForOverlay renderMethodForOverlay = (prov, ligh) -> renderLikeVanilla(matrices, prov, ligh, overlay,



                    red, green, blue, alpha

            );
            ETFUtils2.renderEmissive(etfTexture, provider, renderMethodForOverlay);
            ETFUtils2.renderEnchanted(etfTexture, provider, light, renderMethodForOverlay);
        }
    }

    //required for sodium 0.5.4+
    void renderLikeVanilla(PoseStack matrices, VertexConsumer vertices, int light, int overlay,



                           float red, float green, float blue, float alpha

    ) {
        if (this.visible) {
            if (!cubes.isEmpty() || !children.isEmpty()) {

                final boolean recycling = EMFPoseStackRecycling.begin(matrices);

                matrices.pushPose();
                try {
                    this.translateAndRotate(matrices);
                    if (!this.skipDraw && !cubes.isEmpty()) {
                        this.compile(matrices.last(), vertices, light, overlay,



                                red, green, blue, alpha

                        );
                    }

                    for (ModelPart modelPart : children.values()) {
                        modelPart.render(matrices, vertices, light, overlay,



                                red, green, blue, alpha

                        );
                    }
                } finally {
                    matrices.popPose();

                    if (recycling) {
                        EMFPoseStackRecycling.end(matrices);
                    }

                }
            }
        }
    }






















































    //mimics etf model part mixins which can no longer be relied on due to sodium 0.5.5
    void renderLikeETF(PoseStack matrices, VertexConsumer vertices, int light, int overlay,



                       float red, float green, float blue, float alpha

    ) {






        //etf ModelPartMixin copy
        ETFState.currentModelPartDepth++;

        try {
            renderLikeVanilla(matrices, vertices, light, overlay,



                    red, green, blue, alpha

            );
        } catch (RuntimeException e) {
            // keep the depth balanced
            if (ETFState.currentModelPartDepth != 1) {
                ETFState.currentModelPartDepth--;
            } else {
                ETFState.currentModelPartDepth = 0;
            }
            throw e;
        }

        //etf ModelPartMixin copy
        if (ETFState.currentModelPartDepth != 1) {
            ETFState.currentModelPartDepth--;
        } else try {
            //top level model so try special rendering
            if (ETFState.isStateActive()
                    && vertices instanceof ETFVertexConsumer etfVertexConsumer) {
                ETFTexture texture = etfVertexConsumer.etf$getETFTexture();
                //is etf texture not null and does it special render?
                if (texture != null && (texture.isEmissive() || texture.isEnchanted())) {
                    URenderTypeToVertexConsumer provider = etfVertexConsumer.etf$getProvider();
                    //very important this is captured before doing the special renders as they can potentially modify
                    //the same ETFVertexConsumer down stream
                    RenderType layer = etfVertexConsumer.etf$getRenderLayer();
                    //are these render required objects valid?
                    //no overlays in the outline pass, they are depth tested and it has no depth target
                    if (provider != null && layer != null && !layer.isOutline()) {
                        //attempt special renders as eager OR checks
                        ETFUtils2.RenderMethodForOverlay renderMethodForOverlay = (prov, ligh) -> renderLikeVanilla(matrices, prov, ligh, overlay,



                                red, green, blue, alpha

                        );
                        if (ETFUtils2.renderEmissive(texture, provider, renderMethodForOverlay) |
                                ETFUtils2.renderEnchanted(texture, provider, light, renderMethodForOverlay)) {
                            //reset render layer stuff behind the scenes if special renders occurred
                            //this will also return ETFVertexConsumer held data to normal if the same ETFVertexConsumer
                            //was previously affected by a special render
                            provider.getBuffer(layer);
                        }
                    }
                }
            }
        } finally {
            //ensure model count is reset
            ETFState.currentModelPartDepth = 0;
        }
    }

    public void renderBoxes(PoseStack matrices, VertexConsumer vertices, float alpha) {
        if (this.visible) {
            if (!cubes.isEmpty() || !children.isEmpty()) {
                matrices.pushPose();
                try {
                    this.translateAndRotate(matrices);
                    if (!this.skipDraw) {
                        for (Cube cuboid : cubes) {
                            AABB box = new AABB(cuboid.minX / 16, cuboid.minY / 16, cuboid.minZ / 16, cuboid.maxX / 16, cuboid.maxY / 16, cuboid.maxZ / 16);

                            var adds = ((IEMFCuboidDataSupplier) cuboid).emf$getSizeAdd();
                            if (adds != null) {
                                if (adds[0] != 0 || adds[1] != 0 || adds[2] != 0) {
                                    box = box.inflate(adds[0] / 16, adds[1] / 16, adds[2] / 16);
                                }
                            }
                            box = box.inflate(0.0001);

                            var col = debugBoxColor();







                            LevelRenderer.renderLineBox(matrices, vertices, box, col[0], col[1], col[2], alpha);

                        }
                    }
                    for (ModelPart modelPart : children.values()) {
                        if (modelPart instanceof EMFModelPart emf)
                            emf.renderBoxes(matrices, vertices, alpha);
                    }
                } finally {
                    matrices.popPose();
                }
            }
        }
    }

    protected abstract float[] debugBoxColor();

    //required for sodium pre 0.5.4
    // overrides to circumvent sodium optimizations that mess with custom uv quad creation and swapping out cuboids
    @Override
    public void compile(final PoseStack.Pose pose, final VertexConsumer vertexConsumer, final int i, final int j,



                        float red, float green, float blue, float alpha

    ) {
        //this is a copy of the vanilla renderCuboids() method



            for (Cube cuboid : cubes) {

                if (cuboid.getClass() == Cube.class
                        && EMFSodiumVertexWriter.write(cuboid.polygons, pose, vertexConsumer, i, j, red, green, blue, alpha)) {
                    continue;
                }

                cuboid.compile(pose, vertexConsumer, i, j,



                        red, green, blue, alpha

                );
            }





    }

    public String simplePrintChildren(int depth) {
        StringBuilder mapper = new StringBuilder();
        mapper.append("\n  | ");
        mapper.append("- ".repeat(Math.max(0, depth)));
        mapper.append(this.toStringShort());
        for (ModelPart child :
                children.values()) {
            if (child instanceof EMFModelPart emf) {
                mapper.append(emf.simplePrintChildren(depth + 1));
            }
        }
        return mapper.toString();
    }

    public String toStringShort() {
        return toString();
    }


    @Override
    public String toString() {
        return "generic emf part";
    }


    //    private static int indent = 0;
    public ModelPart getVanillaModelPartsOfCurrentState() {
//        indent++;
        Map<String, ModelPart> children = new HashMap<>();
        for (Map.Entry<String, ModelPart> child :
                this.children.entrySet()) {
            if (child.getValue() instanceof EMFModelPart emf) {
                children.put(child.getKey(), emf.getVanillaModelPartsOfCurrentState());
            }
        }

        List<Cube> finalCubes;
        if (cubes.isEmpty()) {
            finalCubes = List.of(new Cube(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, false, 0, 0, Set.of()));
        } else {
            finalCubes = cubes;
        }

        ModelPart part = new ModelPart(finalCubes, children);
        part.setInitialPose(getInitialPose());
        part.xRot = xRot;
        part.zRot = zRot;
        part.yRot = yRot;
        part.z = z;
        part.y = y;
        part.x = x;
        part.xScale = xScale;
        part.yScale = yScale;
        part.zScale = zScale;

        return part;
    }

    public HashMap<String, EMFModelPart> getAllChildPartsAsAnimationMap(String prefixableParents, int variantNum, Map<String, String> optifinePartNameMap) {
        if (this instanceof EMFModelPartRoot root)
            root.setVariantStateTo(variantNum);

        HashMap<String, EMFModelPart> mapOfAll = new HashMap<>();

        for (ModelPart part : children.values()) {
            if (part instanceof EMFModelPart emfPart) {
                String thisKey = "NULL_KEY_NAME";
                boolean addThis = false;

                if (part instanceof EMFModelPartCustom partCustom) {
                    thisKey = partCustom.id;
                    addThis = true;
                } else if (part instanceof EMFModelPartVanilla partVanilla) {
                    thisKey = partVanilla.name;
                    addThis = partVanilla.isOptiFinePartSpecified;
                }

                for (Map.Entry<String, String> entry : optifinePartNameMap.entrySet()) {
                    if (entry.getValue().equals(thisKey)) {
                        thisKey = entry.getKey();
                        break;
                    }
                }

                if (addThis) {
                    //put if absent so the first part with that id is the one referenced
                    mapOfAll.putIfAbsent(thisKey, emfPart);
                    if (prefixableParents.isBlank()) {
                        mapOfAll.putAll(emfPart.getAllChildPartsAsAnimationMap(thisKey, variantNum, optifinePartNameMap));
                    } else {
                        mapOfAll.putIfAbsent(prefixableParents + ':' + thisKey, emfPart);
                        mapOfAll.putAll(emfPart.getAllChildPartsAsAnimationMap(prefixableParents + ':' + thisKey, variantNum, optifinePartNameMap));
                    }
                } else {
                    mapOfAll.putAll(emfPart.getAllChildPartsAsAnimationMap(prefixableParents, variantNum, optifinePartNameMap));
                }

            }

        }
        return mapOfAll;
    }

}

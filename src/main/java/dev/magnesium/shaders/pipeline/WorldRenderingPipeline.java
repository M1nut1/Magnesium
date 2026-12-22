package dev.magnesium.shaders.pipeline;

import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import dev.magnesium.shaders.compat.dh.DHCompat;
import dev.magnesium.shaders.features.FeatureFlags;
import dev.magnesium.shaders.gl.texture.TextureType;
import dev.magnesium.shaders.helpers.Tri;
import dev.magnesium.mixin.shaders.LevelRendererAccessor;
import dev.magnesium.shaders.shaderpack.properties.CloudSetting;
import dev.magnesium.shaders.shaderpack.properties.ParticleRenderingSettings;
import dev.magnesium.shaders.shaderpack.texture.TextureStage;
import dev.magnesium.shaders.targets.RenderTargetStateListener;
import dev.magnesium.shaders.uniforms.FrameUpdateNotifier;
import net.minecraft.client.Camera;

import java.util.List;
import java.util.OptionalInt;

public interface WorldRenderingPipeline {
	void beginLevelRendering();

	void renderShadows(LevelRendererAccessor worldRenderer, Camera camera);

	void addDebugText(List<String> messages);

	OptionalInt getForcedShadowRenderDistanceChunksForDisplay();

	Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> getTextureMap();

	WorldRenderingPhase getPhase();

	void setPhase(WorldRenderingPhase phase);

	void setOverridePhase(WorldRenderingPhase phase);

	RenderTargetStateListener getRenderTargetStateListener();

	int getCurrentNormalTexture();

	int getCurrentSpecularTexture();

	void onSetShaderTexture(int id);

	void beginHand();

	void beginTranslucents();

	void finalizeLevelRendering();

	void finalizeGameRendering();

	void destroy();

	FrameUpdateNotifier getFrameUpdateNotifier();

	boolean shouldDisableVanillaEntityShadows();

	boolean shouldDisableDirectionalShading();

	boolean shouldDisableFrustumCulling();

	boolean shouldDisableOcclusionCulling();

	CloudSetting getCloudSetting();

	boolean shouldRenderUnderwaterOverlay();

	boolean shouldRenderVignette();

	boolean shouldRenderSun();

	boolean shouldRenderMoon();

	boolean shouldWriteRainAndSnowToDepthBuffer();

	ParticleRenderingSettings getParticleRenderingSettings();

	boolean allowConcurrentCompute();

	boolean hasFeature(FeatureFlags flags);

	float getSunPathRotation();

	DHCompat getDHCompat();
}

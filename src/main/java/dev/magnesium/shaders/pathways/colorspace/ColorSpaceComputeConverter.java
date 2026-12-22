package dev.magnesium.shaders.pathways.colorspace;

import dev.magnesium.shaders.glsl.GlslTools;
import com.google.common.collect.ImmutableSet;
import dev.magnesium.shaders.gl.IrisRenderSystem;
import dev.magnesium.shaders.gl.program.ComputeProgram;
import dev.magnesium.shaders.gl.program.ProgramBuilder;
import dev.magnesium.shaders.gl.texture.InternalTextureFormat;
import dev.magnesium.shaders.helpers.StringPair;
import org.apache.commons.io.IOUtils;
import org.lwjgl.opengl.GL43C;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class ColorSpaceComputeConverter implements ColorSpaceConverter {
	private int width;
	private int height;
	private ColorSpace colorSpace;
	private ComputeProgram program;

	private int target;

	public ColorSpaceComputeConverter(int width, int height, ColorSpace colorSpace) {
		rebuildProgram(width, height, colorSpace);
	}

	public void rebuildProgram(int width, int height, ColorSpace colorSpace) {
		if (program != null) {
			program.destroy();
			program = null;
		}

		this.width = width;
		this.height = height;
		this.colorSpace = colorSpace;

		String source;
		try {
			source = new String(IOUtils.toByteArray(Objects.requireNonNull(getClass().getResourceAsStream("/assets/iris/internal/colorSpace.csh"))), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new RuntimeException(e);
		}

		List<StringPair> defineList = new ArrayList<>();
		defineList.add(new StringPair("COMPUTE", ""));
		defineList.add(new StringPair("CURRENT_COLOR_SPACE", String.valueOf(colorSpace.ordinal())));

		for (ColorSpace space : ColorSpace.values()) {
			defineList.add(new StringPair(space.name(), String.valueOf(space.ordinal())));
		}
		source = GlslTools.INSTANCE.preprocessGlsl(source, defineList);

		ProgramBuilder builder = ProgramBuilder.beginCompute("colorSpaceCompute", source, ImmutableSet.of());
		builder.addTextureImage(() -> target, InternalTextureFormat.RGBA8, "readImage");
		this.program = builder.buildCompute();
	}

	public void process(int targetImage) {
		if (colorSpace == ColorSpace.SRGB) return;

		this.target = targetImage;
		program.use();
		IrisRenderSystem.dispatchCompute(width / 8, height / 8, 1);
		IrisRenderSystem.memoryBarrier(GL43C.GL_SHADER_IMAGE_ACCESS_BARRIER_BIT | GL43C.GL_TEXTURE_FETCH_BARRIER_BIT);
		ComputeProgram.unbind();
	}
}

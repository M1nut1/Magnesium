package dev.magnesium.glsl.transform.transformer;

import dev.magnesium.lib.douira.glsl_transformer.ast.node.TranslationUnit;
import dev.magnesium.lib.douira.glsl_transformer.ast.node.expression.Expression;
import dev.magnesium.lib.douira.glsl_transformer.ast.node.expression.LiteralExpression;
import dev.magnesium.lib.douira.glsl_transformer.ast.node.expression.ReferenceExpression;
import dev.magnesium.lib.douira.glsl_transformer.ast.query.Root;
import dev.magnesium.lib.douira.glsl_transformer.ast.query.match.AutoHintedMatcher;
import dev.magnesium.lib.douira.glsl_transformer.ast.transform.ASTInjectionPoint;
import dev.magnesium.lib.douira.glsl_transformer.ast.transform.ASTParser;
import dev.magnesium.lib.douira.glsl_transformer.parser.ParseShape;
import dev.magnesium.shaders.gl.shader.ShaderType;
import dev.magnesium.glsl.transform.parameter.Parameters;

public class CompositeTransformer {
	private static final AutoHintedMatcher<Expression> glTextureMatrix0To7 = new AutoHintedMatcher<>(
		"gl_TextureMatrix[index]", ParseShape.EXPRESSION) {
		{
			markClassedPredicateWildcard("index",
				pattern.getRoot().identifierIndex.getOne("index").getAncestor(ReferenceExpression.class),
				LiteralExpression.class,
				literalExpression -> {
					if (!literalExpression.isInteger()) {
						return false;
					}
					long index = literalExpression.getInteger();
					return index >= 0 && index < 8;
				});
		}
	};

	public static void transform(
		ASTParser t,
		TranslationUnit tree,
		Root root,
		Parameters parameters) {
		CommonTransformer.transform(t, tree, root, parameters, true);
		CompositeDepthTransformer.transform(t, tree, root);

		// TODO: More solid way to handle texture matrices
		// TODO: Provide these values with uniforms

		root.replaceExpressionMatches(t, glTextureMatrix0To7, "mat4(1.0)");

		// TODO: Other fog things

		if (parameters.type.glShaderType == ShaderType.VERTEX) {
			root.replaceReferenceExpressions(t, "gl_MultiTexCoord0",
				"vec4(UV0, 0.0, 1.0)");
			tree.parseAndInjectNode(t, ASTInjectionPoint.BEFORE_DECLARATIONS, "in vec2 UV0;");
			CommonTransformer.replaceGlMultiTexCoordBounded(t, root, 1, 7);
		}

		// No color attributes, the color is always solid white.
		root.replaceReferenceExpressions(t, "gl_Color", "vec4(1.0, 1.0, 1.0, 1.0)");

		if (parameters.type.glShaderType == ShaderType.VERTEX) {
			// https://www.khronos.org/registry/OpenGL-Refpages/gl2.1/xhtml/glNormal.xml
			// The initial value of the current normal is the unit vector, (0, 0, 1).
			root.replaceReferenceExpressions(t, "gl_Normal", "vec3(0.0, 0.0, 1.0)");
		}

		root.replaceReferenceExpressions(t, "gl_NormalMatrix", "mat3(1.0)");

		if (parameters.type.glShaderType == ShaderType.VERTEX) {
			tree.parseAndInjectNodes(t, ASTInjectionPoint.BEFORE_DECLARATIONS, "in vec3 Position;");
			if (root.identifierIndex.has("ftransform")) {
				tree.parseAndInjectNodes(t, ASTInjectionPoint.BEFORE_FUNCTIONS,
					"vec4 ftransform() { return gl_ModelViewProjectionMatrix * gl_Vertex; }");
			}
			root.replaceReferenceExpressions(t, "gl_Vertex", "vec4(Position, 1.0)");
		}

		// TODO: All of the transformed variants of the input matrices, preferably
		// computed on the CPU side...
		root.replaceReferenceExpressions(t, "gl_ModelViewProjectionMatrix",
			"(gl_ProjectionMatrix * gl_ModelViewMatrix)");
		root.replaceReferenceExpressions(t, "gl_ModelViewMatrix", "mat4(1.0)");

		// This is used to scale the quad projection matrix from (0, 1) to (-1, 1).
		root.replaceReferenceExpressions(t, "gl_ProjectionMatrix",
			"mat4(vec4(2.0, 0.0, 0.0, 0.0), vec4(0.0, 2.0, 0.0, 0.0), vec4(0.0), vec4(-1.0, -1.0, 0.0, 1.0))");

		CommonTransformer.applyIntelHd4000Workaround(root);
	}
}

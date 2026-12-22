package dev.magnesium.shaders.parsing;

import dev.magnesium.shaders.stareval.Util;
import dev.magnesium.shaders.stareval.expression.Expression;
import dev.magnesium.shaders.stareval.function.AbstractTypedFunction;
import dev.magnesium.shaders.stareval.function.FunctionContext;
import dev.magnesium.shaders.stareval.function.FunctionReturn;
import dev.magnesium.shaders.stareval.function.Type;

import java.util.Arrays;

public class VectorConstructor extends AbstractTypedFunction {

	public VectorConstructor(Type inner, int size) {
		super(
			new VectorType.ArrayVector(inner, size),
			Util.make(new Type[size], params -> Arrays.fill(params, inner))
		);
	}

	@Override
	public VectorType.ArrayVector getReturnType() {
		return (VectorType.ArrayVector) super.getReturnType();
	}

	@Override
	public void evaluateTo(Expression[] params, FunctionContext context, FunctionReturn
		functionReturn) {
		VectorType.ArrayVector vectorType = this.getReturnType();
		vectorType.map(params, context, functionReturn, (i, p, ctx, fr) -> p[i].evaluateTo(ctx, fr));
	}
}

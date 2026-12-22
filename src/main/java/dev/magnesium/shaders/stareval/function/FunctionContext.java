package dev.magnesium.shaders.stareval.function;

import dev.magnesium.shaders.stareval.expression.Expression;

public interface FunctionContext {
	Expression getVariable(String name);

	boolean hasVariable(String name);
}

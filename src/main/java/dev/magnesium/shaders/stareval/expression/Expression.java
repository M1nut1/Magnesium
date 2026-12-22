package dev.magnesium.shaders.stareval.expression;

import dev.magnesium.shaders.stareval.function.FunctionContext;
import dev.magnesium.shaders.stareval.function.FunctionReturn;

import java.util.Collection;

public interface Expression {
	void evaluateTo(FunctionContext context, FunctionReturn functionReturn);

	default Expression partialEval(FunctionContext context, FunctionReturn functionReturn) {
		return this;
	}

	void listVariables(Collection<? super VariableExpression> variables);
}

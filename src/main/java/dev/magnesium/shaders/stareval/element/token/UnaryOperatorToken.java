package dev.magnesium.shaders.stareval.element.token;

import dev.magnesium.shaders.stareval.element.ExpressionElement;
import dev.magnesium.shaders.stareval.element.PriorityOperatorElement;
import dev.magnesium.shaders.stareval.element.tree.UnaryExpressionElement;
import dev.magnesium.shaders.stareval.parser.UnaryOp;

public class UnaryOperatorToken extends Token implements PriorityOperatorElement {
	private final UnaryOp op;

	public UnaryOperatorToken(UnaryOp op) {
		this.op = op;
	}

	@Override
	public String toString() {
		return "UnaryOp{" + this.op + "}";
	}

	@Override
	public int getPriority() {
		return -1;
	}

	@Override
	public UnaryExpressionElement resolveWith(ExpressionElement right) {
		return new UnaryExpressionElement(this.op, right);
	}
}

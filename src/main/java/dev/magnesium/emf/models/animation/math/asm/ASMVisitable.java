package dev.magnesium.emf.models.animation.math.asm;

import org.objectweb.asm.MethodVisitor;
import dev.magnesium.emf.models.animation.math.EMFMathException;

public interface ASMVisitable {
    void asmVisit(MethodVisitor mv, ASMVariableHandler varNames) throws EMFMathException;
}

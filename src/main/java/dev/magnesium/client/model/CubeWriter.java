package dev.magnesium.client.model;

import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Aggiunta a BufferBuilder. */
public interface CubeWriter {
	/** @return false se il formato aperto non e' quello delle entita': va usato il percorso normale */
	boolean magnesium$writeCube(CubeGeometry cube, Matrix4f pose, Matrix3f normal, int light, int overlay, float red, float green, float blue, float alpha);
}

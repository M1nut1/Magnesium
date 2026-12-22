package dev.magnesium.shaders.gl;

import com.mojang.blaze3d.platform.GlStateManager;

import java.lang.reflect.Array;
import java.lang.reflect.Field;

/** Gli stati che Minecraft ricorda di OpenGL. Le sue classi sono chiuse: le interfacce qui sotto gliele aggiungono i mixin. */
public final class GlStates {
	public interface Blend {
		int srcRgb();

		int dstRgb();

		int srcAlpha();

		int dstAlpha();
	}

	public interface Color {
		boolean red();

		boolean green();

		boolean blue();

		boolean alpha();
	}

	public interface Depth {
		boolean mask();
	}

	public interface Texture {
		int getBinding();

		void setBinding(int binding);
	}

	public interface Toggle {
		boolean isEnabled();
	}

	public static final Blend BLEND = (Blend) get(GlStateManager.class, null, "BLEND");
	public static final Object BLEND_MODE = get(BLEND.getClass(), BLEND, "f_84577_", "mode");
	public static final Color COLOR_MASK = (Color) get(GlStateManager.class, null, "COLOR_MASK");
	public static final Depth DEPTH = (Depth) get(GlStateManager.class, null, "DEPTH");
	public static final Texture[] TEXTURES = textures();

	private GlStates() {
	}

	public static boolean blendEnabled() {
		return ((Toggle) BLEND_MODE).isEnabled();
	}

	private static Texture[] textures() {
		Object array = get(GlStateManager.class, null, "TEXTURES");
		Texture[] result = new Texture[Array.getLength(array)];
		for (int i = 0; i < result.length; i++) result[i] = (Texture) Array.get(array, i);
		return result;
	}

	/** Nel gioco vero i campi hanno il nome in codice, in quello di sviluppo il nome leggibile. */
	public static Object get(Class<?> type, Object instance, String... names) {
		for (String name : names) {
			try {
				Field field = type.getDeclaredField(name);
				field.setAccessible(true);
				return field.get(instance);
			} catch (NoSuchFieldException e) {
				// Si prova il prossimo nome
			} catch (IllegalAccessException e) {
				throw new IllegalStateException(e);
			}
		}
		throw new IllegalStateException("No field " + String.join("/", names) + " in " + type);
	}
}

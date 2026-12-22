package dev.magnesium.client;

import dev.magnesium.client.gl.TextureFilters;
import dev.magnesium.startup.ShaderEngine;
import net.minecraftforge.fml.ModList;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Chiede a Oculus (o Iris) se in questo momento c'e' uno shader attivo. */
public final class ShaderPacks {
	private static final MethodHandle IN_USE = find();

	private ShaderPacks() {
	}

	private static MethodHandle find() {
		if (!ModList.get().isLoaded("oculus") && !ModList.get().isLoaded("iris")) return null;
		try {
			Class<?> type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			MethodHandles.Lookup lookup = MethodHandles.publicLookup();
			Object api = lookup.findStatic(type, "getInstance", MethodType.methodType(type)).invoke();
			return lookup.findVirtual(type, "isShaderPackInUse", MethodType.methodType(boolean.class)).bindTo(api);
		} catch (Throwable e) {
			// Versione sconosciuta: si fa come se lo shader ci fosse sempre
			return MethodHandles.constant(boolean.class, true);
		}
	}

	/** Dal motore interno, quando prepara o butta via uno shader. */
	public static void changed(boolean active) {
		if (Toggles.shaders == active) return;
		Toggles.shaders = active;
		TextureFilters.forgetAll();
	}

	public static boolean active() {
		if (ShaderEngine.ENABLED) return Toggles.shaders;
		if (IN_USE == null) return false;
		try {
			return (boolean) IN_USE.invokeExact();
		} catch (Throwable e) {
			return true;
		}
	}
}

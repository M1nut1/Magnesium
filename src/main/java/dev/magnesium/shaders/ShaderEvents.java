package dev.magnesium.shaders;

import dev.magnesium.client.terrain.ShadowTerrain;
import dev.magnesium.startup.ShaderEngine;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** I tasti degli shader: R ricarica, K accende e spegne, O apre la scelta. */
public final class ShaderEvents {
	private ShaderEvents() {
	}

	@Mod.EventBusSubscriber(modid = "magnesium", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
	public static final class Keys {
		private Keys() {
		}

		@SubscribeEvent
		public static void register(RegisterKeyMappingsEvent event) {
			if (ShaderEngine.ENABLED) Iris.onKeyRegister(event);
		}
	}

	@Mod.EventBusSubscriber(modid = "magnesium", value = Dist.CLIENT)
	public static final class Input {
		private Input() {
		}

		@SubscribeEvent
		public static void key(InputEvent.Key event) {
			if (ShaderEngine.ENABLED) Iris.onKeyInput(event);
		}

		@SubscribeEvent
		public static void unload(LevelEvent.Unload event) {
			if (event.getLevel().isClientSide()) ShadowTerrain.clear();
		}
	}
}

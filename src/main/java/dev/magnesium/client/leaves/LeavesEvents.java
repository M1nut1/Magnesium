package dev.magnesium.client.leaves;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "magnesium", value = Dist.CLIENT)
public final class LeavesEvents {
	private LeavesEvents() {
	}

	/** I tag arrivano ogni volta che si entra in un mondo, prima dei chunk. */
	@SubscribeEvent
	public static void onTags(TagsUpdatedEvent event) {
		if (Leaves.supported) Leaves.findLeaves();
	}
}

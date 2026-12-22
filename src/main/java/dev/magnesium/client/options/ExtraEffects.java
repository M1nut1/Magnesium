package dev.magnesium.client.options;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.EnchantmentTableBlockEntity;

import java.util.Locale;

/** Quello che gli interruttori di {@link Extra} fanno davvero. */
public final class ExtraEffects {
	private ExtraEffects() {
	}

	private static Extra animation(ResourceLocation sprite) {
		String path = sprite.getPath();
		if (path.startsWith("block/water_")) return Extra.WATER;
		if (path.startsWith("block/lava_")) return Extra.LAVA;
		if (path.startsWith("block/nether_portal")) return Extra.PORTAL;
		if (path.startsWith("block/fire_") || path.startsWith("block/soul_fire_") || path.contains("campfire")) return Extra.FIRE;
		return path.startsWith("block/") ? Extra.BLOCK_ANIMATIONS : null;
	}

	/** L'interruttore vale subito: la texture resta ferma al fotogramma in cui si trova. */
	public static TextureAtlasSprite.Ticker wrap(TextureAtlasSprite.Ticker ticker, ResourceLocation sprite) {
		Extra extra = ticker == null ? null : animation(sprite);
		if (extra == null) return ticker;
		return new TextureAtlasSprite.Ticker() {
			@Override
			public void tickAndUpload() {
				if (extra.isOn()) ticker.tickAndUpload();
			}

			@Override
			public void close() {
				ticker.close();
			}
		};
	}

	public static boolean isHidden(Entity entity) {
		return entity instanceof ItemFrame ? Extra.ITEM_FRAMES.isOff() : entity instanceof ArmorStand ? Extra.ARMOR_STANDS.isOff() : entity instanceof Painting && Extra.PAINTINGS.isOff();
	}

	public static boolean isHidden(BlockEntity entity) {
		return entity instanceof BeaconBlockEntity ? Extra.BEACON_BEAM.isOff() : entity instanceof EnchantmentTableBlockEntity && Extra.ENCHANTING_TABLE.isOff();
	}

	public static void drawOverlay(GuiGraphics graphics) {
		if (Extra.SHOW_FPS.isOff() && Extra.SHOW_COORDINATES.isOff()) return;
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.options.renderDebug || minecraft.options.hideGui || minecraft.player == null) return;
		int y = 3;
		if (Extra.SHOW_FPS.isOn()) {
			line(graphics, minecraft.font, minecraft.getFps() + " FPS", y);
			y += 11;
		}
		if (Extra.SHOW_COORDINATES.isOn() && !minecraft.showOnlyReducedInfo()) {
			line(graphics, minecraft.font, String.format(Locale.ROOT, "%.1f  %.1f  %.1f", minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ()), y);
		}
	}

	private static void line(GuiGraphics graphics, Font font, String text, int y) {
		graphics.fill(2, y - 1, 6 + font.width(text), y + 9, 0x70000000);
		graphics.drawString(font, text, 4, y, 0xFFFFFFFF, false);
	}
}

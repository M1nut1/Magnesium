package dev.magnesium.client.leaves;

import dev.magnesium.MagnesiumConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Quali facce delle foglie si disegnano.
 * <ul>
 * <li>OFF: tutte, una chioma si vede attraverso l'altra;
 * <li>TWO_ENDS: fra foglie uguali che si toccano nessuna; restano la prima e l'ultima di ogni fila, e l'ultima si vede
 * anche da dentro, attraverso i buchi della prima;
 * <li>FULL: come il vetro, solo le facce di fuori girate verso chi guarda.
 * </ul>
 */
public final class Leaves {
	public enum Mode {
		OFF, TWO_ENDS, FULL;

		public Component text() {
			return this == OFF ? CommonComponents.OPTION_OFF : Component.translatable("magnesium.options.leaves." + name().toLowerCase(Locale.ROOT));
		}
	}

	/** Su {@link Block}: si calcola una volta sola, perche' la domanda arriva per ogni faccia di ogni blocco. */
	public interface Kind {
		boolean magnesium$isLeaves();

		void magnesium$setLeaves(boolean leaves);
	}

	/** Su {@link BakedQuad}: la stessa faccia vista da dietro. */
	public interface TwoSided {
		BakedQuad magnesium$getBack();

		void magnesium$setBack(BakedQuad back);
	}

	public static final Component NAME = Component.translatable("magnesium.options.leaves"), TOOLTIP = Component.translatable("magnesium.options.leaves.tooltip");

	private static volatile Mode mode = read();
	/** Anche false quando un'altra mod si occupa delle foglie al posto nostro. */
	public static boolean supported;

	private Leaves() {
	}

	private static Mode read() {
		try {
			return Mode.valueOf(MagnesiumConfig.get("leaves").trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			return Mode.OFF;
		}
	}

	public static Mode getMode() {
		return mode;
	}

	public static void setMode(Mode value) {
		if (value == mode) return;
		mode = value;
		MagnesiumConfig.set("leaves", value.name().toLowerCase(Locale.ROOT));
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level != null) minecraft.levelRenderer.allChanged();
	}

	public static boolean isLeaves(BlockState state) {
		return ((Kind) state.getBlock()).magnesium$isLeaves();
	}

	/** Le mod non usano sempre la classe delle foglie: conta anche il tag, ma solo per i blocchi interi. */
	public static void findLeaves() {
		for (Block block : BuiltInRegistries.BLOCK) {
			BlockState state = block.defaultBlockState();
			boolean leaves = block instanceof LeavesBlock || state.is(BlockTags.LEAVES) && !state.canOcclude() && isWholeBlock(state);
			((Kind) block).magnesium$setLeaves(leaves);
		}
	}

	private static boolean isWholeBlock(BlockState state) {
		try {
			return Block.isShapeFullBlock(state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
		} catch (RuntimeException e) {
			// Una forma che dipende dal mondo: meglio lasciar stare quel blocco
			return false;
		}
	}

	/** La faccia fra questi due blocchi non serve. */
	public static boolean hides(BlockState state, BlockState neighbour) {
		Mode mode = Leaves.mode;
		return mode != Mode.OFF && isLeaves(state) && (mode == Mode.TWO_ENDS ? state.getBlock() == neighbour.getBlock() : isLeaves(neighbour));
	}

	/** Con la grafica veloce le foglie sono piene: da dentro non si vede niente. */
	public static boolean showsBacks(BlockState state) {
		return mode == Mode.TWO_ENDS && isLeaves(state) && Minecraft.useFancyGraphics();
	}

	/** @return la stessa faccia girata dall'altra parte; null se non sta sul bordo del blocco */
	public static BakedQuad back(BakedQuad quad, boolean turnNormal) {
		TwoSided cache = (TwoSided) quad;
		BakedQuad back = cache.magnesium$getBack();
		if (back == null) {
			back = isOnBorder(quad) ? turn(quad, turnNormal) : quad;
			cache.magnesium$setBack(back);
		}
		return back == quad ? null : back;
	}

	private static BakedQuad turn(BakedQuad quad, boolean turnNormal) {
		int[] from = quad.getVertices(), to = new int[from.length];
		int size = from.length / 4;
		// 0 3 2 1: girata, e il primo vertice resta il primo
		for (int i = 0; i < 4; i++) System.arraycopy(from, (4 - i & 3) * size, to, i * size, size);
		BakedQuad back = new BakedQuad(to, quad.getTintIndex(), turnNormal ? quad.getDirection().getOpposite() : quad.getDirection(), quad.getSprite(), quad.isShade(), quad.hasAmbientOcclusion());
		// Il retro del retro non serve: cosi' si riconosce anche
		((TwoSided) back).magnesium$setBack(back);
		return back;
	}

	private static boolean isOnBorder(BakedQuad quad) {
		int[] vertices = quad.getVertices();
		Direction side = quad.getDirection();
		int size = vertices.length / 4;
		float border = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
		for (int i = 0; i < 4; i++) if (Math.abs(Float.intBitsToFloat(vertices[i * size + side.getAxis().ordinal()]) - border) > 1e-3F) return false;
		return true;
	}

	/** Per Embeddium, che lavora su elenchi interi. */
	public static List<BakedQuad> withBacks(List<BakedQuad> quads) {
		List<BakedQuad> all = null;
		for (int i = 0, size = quads.size(); i < size; i++) {
			BakedQuad back = back(quads.get(i), false);
			if (back == null) continue;
			if (all == null) all = new ArrayList<>(quads);
			all.add(back);
		}
		return all == null ? quads : all;
	}
}

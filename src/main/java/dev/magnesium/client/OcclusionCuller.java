package dev.magnesium.client;

import dev.magnesium.MagnesiumConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/**
 * Salta il disegno di cio' che sta interamente dietro a blocchi pieni e opachi.
 *
 * Chi e' nascosto viene ricontrollato a ogni fotogramma, cosi' ricompare nello stesso fotogramma in cui
 * diventa visibile; solo l'esito "visibile" viene riusato per un po'. Nel dubbio si disegna sempre.
 * Tutto gira sul thread di rendering e non tocca mai la logica di gioco.
 */
public final class OcclusionCuller {
	/** I modelli sporgono dal riquadro: braccia tese degli zombie, teste dei cavalli... */
	private static final double ENTITY_MARGIN = 1.0;
	private static final double BLOCK_ENTITY_MARGIN = 0.5;
	/** Distanza degli angoli del piano di taglio (0.05) con il campo visivo piu' ampio, per eccesso. */
	private static final double NEAR_PLANE = 0.17;
	private static final double MAX_SIZE = 6.0;
	private static final double MAX_DISTANCE = 128.0;
	private static final long RECHECK_NANOS = 150_000_000L;

	private static final Set<String> EXCLUDED = MagnesiumConfig.getSet("entity_culling_exclude");

	public static boolean enabled = true;

	private static ClientLevel level;
	private static double camX, camY, camZ;
	/** Tolleranza sulla posizione dell'occhio: l'oscillazione della camminata lo sposta senza dirlo alla telecamera. */
	private static double eyeRadius;
	private static boolean active;
	private static boolean renderingBlockEntities;
	private static long now;

	private static int minSection, sectionCount;
	private static int cachedX = Integer.MIN_VALUE, cachedY, cachedZ;
	private static LevelChunkSection cachedSection;
	private static final BlockPos.MutableBlockPos CURSOR = new BlockPos.MutableBlockPos();

	public static int tested, hidden;

	private OcclusionCuller() {
	}

	public static void beginFrame(ClientLevel clientLevel, Vec3 camera) {
		level = clientLevel;
		camX = camera.x;
		camY = camera.y;
		camZ = camera.z;
		eyeRadius = Minecraft.getInstance().options.bobView().get() ? 0.12 : 0.001;
		now = System.nanoTime();
		minSection = clientLevel.getMinSection();
		sectionCount = clientLevel.getSectionsCount();
		cachedX = Integer.MIN_VALUE;
		tested = hidden = 0;
		active = enabled && !isEyeTouchingBlock();
	}

	/** Dentro un blocco, o cosi' vicino che il piano di taglio lo attraversa, si vede attraverso i muri. */
	private static boolean isEyeTouchingBlock() {
		for (int x = Mth.floor(camX - NEAR_PLANE); x <= Mth.floor(camX + NEAR_PLANE); x++)
			for (int y = Mth.floor(camY - NEAR_PLANE); y <= Mth.floor(camY + NEAR_PLANE); y++)
				for (int z = Mth.floor(camZ - NEAR_PLANE); z <= Mth.floor(camZ + NEAR_PLANE); z++)
					if (isOpaque(x, y, z)) return true;
		return false;
	}

	public static void setRenderingBlockEntities(boolean value) {
		renderingBlockEntities = value;
		if (!value) {
			level = null;
			cachedSection = null;
			active = false;
		}
	}

	public static boolean isHidden(Entity entity) {
		if (!active || entity.level() != level || alwaysVisible(entity)) return false;
		return isHidden((CullState) entity, entity.getBoundingBoxForCulling().inflate(ENTITY_MARGIN));
	}

	public static boolean isHidden(BlockEntity blockEntity, boolean offScreen) {
		// Il flag esclude le ombre degli shader, le GUI e le mod che disegnano block entity per conto loro
		if (!renderingBlockEntities || !active || offScreen || blockEntity.getLevel() != level) return false;
		if (blockEntity.hasCustomOutlineRendering(Minecraft.getInstance().player)) return false;
		if (!EXCLUDED.isEmpty() && isExcluded(BlockEntityType.getKey(blockEntity.getType()))) return false;
		return isHidden((CullState) blockEntity, blockEntity.getRenderBoundingBox().inflate(BLOCK_ENTITY_MARGIN));
	}

	private static boolean alwaysVisible(Entity entity) {
		Minecraft minecraft = Minecraft.getInstance();
		// Tutto cio' che si vede attraverso i muri (nomi, contorni) o che disegna fuori dal proprio riquadro
		return entity.noCulling
				|| entity instanceof Player
				|| entity.hasCustomName()
				|| entity instanceof Mob mob && mob.getLeashHolder() != null
				|| entity instanceof Guardian guardian && guardian.hasActiveAttackTarget()
				|| entity instanceof EndCrystal
				|| entity instanceof EnderDragon
				|| entity instanceof FishingHook
				|| entity instanceof LightningBolt
				|| entity instanceof Display
				|| minecraft.shouldEntityAppearGlowing(entity)
				|| entity.hasCustomOutlineRendering(minecraft.player)
				|| !EXCLUDED.isEmpty() && isExcluded(EntityType.getKey(entity.getType()));
	}

	private static boolean isExcluded(ResourceLocation id) {
		return id != null && EXCLUDED.contains(id.toString());
	}

	private static boolean isHidden(CullState state, AABB box) {
		if (state.magnesium$getVisibleUntil() - now > 0) return false;
		tested++;
		if (isBoxVisible(box)) {
			// Scaglionato, per non ricontrollare tutti nello stesso fotogramma
			state.magnesium$setVisibleUntil(now + RECHECK_NANOS + (System.identityHashCode(state) & 63) * 1_000_000L);
			return false;
		}
		state.magnesium$setVisibleUntil(now);
		hidden++;
		return true;
	}

	/**
	 * Ogni linea di vista verso l'oggetto sta nel cono tra l'occhio e il suo riquadro e attraversa solo
	 * blocchi non opachi. Si avanza quindi dall'occhio, uno strato di blocchi alla volta, tenendo l'insieme
	 * delle celle aperte raggiungibili dentro il cono. Se l'insieme si svuota prima di arrivare, nessuna
	 * linea di vista puo' esistere. L'errore possibile e' solo nell'altro senso: disegnare qualcosa di troppo.
	 */
	private static boolean isBoxVisible(AABB box) {
		// Le negazioni catturano anche NaN e riquadri infiniti
		if (!(box.getXsize() <= MAX_SIZE && box.getYsize() <= MAX_SIZE && box.getZsize() <= MAX_SIZE)) return true;
		double x0 = box.minX - camX, y0 = box.minY - camY, z0 = box.minZ - camZ;
		double x1 = box.maxX - camX, y1 = box.maxY - camY, z1 = box.maxZ - camZ;

		double gapX = Math.max(x0, -x1), gapY = Math.max(y0, -y1), gapZ = Math.max(z0, -z1);
		double gap = Math.max(gapX, Math.max(gapY, gapZ));
		if (!(gap > 0 && gap <= MAX_DISTANCE)) return true;

		// Si avanza lungo l'asse con piu' distanza; u e v sono gli altri due
		if (gap == gapX) return isReachable(0, camX, camY, camZ, x0, x1, y0, y1, z0, z1);
		if (gap == gapZ) return isReachable(2, camZ, camX, camY, z0, z1, x0, x1, y0, y1);
		return isReachable(1, camY, camX, camZ, y0, y1, x0, x1, z0, z1);
	}

	private static boolean isReachable(int axis, double eyeA, double eyeU, double eyeV,
			double a0, double a1, double u0, double u1, double v0, double v1) {
		int step = a0 > 0 ? 1 : -1;
		double near = step > 0 ? a0 : -a1, far = step > 0 ? a1 : -a0;
		int a = Mth.floor(eyeA);
		double enter = step > 0 ? a - eyeA : eyeA - (a + 1);

		// Celle raggiungibili nello strato, una griglia 8x8 in un long: riga v, colonna u
		long reached = -1L;
		int originU = 0, originV = 0;
		boolean first = true;

		for (; enter < near; enter++, a += step) {
			double tMin = Math.max(0, enter) / far, tMax = Math.min(near, enter + 1) / near;
			int minU = Mth.floor(eyeU + u0 * (u0 > 0 ? tMin : tMax) - eyeRadius);
			int maxU = Mth.floor(eyeU + u1 * (u1 > 0 ? tMax : tMin) + eyeRadius);
			int minV = Mth.floor(eyeV + v0 * (v0 > 0 ? tMin : tMax) - eyeRadius);
			int maxV = Mth.floor(eyeV + v1 * (v1 > 0 ? tMax : tMin) + eyeRadius);
			if (maxU - minU > 7 || maxV - minV > 7) return true;

			long open = 0;
			for (int v = minV; v <= maxV; v++) {
				for (int u = minU; u <= maxU; u++) {
					boolean opaque = axis == 0 ? isOpaque(a, u, v) : axis == 1 ? isOpaque(u, a, v) : isOpaque(u, v, a);
					if (!opaque) open |= 1L << (v - minV << 3 | u - minU);
				}
			}

			long seeds;
			if (first) {
				seeds = open & window(Mth.floor(eyeU - eyeRadius) - minU, Mth.floor(eyeU + eyeRadius) - minU,
						Mth.floor(eyeV - eyeRadius) - minV, Mth.floor(eyeV + eyeRadius) - minV);
				first = false;
			} else {
				seeds = open & shift(reached, originU - minU, originV - minV);
			}
			// Dentro lo strato una linea puo' spostarsi di lato passando solo da celle aperte
			long previous;
			do {
				previous = seeds;
				seeds |= open & (seeds << 1 & 0xFEFEFEFEFEFEFEFEL | seeds >>> 1 & 0x7F7F7F7F7F7F7F7FL | seeds << 8 | seeds >>> 8);
			} while (seeds != previous);

			if (seeds == 0) return false;
			reached = seeds;
			originU = minU;
			originV = minV;
		}
		return true;
	}

	private static long window(int minU, int maxU, int minV, int maxV) {
		long mask = 0;
		for (int v = Math.max(0, minV); v <= Math.min(7, maxV); v++)
			for (int u = Math.max(0, minU); u <= Math.min(7, maxU); u++) mask |= 1L << (v << 3 | u);
		return mask;
	}

	/** Riporta la griglia di uno strato nelle coordinate del successivo. */
	private static long shift(long grid, int du, int dv) {
		if (Math.abs(du) > 7 || Math.abs(dv) > 7) return 0;
		if (du > 0) grid = grid << du & 0x0101010101010101L * (0xFF << du & 0xFF);
		else if (du < 0) grid = grid >>> -du & 0x0101010101010101L * (0xFF >> -du);
		return dv >= 0 ? grid << (dv << 3) : grid >>> (-dv << 3);
	}

	private static boolean isOpaque(int x, int y, int z) {
		int sectionX = x >> 4, sectionY = y >> 4, sectionZ = z >> 4;
		if (sectionX != cachedX || sectionY != cachedY || sectionZ != cachedZ) {
			cachedX = sectionX;
			cachedY = sectionY;
			cachedZ = sectionZ;
			cachedSection = findSection(sectionX, sectionY - minSection, sectionZ);
		}
		if (cachedSection == null) return false;
		BlockState state = cachedSection.getBlockState(x & 15, y & 15, z & 15);
		return state.canOcclude() && state.isSolidRender(level, CURSOR.set(x, y, z));
	}

	private static LevelChunkSection findSection(int chunkX, int index, int chunkZ) {
		if (index < 0 || index >= sectionCount) return null;
		LevelChunk chunk = level.getChunkSource().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
		if (chunk == null) return null;
		LevelChunkSection section = chunk.getSection(index);
		return section.hasOnlyAir() ? null : section;
	}
}

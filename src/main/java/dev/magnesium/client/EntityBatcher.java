package dev.magnesium.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.objects.Reference2ByteOpenHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import java.util.Set;

/**
 * Vanilla manda alla GPU un comando a ogni cambio di texture: dieci mucche con la loro ombra sono venti comandi.
 * Qui i tipi opachi restano aperti insieme e ognuno si disegna una volta sola per tutte le entita'.
 *
 * Per i tipi opachi decide la profondita', quindi l'ordine tra entita' diverse non conta. Dentro la stessa
 * entita' invece conta (i vestiti dei villager stanno esattamente sopra il corpo) e viene sempre rispettato.
 * Le ombre non scrivono la profondita' e scuriscono soltanto, quindi si possono spostare. Qualsiasi altro tipo
 * chiude tutto e torna al comportamento di vanilla.
 */
public final class EntityBatcher {
	private static final int SLOTS = 24;
	private static final byte OTHER = 1, OPAQUE = 2, SHADOW = 3;
	private static final Set<String> OPAQUE_NAMES = Set.of("entity_solid", "entity_cutout", "entity_cutout_no_cull", "entity_cutout_no_cull_z_offset", "armor_cutout_no_cull");

	public static boolean enabled = true;

	private static final RenderType[] TYPES = new RenderType[SLOTS];
	private static final BufferBuilder[] BUILDERS = new BufferBuilder[SLOTS];
	private static final Reference2ByteOpenHashMap<RenderType> KINDS = new Reference2ByteOpenHashMap<>();
	private static MultiBufferSource.BufferSource target;
	private static int used, cursor;

	private EntityBatcher() {
	}

	public static void begin(MultiBufferSource.BufferSource source) {
		flush();
		target = enabled && !Toggles.shaders ? source : null;
	}

	public static void nextEntity() {
		cursor = 0;
	}

	public static void end() {
		flush();
		target = null;
	}

	public static boolean isTarget(MultiBufferSource.BufferSource source) {
		return source == target;
	}

	private static byte kindOf(RenderType type) {
		byte kind = KINDS.getByte(type);
		if (kind == 0) {
			if (KINDS.size() > 4096) KINDS.clear();
			// Il nome e' quello di vanilla: "RenderType[entity_cutout:CompositeState..."
			String text = type.toString();
			int start = text.indexOf('[') + 1, end = text.indexOf(':', start);
			String name = end > start ? text.substring(start, end) : text;
			kind = type.format() != DefaultVertexFormat.NEW_ENTITY ? OTHER
					: OPAQUE_NAMES.contains(name) ? OPAQUE : name.equals("entity_shadow") ? SHADOW : OTHER;
			KINDS.put(type, kind);
		}
		return kind;
	}

	public static boolean canBatch(RenderType type) {
		return kindOf(type) != OTHER;
	}

	public static VertexConsumer getBuffer(RenderType type) {
		boolean shadow = kindOf(type) == SHADOW;
		for (int i = 0; i < used; i++) {
			if (TYPES[i] == type) {
				if (shadow) return BUILDERS[i];
				if (i >= cursor) {
					cursor = i;
					return BUILDERS[i];
				}
				// Verrebbe disegnato prima di uno strato che deve stargli sotto
				flush();
				break;
			}
		}
		if (used == SLOTS) flush();
		int slot = used++;
		if (BUILDERS[slot] == null) BUILDERS[slot] = new BufferBuilder(1 << 15);
		TYPES[slot] = type;
		BUILDERS[slot].begin(type.mode(), type.format());
		if (!shadow) cursor = slot;
		return BUILDERS[slot];
	}

	public static void flush() {
		int count = used;
		used = 0;
		cursor = 0;
		for (int i = 0; i < count; i++) {
			RenderType type = TYPES[i];
			TYPES[i] = null;
			type.end(BUILDERS[i], RenderSystem.getVertexSorting());
		}
	}
}

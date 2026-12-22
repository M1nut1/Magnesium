package dev.magnesium.client.lod;

import dev.magnesium.MagnesiumConfig;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/** Un file per dimensione, per non ricalcolare tutto a ogni ingresso. */
final class FarStorage {
	/** 1: altezza e colore; 2: anche il colore dei lati e le colonne da un blocco; 3: alberi con una forma. Dei file piu' vecchi si tengono solo i chunk veri. */
	private static final int MAGIC = 0x4D674C31, MAGIC2 = 0x4D674C32, MAGIC3 = 0x4D674C33;

	private FarStorage() {
	}

	static void load(Path file, Map<Long, FarChunk> chunks) {
		if (!Files.exists(file)) return;
		try (DataInputStream in = new DataInputStream(new BufferedInputStream(new InflaterInputStream(Files.newInputStream(file)), 1 << 16))) {
			int magic = in.readInt();
			if (magic != MAGIC && magic != MAGIC2 && magic != MAGIC3) return;
			boolean withSides = magic != MAGIC, current = magic == MAGIC3;
			for (int left = in.readInt(); left > 0; left--) {
				long pos = in.readLong();
				int step = in.readByte();
				boolean real = in.readBoolean();
				if (step != 1 && step != 2 && step != 4 && step != 8 && step != 16) throw new IOException("bad step " + step);
				int size = (16 / step) * (16 / step);
				short[] heights = new short[size];
				int[] colors = new int[size], sides = withSides ? new int[size] : null;
				for (int i = 0; i < size; i++) {
					heights[i] = in.readShort();
					colors[i] = in.readInt();
					if (withSides) sides[i] = in.readInt();
				}
				// Quello che si e' visto nel frattempo e' piu' recente del file
				if (real || current) chunks.putIfAbsent(pos, new FarChunk(step, real, heights, colors, sides));
			}
		} catch (IOException e) {
			MagnesiumConfig.LOGGER.warn("Distant terrain file {} unreadable, it will be rebuilt: {}", file, e.toString());
		}
	}

	static void save(Path file, Map<Long, FarChunk> chunks) {
		if (chunks.isEmpty()) return;
		try {
			Files.createDirectories(file.getParent());
			Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
			try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new DeflaterOutputStream(Files.newOutputStream(temporary), new Deflater(Deflater.BEST_SPEED)), 1 << 16))) {
				Map.Entry<?, ?>[] entries = chunks.entrySet().toArray(new Map.Entry<?, ?>[0]);
				out.writeInt(MAGIC3);
				out.writeInt(entries.length);
				for (Map.Entry<?, ?> entry : entries) {
					FarChunk chunk = (FarChunk) entry.getValue();
					out.writeLong((Long) entry.getKey());
					out.writeByte(chunk.step());
					out.writeBoolean(chunk.real());
					for (int i = 0; i < chunk.heights().length; i++) {
						out.writeShort(chunk.heights()[i]);
						out.writeInt(chunk.colors()[i]);
						out.writeInt(chunk.sideColor(i));
					}
				}
			}
			Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			MagnesiumConfig.LOGGER.warn("Cannot save distant terrain to {}: {}", file, e.toString());
		}
	}
}

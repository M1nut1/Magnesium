package dev.magnesium.startup;

import dev.magnesium.MagnesiumConfig;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Buona parte dell'avvio e' Java che legge, trasforma e carica ventimila classi, una alla volta, mentre gli altri
 * core aspettano. Ogni partita annota quali classi ha usato e in che ordine; la volta dopo altri thread le caricano
 * in anticipo. Si caricano soltanto, non si inizializzano: il codice del gioco parte nello stesso ordine di sempre.
 */
public final class ClassPreloader {
	private static final String[] PACKAGES = {"net.minecraft.", "com.mojang.", "net.minecraftforge."};
	private static final int MOST = 60_000;

	private static boolean started;
	private static MethodHandles.Lookup lookup;

	private ClassPreloader() {
	}

	private static Path file() {
		return FMLPaths.GAMEDIR.get().resolve(".magnesium").resolve("classes.txt");
	}

	/** Dal primo mixin applicato: da li' in poi tutte le mod hanno gia' dichiarato le loro modifiche. */
	public static synchronized void start() {
		if (started) return;
		started = true;
		if (!MagnesiumConfig.enabled("class_preloading")) return;
		int cores = Runtime.getRuntime().availableProcessors();
		int threads = Integer.getInteger("magnesium.preload.threads", cores < 4 ? 0 : Math.min(6, cores / 2));
		if (threads == 0) return;
		try {
			Path file = file();
			if (!Files.exists(file)) return;
			List<String> names = Files.readAllLines(file);
			ClassLoader loader = ClassPreloader.class.getClassLoader();
			Set<String> excluded = transformedByCoremods();
			AtomicInteger next = new AtomicInteger();
			for (int i = 0; i < threads; i++) {
				Thread thread = new Thread(() -> load(names, next, excluded, loader), "Magnesium class loader " + i);
				thread.setDaemon(true);
				thread.setPriority(Thread.NORM_PRIORITY - 1);
				thread.start();
			}
		} catch (Throwable e) {
			MagnesiumConfig.LOGGER.debug("Class preloading skipped", e);
		}
	}

	private static void load(List<String> names, AtomicInteger next, Set<String> excluded, ClassLoader loader) {
		for (int i; (i = next.getAndIncrement()) < names.size(); ) {
			String name = names.get(i);
			if (!accepted(name) || excluded.contains(name.replace('.', '/'))) continue;
			try {
				Class.forName(name, false, loader);
			} catch (Throwable ignored) {
				// Non esiste piu', o non e' per questo lato: il gioco non se ne accorge
			}
		}
	}

	/**
	 * Le classi delle altre mod no: i loro plugin di Mixin potrebbero caricarle mentre Mixin sta lavorando, e due
	 * thread finirebbero per aspettarsi a vicenda.
	 */
	private static boolean accepted(String name) {
		if (name.indexOf('/') >= 0 || name.contains("$$")) return false;
		for (String start : PACKAGES) if (name.startsWith(start)) return true;
		return false;
	}

	/** Gli script dei coremod non sono fatti per girare in piu' thread. Se non si riesce a sapere quali sono, si rinuncia. */
	@SuppressWarnings("unchecked")
	private static Set<String> transformedByCoremods() throws Throwable {
		Class<?> launcherType = Class.forName("cpw.mods.modlauncher.Launcher"), storeType = Class.forName("cpw.mods.modlauncher.TransformStore");
		Object launcher = lookup().findStaticGetter(launcherType, "INSTANCE", launcherType).invoke();
		Object store = lookup().findGetter(launcherType, "transformStore", storeType).invoke(launcher);
		return new HashSet<>((Set<String>) lookup().findGetter(storeType, "classNeedsTransforming", Set.class).invoke(store));
	}

	/** Alcuni dati di Java e del caricatore di Forge non sono esposti: ci si arriva come fanno tante librerie. */
	private static MethodHandles.Lookup lookup() throws ReflectiveOperationException {
		if (lookup == null) {
			Field field = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
			field.setAccessible(true);
			sun.misc.Unsafe unsafe = (sun.misc.Unsafe) field.get(null);
			Field trusted = MethodHandles.Lookup.class.getDeclaredField("IMPL_LOOKUP");
			lookup = (MethodHandles.Lookup) unsafe.getObject(unsafe.staticFieldBase(trusted), unsafe.staticFieldOffset(trusted));
		}
		return lookup;
	}

	/** Annota le classi caricate fino a qui, per il prossimo avvio. Da un thread in secondo piano. */
	public static synchronized void record() {
		if (!MagnesiumConfig.enabled("class_preloading")) return;
		try {
			ClassLoader loader = ClassPreloader.class.getClassLoader();
			Collection<Class<?>> loaded = loadedBy(loader);
			List<String> names = new ArrayList<>();
			for (Class<?> type : loaded) if (!type.isHidden() && accepted(type.getName())) names.add(type.getName());
			Path file = file();
			if (names.size() > MOST) return;
			// Chi e' stato caricato in anticipo e non usato ci resta: meglio una classe in piu' che una in meno
			if (Files.exists(file) && Files.readAllLines(file).size() >= names.size()) return;
			Files.createDirectories(file.getParent());
			Path temporary = file.resolveSibling("classes.tmp");
			Files.write(temporary, names);
			Files.move(temporary, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			MagnesiumConfig.LOGGER.warn("Could not save the class list: {}", e.toString());
		} catch (Throwable e) {
			MagnesiumConfig.LOGGER.debug("Class list not available", e);
		}
	}

	@SuppressWarnings("unchecked")
	private static Collection<Class<?>> loadedBy(ClassLoader loader) throws Throwable {
		Collection<Class<?>> classes = null;
		for (Class<?> candidate : new Class<?>[]{ArrayList.class, java.util.Vector.class}) {
			try {
				classes = (Collection<Class<?>>) lookup().findGetter(ClassLoader.class, "classes", candidate).invoke(loader);
				break;
			} catch (NoSuchFieldException ignored) {
				// Il tipo cambia con la versione di Java
			}
		}
		if (classes == null) return List.of();
		synchronized (classes) {
			return new ArrayList<>(classes);
		}
	}
}

package dev.magnesium.startup;

import com.sun.management.HotSpotDiagnosticMXBean;
import com.sun.management.VMOption;
import dev.magnesium.MagnesiumConfig;

import java.lang.management.ManagementFactory;

/**
 * Java tiene per se' fino al 70% di memoria vuota prima di restituirla a Windows: con 2 GB usati davvero ne occupa 7.
 * Questi due valori si possono cambiare a gioco avviato, senza toccare gli argomenti del launcher.
 */
public final class HeapSettings {
	private HeapSettings() {
	}

	public static void apply() {
		if (!MagnesiumConfig.enabled("return_memory")) return;
		try {
			HotSpotDiagnosticMXBean java = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
			VMOption most = java.getVMOption("MaxHeapFreeRatio"), least = java.getVMOption("MinHeapFreeRatio");
			// Se qualcuno li ha scelti a mano valgono i suoi
			if (most.getOrigin() != VMOption.Origin.DEFAULT || least.getOrigin() != VMOption.Origin.DEFAULT) return;
			java.setVMOption("MinHeapFreeRatio", "20");
			java.setVMOption("MaxHeapFreeRatio", "45");
		} catch (Throwable e) {
			MagnesiumConfig.LOGGER.debug("Heap settings unchanged", e);
		}
	}
}

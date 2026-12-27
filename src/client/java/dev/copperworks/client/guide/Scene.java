package dev.copperworks.client.guide;

import java.util.List;
import java.util.function.Consumer;

/**
 * Una escena de la guía: se ve montar una máquina paso a paso. {@code items} son las cosas del mod desde las que se abre;
 * {@code yaw} y {@code pitch}, desde dónde se mira al empezar. Los textos salen de {@code guide.copperworks.scene.<id>}.
 */
public record Scene(String id, String icon, List<String> items, float yaw, float pitch, List<Consumer<Stage>> steps) {
	String titleKey() {
		return "guide.copperworks.scene." + id;
	}

	String stepKey(int step) {
		return titleKey() + "." + (step + 1);
	}
}

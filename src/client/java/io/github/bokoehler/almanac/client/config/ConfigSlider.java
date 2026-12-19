package io.github.bokoehler.almanac.client.config;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/**
 * A vanilla slider for one number in the config, from {@code min} to {@code max} in steps of
 * {@code step}. It writes to the edited copy of the config as it moves; nothing is saved until the
 * screen closes.
 */
final class ConfigSlider extends AbstractSliderButton {
	private final double min;
	private final double max;
	private final double step;
	private final DoubleFunction<Component> message;
	private final DoubleConsumer setter;

	ConfigSlider(int width, double min, double max, double step, double current,
			DoubleFunction<Component> message, DoubleConsumer setter, Tooltip tooltip) {
		super(0, 0, width, 20, Component.empty(), toSlider(min, max, current));
		this.min = min;
		this.max = max;
		this.step = step;
		this.message = message;
		this.setter = setter;
		setTooltip(tooltip);
		updateMessage();
	}

	private static double toSlider(double min, double max, double value) {
		return Math.clamp((value - min) / (max - min), 0.0, 1.0);
	}

	/** The number the slider points at, on a whole step. */
	double number() {
		double raw = min + value * (max - min);
		double snapped = min + Math.round((raw - min) / step) * step;
		return Math.clamp(snapped, min, max);
	}

	@Override
	protected void updateMessage() {
		setMessage(message.apply(number()));
	}

	@Override
	protected void applyValue() {
		setter.accept(number());
	}
}

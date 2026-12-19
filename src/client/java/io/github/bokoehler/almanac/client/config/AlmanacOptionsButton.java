package io.github.bokoehler.almanac.client.config;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Set;

/**
 * Adds an "Almanac..." button to vanilla's Options screen, in a sixth row under the Telemetry button,
 * through Fabric's screen events (no mixin and no Mod Menu needed). The vanilla buttons move up so the
 * six rows sit centred between the header (FOV and Online) and the Done button, as vanilla's own layout
 * would place them. If another mod has rearranged the screen so the Telemetry button can't be found, no
 * button is added rather than one drawn over something else.
 */
public final class AlmanacOptionsButton {
	/** The button's text, also how tests find it. */
	public static final String TRANSLATION_KEY = "almanac.options.button";

	private static final int ROW_HEIGHT = 24;
	/** Vanilla's ten Options buttons (the 2 × 5 grid), by their text. */
	private static final Set<String> GRID_BUTTONS = Set.of(
			"options.skinCustomisation", "options.sounds", "options.video", "options.controls", "options.language",
			"options.chat", "options.resourcepack", "options.accessibility", "options.telemetry", "options.credits_and_attribution");

	private AlmanacOptionsButton() {
	}

	public static void register() {
		// Fires after the screen opens and again after every resize; vanilla's Options screen keeps its
		// widgets on resize (it only moves them back into place), so the old button is removed first.
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof OptionsScreen) {
				addTo(screen);
			}
		});
	}

	private static void addTo(Screen screen) {
		List<AbstractWidget> widgets = Screens.getWidgets(screen);
		widgets.removeIf(AlmanacButton.class::isInstance);

		AbstractWidget telemetry = find(widgets, "options.telemetry");
		if (telemetry == null) {
			return;
		}
		List<AbstractWidget> grid = widgets.stream().filter(AlmanacOptionsButton::inGrid).toList();
		int gridTop = grid.stream().mapToInt(AbstractWidget::getY).min().orElse(telemetry.getY());
		int headerBottom = widgets.stream()
				.filter(widget -> !grid.contains(widget) && widget.getBottom() <= gridTop)
				.mapToInt(AbstractWidget::getBottom).max().orElse(gridTop);
		AbstractWidget done = find(widgets, "gui.done");
		int footerTop = done != null ? done.getY() : screen.height - HeaderAndFooterLayout.DEFAULT_HEADER_AND_FOOTER_HEIGHT;
		// Six rows of buttons with gaps between them, centred in the space left; never moved down, and never
		// above the header (on a very small window the bottom row may then come close to Done, as vanilla's would).
		int sixRows = (telemetry.getY() + ROW_HEIGHT + telemetry.getHeight()) - gridTop;
		int top = headerBottom + Math.max(0, (footerTop - headerBottom - sixRows) / 2);
		int shift = Math.max(0, gridTop - top);
		for (AbstractWidget widget : grid) {
			widget.setY(widget.getY() - shift);
		}
		widgets.add(new AlmanacButton(telemetry.getX(), telemetry.getY() + ROW_HEIGHT, telemetry.getWidth(), telemetry.getHeight(), screen));
	}

	private static @Nullable AbstractWidget find(List<AbstractWidget> widgets, String key) {
		for (AbstractWidget widget : widgets) {
			if (key.equals(key(widget))) {
				return widget;
			}
		}
		return null;
	}

	private static boolean inGrid(AbstractWidget widget) {
		String key = key(widget);
		return key != null && GRID_BUTTONS.contains(key);
	}

	private static @Nullable String key(AbstractWidget widget) {
		return widget.getMessage().getContents() instanceof TranslatableContents translatable ? translatable.getKey() : null;
	}

	/** A plain vanilla button; its own class so it can be found again after a resize. */
	private static final class AlmanacButton extends Button.Plain {
		AlmanacButton(int x, int y, int width, int height, Screen options) {
			super(x, y, width, height, Component.translatable(TRANSLATION_KEY),
					button -> Minecraft.getInstance().gui.setScreen(new AlmanacConfigScreen(options)), DEFAULT_NARRATION);
		}
	}
}

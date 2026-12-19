package io.github.bokoehler.almanac.client.config;

import io.github.bokoehler.almanac.Almanac;
import io.github.bokoehler.almanac.calendar.CalendarDate;
import io.github.bokoehler.almanac.calendar.DayLength;
import io.github.bokoehler.almanac.climate.SeasonalTints;
import io.github.bokoehler.almanac.climate.WeatherSchedule;
import io.github.bokoehler.almanac.config.AlmanacConfig;
import io.github.bokoehler.almanac.config.ConfigIO;
import io.github.bokoehler.almanac.config.Feature;
import io.github.bokoehler.almanac.config.Preset;
import io.github.bokoehler.almanac.config.Toggle;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * Almanac's settings, built from vanilla's options-screen widgets: the preset, a switch for every
 * feature and sliders for the numbers. It edits a copy of the config; closing the screen (Done or
 * Escape) writes {@code config/almanac.json}, makes it the live config and, in single player or a world
 * opened to LAN, applies it to the running world at once.
 *
 * <p>World settings come from the server's own file, so while the player is on a server they are shown
 * but can't be changed here (they still apply to the player's own worlds when edited from the title
 * screen). The player's own settings, such as seasonal colours, apply everywhere.
 */
public final class AlmanacConfigScreen extends OptionsSubScreen {
	private static final Component TITLE = Component.translatable("almanac.config.title");
	private static final List<Integer> LOG_INTERVALS = List.of(5, 10, 15, 30, 60, 120, 300, 600, 1800, 3600);
	private static final List<Integer> SPIKE_THRESHOLDS = List.of(10, 20, 30, 40, 50, 75, 100, 150, 200, 500, 1000);

	private final AlmanacConfig edited;
	private final List<FeatureRow> featureRows = new ArrayList<>();

	public AlmanacConfigScreen(@Nullable Screen lastScreen) {
		super(lastScreen, Minecraft.getInstance().options, TITLE);
		this.edited = ConfigIO.copy(Almanac.config());
	}

	/** The copy being edited. For tests. */
	public AlmanacConfig edited() {
		return edited;
	}

	/** Whether world settings are locked because the player is on someone else's server. */
	private boolean onServer() {
		return minecraft.level != null && !minecraft.hasSingleplayerServer();
	}

	@Override
	protected void addOptions() {
		featureRows.clear();
		boolean onServer = onServer();
		if (onServer) {
			list.addHeader(Component.translatable("almanac.config.server_note").withStyle(ChatFormatting.GRAY));
		}

		list.addBig(CycleButton.builder((Preset preset) -> Component.translatable("almanac.config.preset." + preset.id()), edited.preset())
				.withValues(Preset.values())
				.withTooltip(preset -> Tooltip.create(Component.translatable("almanac.config.preset." + preset.id() + ".tooltip")))
				.create(Component.translatable("almanac.config.preset"), (button, preset) -> {
					edited.setPreset(preset);
					featureRows.forEach(FeatureRow::refresh);
				}));

		list.addHeader(Component.translatable("almanac.config.section.calendar"));
		addFeature(Feature.ADVANCE_SEASONS, onServer);
		addFeature(Feature.DAY_LENGTH, onServer);
		AlmanacConfig.Calendar calendar = edited.calendar();
		list.addSmall(
				world(new ConfigSlider(150, CalendarDate.MIN_DAYS_PER_SEASON, CalendarDate.MAX_DAYS_PER_SEASON, 1, calendar.daysPerSeason(),
						days -> Component.translatable("almanac.config.days_per_season", (int) days),
						days -> calendar.setDaysPerSeason((int) Math.round(days)),
						tooltip("almanac.config.days_per_season.tooltip")), onServer),
				world(new ConfigSlider(150, 0.0, DayLength.MAX_STRENGTH, 0.05, calendar.dayLengthStrength(),
						strength -> Component.translatable("almanac.config.day_length_strength", percent(strength)),
						calendar::setDayLengthStrength,
						tooltip("almanac.config.day_length_strength.tooltip")), onServer));

		list.addHeader(Component.translatable("almanac.config.section.weather"));
		addFeature(Feature.WEATHER_SCHEDULE, onServer);
		addFeature(Feature.SEASONAL_PRECIPITATION, onServer);
		AlmanacConfig.Weather weather = edited.weather();
		list.addSmall(
				world(new ConfigSlider(150, WeatherSchedule.MIN_RAIN_FREQUENCY, WeatherSchedule.MAX_RAIN_FREQUENCY, 0.05, weather.rainFrequency(),
						frequency -> Component.translatable("almanac.config.rain_frequency", percent(frequency)),
						weather::setRainFrequency,
						tooltip("almanac.config.rain_frequency.tooltip")), onServer),
				null);

		list.addHeader(Component.translatable("almanac.config.section.visuals"));
		addFeature(Feature.YEAR_TIMELINE, onServer);
		addFeature(Feature.SEASONAL_COLORS, onServer);
		AlmanacConfig.Visuals visuals = edited.visuals();
		list.addSmall(
				new ConfigSlider(150, 0.0, SeasonalTints.MAX_STRENGTH, 0.05, visuals.colorStrength(),
						strength -> Component.translatable("almanac.config.color_strength", percent(strength)),
						visuals::setColorStrength,
						tooltip("almanac.config.color_strength.tooltip", "almanac.config.player_setting")),
				null);

		list.addHeader(Component.translatable("almanac.config.section.debug"));
		addFeature(Feature.TICK_LOGGER, onServer);
		AlmanacConfig.Debug debug = edited.debug();
		list.addSmall(
				world(CycleButton.builder((Integer seconds) -> Component.translatable("almanac.config.seconds", seconds), debug.tickLogIntervalSeconds())
						.withValues(withCurrent(LOG_INTERVALS, debug.tickLogIntervalSeconds()))
						.withTooltip(seconds -> tooltip("almanac.config.tick_log_interval.tooltip"))
						.create(Component.translatable("almanac.config.tick_log_interval"), (button, seconds) -> debug.setTickLogIntervalSeconds(seconds)), onServer),
				world(CycleButton.builder((Integer millis) -> Component.translatable("almanac.config.millis", millis), debug.tickSpikeMillis())
						.withValues(withCurrent(SPIKE_THRESHOLDS, debug.tickSpikeMillis()))
						.withTooltip(millis -> tooltip("almanac.config.tick_spike.tooltip"))
						.create(Component.translatable("almanac.config.tick_spike"), (button, millis) -> debug.setTickSpikeMillis(millis)), onServer));
	}

	@Override
	protected void addFooter() {
		LinearLayout footer = layout.addToFooter(LinearLayout.horizontal().spacing(8));
		footer.addChild(Button.builder(Component.translatable("almanac.config.reset"), button -> {
			edited.resetKeepingPreset();
			rebuildWidgets();
		}).tooltip(tooltip("almanac.config.reset.tooltip")).width(150).build());
		footer.addChild(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).width(150).build());
	}

	@Override
	public void onClose() {
		save();
		super.onClose();
	}

	@Override
	public void removed() {
		// Vanilla's options screens save options.txt here; this screen changes none of vanilla's options.
	}

	private void save() {
		if (ConfigIO.same(edited, Almanac.config())) {
			return;
		}
		try {
			Almanac.saveConfig(edited);
		} catch (IOException e) {
			Almanac.LOGGER.error("Could not save {}", Almanac.configPath(), e);
			SystemToast.add(minecraft.gui.toastManager(), SystemToast.SystemToastId.WORLD_ACCESS_FAILURE,
					Component.translatable("almanac.config.save_failed"), Component.literal(String.valueOf(e.getMessage())));
		}
		IntegratedServer server = minecraft.getSingleplayerServer();
		if (server != null) {
			server.execute(() -> Almanac.applyConfig(server));
		}
	}

	private void addFeature(Feature feature, boolean onServer) {
		FeatureRow row = new FeatureRow(feature, onServer && feature.scope() == Feature.Scope.WORLD);
		featureRows.add(row);
		list.addBig(row.button);
	}

	/** Locks a world setting while on a server, saying why. */
	private static <T extends AbstractWidget> T world(T widget, boolean onServer) {
		if (onServer) {
			widget.active = false;
			widget.setTooltip(tooltip("almanac.config.server_setting"));
		}
		return widget;
	}

	private static Tooltip tooltip(String... keys) {
		MutableComponent text = Component.empty();
		for (int i = 0; i < keys.length; i++) {
			if (i > 0) {
				text.append("\n\n");
			}
			text.append(Component.translatable(keys[i]));
		}
		return Tooltip.create(text);
	}

	private static Component percent(double value) {
		return Component.literal(Math.round(value * 100) + "%");
	}

	/** A list of choices that also holds a value set by hand in the file, in order. */
	private static List<Integer> withCurrent(List<Integer> choices, int current) {
		TreeSet<Integer> values = new TreeSet<>(choices);
		values.add(current);
		return List.copyOf(values);
	}

	/** One feature's switch: follows the preset, or forced on or off. */
	private final class FeatureRow {
		private final Feature feature;
		private final boolean locked;
		private final Button button;

		FeatureRow(Feature feature, boolean locked) {
			this.feature = feature;
			this.locked = locked;
			this.button = Button.builder(Component.empty(), pressed -> cycle()).width(310).build();
			this.button.active = !locked;
			refresh();
		}

		private void cycle() {
			edited.setToggle(feature, edited.toggle(feature).next(feature.enabledByDefaultIn(edited.preset())));
			refresh();
		}

		void refresh() {
			Toggle toggle = edited.toggle(feature);
			boolean on = edited.isEnabled(feature);
			Component value = CommonComponents.optionStatus(on);
			if (toggle == Toggle.PRESET) {
				value = Component.translatable("almanac.config.toggle.preset", value);
			}
			String base = "almanac.config.feature." + feature.key();
			button.setMessage(CommonComponents.optionNameValue(Component.translatable(base), value));

			MutableComponent text = Component.translatable(base + ".tooltip").append("\n\n");
			if (locked) {
				text.append(Component.translatable("almanac.config.server_setting"));
			} else {
				text.append(switch (toggle) {
					case PRESET -> Component.translatable("almanac.config.toggle.preset.tooltip",
							Component.translatable("almanac.config.preset." + edited.preset().id()));
					case ON -> Component.translatable("almanac.config.toggle.on.tooltip");
					case OFF -> Component.translatable("almanac.config.toggle.off.tooltip");
				});
				if (feature.scope() == Feature.Scope.PLAYER) {
					text.append("\n\n").append(Component.translatable("almanac.config.player_setting"));
				}
			}
			button.setTooltip(Tooltip.create(text));
		}
	}
}

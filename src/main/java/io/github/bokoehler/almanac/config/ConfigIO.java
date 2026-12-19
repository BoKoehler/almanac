package io.github.bokoehler.almanac.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads and writes {@code almanac.json}. A broken file never crashes the game: Almanac logs what was
 * wrong, uses defaults, and leaves the broken file in place so the player can fix it.
 */
public final class ConfigIO {
	public static final String FILE_NAME = "almanac.json";

	private static final Gson GSON = new GsonBuilder()
			.setPrettyPrinting()
			.disableHtmlEscaping()
			.create();

	private ConfigIO() {
	}

	/** The loaded config plus any problems worth logging. */
	public record Result(AlmanacConfig config, List<String> messages) {
	}

	public static Result loadOrCreate(Path path) {
		List<String> messages = new ArrayList<>();

		if (Files.notExists(path)) {
			AlmanacConfig config = AlmanacConfig.defaults();
			tryWrite(path, config, messages);
			return new Result(config, messages);
		}

		AlmanacConfig config;
		try {
			config = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), AlmanacConfig.class);
		} catch (IOException | JsonParseException e) {
			messages.add("Could not read " + path + " (" + e.getMessage() + "). Using defaults until the file is fixed or deleted.");
			return new Result(AlmanacConfig.defaults(), messages);
		}

		if (config == null) {
			messages.add(path + " is empty. Writing defaults.");
			config = AlmanacConfig.defaults();
			tryWrite(path, config, messages);
			return new Result(config, messages);
		}

		AlmanacConfig.Validation validation = config.validate();
		messages.addAll(validation.messages());
		if (validation.changed()) {
			tryWrite(path, config, messages);
		}
		return new Result(config, messages);
	}

	/**
	 * An independent copy, for editing without touching the live config (the config screen edits a copy
	 * and swaps it in when done).
	 */
	public static AlmanacConfig copy(AlmanacConfig config) {
		AlmanacConfig copy = GSON.fromJson(GSON.toJson(config), AlmanacConfig.class);
		copy.validate();
		return copy;
	}

	/** Whether two configs would write the same file. */
	public static boolean same(AlmanacConfig a, AlmanacConfig b) {
		return GSON.toJson(a).equals(GSON.toJson(b));
	}

	public static void write(Path path, AlmanacConfig config) throws IOException {
		Path parent = path.toAbsolutePath().getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
		Files.writeString(path, GSON.toJson(config) + System.lineSeparator(), StandardCharsets.UTF_8);
	}

	private static void tryWrite(Path path, AlmanacConfig config, List<String> messages) {
		try {
			write(path, config);
		} catch (IOException e) {
			messages.add("Could not write " + path + ": " + e.getMessage());
		}
	}
}

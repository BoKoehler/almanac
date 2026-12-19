package io.github.bokoehler.almanac.climate;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The climate math must stay pure Java, so it can run on any thread and be tested without the game. */
class ClimatePackageIsPureTest {
	private static final Path SOURCES = Path.of("src/main/java/io/github/bokoehler/almanac/climate");

	@Test
	void noMinecraftOrFabricImports() throws IOException {
		assertTrue(Files.isDirectory(SOURCES), "run from the project folder");
		List<Path> files;
		try (Stream<Path> stream = Files.list(SOURCES)) {
			files = stream.filter(p -> p.toString().endsWith(".java")).toList();
		}
		assertFalse(files.isEmpty());
		for (Path file : files) {
			for (String line : Files.readAllLines(file)) {
				String trimmed = line.trim();
				assertFalse(trimmed.startsWith("import net.minecraft") || trimmed.startsWith("import net.fabricmc")
						|| trimmed.startsWith("import com.mojang"), file.getFileName() + ": " + trimmed);
				assertFalse(trimmed.contains("Math.random") || trimmed.contains("new Random("),
						file.getFileName() + " uses an unseeded or platform random source: " + trimmed);
			}
		}
	}
}

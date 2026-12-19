package io.github.bokoehler.almanac.climate;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Turns the world seed into the climate seed that year personalities and weather are rolled from.
 *
 * <p>Clients need the climate seed to work out the same temperatures as the server, but must never be
 * able to recover the world seed from it (that would let them find structures and ores). So it goes
 * through SHA-256, like vanilla's own obfuscated biome seed. {@link ClimateHash} is not enough here:
 * every step of SplitMix64 can be undone.
 */
public final class ClimateSeed {
	private static final byte[] SALT = "almanac:climate".getBytes(StandardCharsets.UTF_8);

	private ClimateSeed() {
	}

	public static long fromWorldSeed(long worldSeed) {
		MessageDigest sha256;
		try {
			sha256 = MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("Every Java runtime has SHA-256", e);
		}
		sha256.update(SALT);
		sha256.update(ByteBuffer.allocate(Long.BYTES).putLong(worldSeed).array());
		return ByteBuffer.wrap(sha256.digest()).getLong();
	}
}

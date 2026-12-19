/**
 * Almanac's climate engine: pure math with no Minecraft classes, safe on any thread (including world
 * generation threads).
 *
 * <p>Every function here is deterministic: the same inputs give bit-for-bit the same output on every
 * machine. That is what lets the client and the server agree on rain or snow, and lets a chunk work out
 * what happened while it was unloaded. To keep that promise, trigonometry uses {@link StrictMath}
 * (whose results are fixed by its specification) rather than {@link Math}, random numbers come from
 * {@link io.github.bokoehler.almanac.climate.ClimateHash}, and sums run in a fixed order.
 *
 * <p>Units: temperatures in degrees Celsius; times as fractions (0 to 1) of the year or the day. The year
 * starts on the first day of spring. The day starts at sunrise (clock tick 0).
 */
package io.github.bokoehler.almanac.climate;

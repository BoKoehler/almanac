package io.github.bokoehler.almanac.climate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TintTransformTest {
	private static final int[] COLORS = {0x000000, 0xFFFFFF, 0x77AB2F, 0x91BD59, 0x3F76E4, 0x80A755, 0x123456};

	@Test
	void identityKeepsTheColourAndMakesItOpaque() {
		for (int color : COLORS) {
			assertEquals(0xFF000000 | color, TintTransform.IDENTITY.apply(color));
			assertEquals(0xFF000000 | color, TintTransform.IDENTITY.apply(0x40000000 | color));
		}
	}

	@Test
	void fadingAllTheWayGivesTheTarget() {
		TintTransform full = TintTransform.IDENTITY.toward(0xD2691E, 1.0);
		for (int color : COLORS) {
			assertEquals(0xFFD2691E, full.apply(color));
		}
		assertSame(TintTransform.IDENTITY, TintTransform.IDENTITY.toward(0xD2691E, 0.0));
	}

	@Test
	void aChainOfFadesMatchesFadingStepByStep() {
		TintTransform chain = TintTransform.IDENTITY.toward(0xD2691E, 0.6).toward(0xD4E2E4, 0.3);
		TintTransform first = TintTransform.IDENTITY.toward(0xD2691E, 0.6);
		TintTransform second = TintTransform.IDENTITY.toward(0xD4E2E4, 0.3);
		for (int color : COLORS) {
			int stepByStep = second.apply(first.apply(color));
			assertClose(stepByStep, chain.apply(color), 1);
		}
	}

	@Test
	void mixBlendsBetweenTransforms() {
		TintTransform a = TintTransform.IDENTITY.toward(0xFF0000, 0.5);
		TintTransform b = TintTransform.IDENTITY.toward(0x0000FF, 0.5);
		assertSame(a, TintTransform.mix(a, b, 0.0));
		assertSame(b, TintTransform.mix(a, b, 1.0));
		TintTransform half = TintTransform.mix(a, b, 0.5);
		int mixed = half.apply(0x808080);
		int expected = 0xFF000000 | ((a.apply(0x808080) & 0xFEFEFE) + (b.apply(0x808080) & 0xFEFEFE)) >> 1;
		assertClose(expected, mixed, 1);
	}

	@Test
	void maxDifferenceBoundsTheRealDifference() {
		TintTransform[] transforms = {
				TintTransform.IDENTITY,
				TintTransform.IDENTITY.toward(0xD2691E, 0.85),
				TintTransform.IDENTITY.toward(0x2F4F86, 0.4),
				TintTransform.IDENTITY.toward(0xF2C230, 0.3).toward(0xD4E2E4, 0.2),
		};
		for (TintTransform a : transforms) {
			assertEquals(0.0, a.maxDifference(a), 1e-9);
			for (TintTransform b : transforms) {
				double bound = a.maxDifference(b);
				assertEquals(bound, b.maxDifference(a), 1e-6, "symmetric");
				int worst = 0;
				for (int value = 0; value <= 255; value += 5) {
					int grey = value << 16 | value << 8 | value;
					worst = Math.max(worst, channelDifference(a.apply(grey), b.apply(grey)));
				}
				assertTrue(worst <= bound + 1.0, "worst " + worst + " bound " + bound);
				assertTrue(worst >= bound - 1.0, "the bound is tight: worst " + worst + " bound " + bound);
			}
		}
	}

	static void assertClose(int expected, int actual, int tolerance) {
		assertTrue(channelDifference(expected, actual) <= tolerance,
				String.format("expected %08X, got %08X", expected, actual));
	}

	static int channelDifference(int a, int b) {
		int dr = Math.abs(((a >> 16) & 0xFF) - ((b >> 16) & 0xFF));
		int dg = Math.abs(((a >> 8) & 0xFF) - ((b >> 8) & 0xFF));
		int db = Math.abs((a & 0xFF) - (b & 0xFF));
		return Math.max(dr, Math.max(dg, db));
	}
}

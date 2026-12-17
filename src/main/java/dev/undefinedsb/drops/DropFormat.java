package dev.undefinedsb.drops;

import java.util.Locale;

public final class DropFormat {
	private DropFormat() {
	}

	public static String compactCoins(long value) {
		if (value >= 1_000_000_000L) {
			return trim(value / 1_000_000_000.0) + "B";
		}

		if (value >= 1_000_000L) {
			return trim(value / 1_000_000.0) + "M";
		}

		if (value >= 1_000L) {
			return trim(value / 1_000.0) + "K";
		}

		return Long.toString(value);
	}

	public static String exactCoins(long value) {
		return String.format(Locale.US, "%,d", value);
	}

	private static String trim(double value) {
		if (value >= 100.0) {
			return String.format(Locale.US, "%.0f", value);
		}

		if (value >= 10.0) {
			return String.format(Locale.US, "%.1f", value);
		}

		return String.format(Locale.US, "%.2f", value);
	}
}

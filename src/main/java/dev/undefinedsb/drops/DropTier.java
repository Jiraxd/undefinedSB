package dev.undefinedsb.drops;

public enum DropTier {
	NONE("", "Off", 0xFF64748B, 0xFFCBD5E1),
	CORNER("RARE DROP!", "Corner", 0xFF38BDF8, 0xFFBAE6FD),
	LARGE("VERY RARE DROP!", "Large", 0xFFFBBF24, 0xFFFEF3C7),
	CENTER("INSANE DROP!", "Center", 0xFFE879F9, 0xFFFAE8FF);

	private final String banner;
	private final String label;
	private final int accentColor;
	private final int lightColor;

	DropTier(String banner, String label, int accentColor, int lightColor) {
		this.banner = banner;
		this.label = label;
		this.accentColor = accentColor;
		this.lightColor = lightColor;
	}

	public String banner() {
		return this.banner;
	}

	public String label() {
		return this.label;
	}

	public int accentColor() {
		return this.accentColor;
	}

	public int lightColor() {
		return this.lightColor;
	}
}

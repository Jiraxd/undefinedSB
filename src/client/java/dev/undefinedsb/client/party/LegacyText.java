package dev.undefinedsb.client.party;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

public final class LegacyText {
	private LegacyText() {
	}

	public static Component parse(String raw) {
		if (raw == null || raw.isEmpty()) {
			return Component.empty();
		}

		MutableComponent result = Component.empty();
		StringBuilder buffer = new StringBuilder();
		Style style = Style.EMPTY;

		for (int i = 0; i < raw.length(); i++) {
			char c = raw.charAt(i);

			if (c == ChatFormatting.PREFIX_CODE && i + 1 < raw.length()) {
				char code = Character.toLowerCase(raw.charAt(i + 1));

				if (code == 'x' && i + 13 < raw.length()) {
					int rgb = 0;
					boolean valid = true;

					for (int part = 0; part < 6; part++) {
						int prefixIndex = i + 2 + part * 2;

						if (raw.charAt(prefixIndex) != ChatFormatting.PREFIX_CODE) {
							valid = false;
							break;
						}

						int digit = Character.digit(raw.charAt(prefixIndex + 1), 16);

						if (digit < 0) {
							valid = false;
							break;
						}

						rgb = (rgb << 4) | digit;
					}

					if (valid) {
						if (!buffer.isEmpty()) {
							result.append(Component.literal(buffer.toString()).setStyle(style));
							buffer.setLength(0);
						}

						style = style.withColor(rgb);
						i += 13;
						continue;
					}
				}

				ChatFormatting format = ChatFormatting.getByCode(code);

				if (format != null) {
					if (!buffer.isEmpty()) {
						result.append(Component.literal(buffer.toString()).setStyle(style));
						buffer.setLength(0);
					}

					style = style.applyLegacyFormat(format);
					i++;
					continue;
				}
			}

			buffer.append(c);
		}

		if (!buffer.isEmpty()) {
			result.append(Component.literal(buffer.toString()).setStyle(style));
		}

		return result;
	}

	public static String strip(String raw) {
		if (raw == null || raw.isEmpty()) {
			return "";
		}

		String stripped = ChatFormatting.stripFormatting(raw);
		return stripped == null ? "" : stripped;
	}
}

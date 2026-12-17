package dev.undefinedsb.client.animation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class PixelSprite {
	private final int width;
	private final int height;
	private final int[][] pixels;

	private PixelSprite(int width, int height, int[][] pixels) {
		this.width = width;
		this.height = height;
		this.pixels = pixels;
	}

	public static Builder builder() {
		return new Builder();
	}

	public int width() {
		return this.width;
	}

	public int height() {
		return this.height;
	}

	public void draw(GuiGraphicsExtractor graphics, int x, int y, int scale) {
		for (int row = 0; row < this.height; row++) {
			int column = 0;

			while (column < this.width) {
				int color = this.pixels[row][column];

				if (color == 0) {
					column++;
					continue;
				}

				int start = column;

				while (column < this.width && this.pixels[row][column] == color) {
					column++;
				}

				graphics.fill(x + start * scale, y + row * scale, x + column * scale, y + (row + 1) * scale, color);
			}
		}
	}

	public static final class Builder {
		private final List<String> rows = new ArrayList<>();
		private final Map<Character, Integer> palette = new HashMap<>();

		public Builder color(char symbol, int argb) {
			this.palette.put(symbol, argb);
			return this;
		}

		public Builder add(String... spriteRows) {
			for (String row : spriteRows) {
				this.rows.add(row);
			}

			return this;
		}

		public PixelSprite build() {
			int height = this.rows.size();
			int width = height == 0 ? 0 : this.rows.get(0).length();
			int[][] pixels = new int[height][width];

			for (int row = 0; row < height; row++) {
				String text = this.rows.get(row);

				if (text.length() != width) {
					throw new IllegalStateException("Inconsistent sprite row width: " + text.length() + " != " + width);
				}

				for (int column = 0; column < width; column++) {
					char symbol = text.charAt(column);
					pixels[row][column] = symbol == '.' || symbol == ' ' ? 0 : this.palette.getOrDefault(symbol, 0xFFFF00FF);
				}
			}

			return new PixelSprite(width, height, pixels);
		}
	}
}

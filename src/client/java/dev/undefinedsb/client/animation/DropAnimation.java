package dev.undefinedsb.client.animation;

import dev.undefinedsb.drops.DropDefinition;
import dev.undefinedsb.drops.DropTier;

public final class DropAnimation {
	private final DropDefinition drop;
	private final int amount;
	private final DropTier tier;
	private long elapsedNanos;
	private long lastUpdateNanos;

	public DropAnimation(DropDefinition drop, int amount, DropTier tier) {
		this.drop = drop;
		this.amount = amount;
		this.tier = tier;
	}

	public DropDefinition drop() {
		return this.drop;
	}

	public int amount() {
		return this.amount;
	}

	public DropTier tier() {
		return this.tier;
	}

	public long elapsedNanos() {
		return this.elapsedNanos;
	}

	public long durationNanos() {
		return switch (this.tier) {
			case CENTER -> 4_000_000_000L;
			case LARGE -> 3_500_000_000L;
			default -> 3_000_000_000L;
		};
	}

	public void advance(long nowNanos) {
		if (this.lastUpdateNanos != 0L) {
			long delta = nowNanos - this.lastUpdateNanos;
			this.elapsedNanos += Math.max(0L, Math.min(delta, 100_000_000L));
		}

		this.lastUpdateNanos = nowNanos;
	}

	public void pause() {
		this.lastUpdateNanos = 0L;
	}
}

package ivan.zelezinski.ascii;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

final class MutableClock extends Clock {

	private Instant instant;
	private final ZoneId zone = ZoneOffset.UTC;

	MutableClock(Instant instant) {
		this.instant = instant;
	}

	void setInstant(Instant instant) {
		this.instant = instant;
	}

	void advance(Duration duration) {
		instant = instant.plus(duration);
	}

	@Override
	public ZoneId getZone() {
		return zone;
	}

	@Override
	public Clock withZone(ZoneId zone) {
		return Clock.fixed(instant, zone);
	}

	@Override
	public Instant instant() {
		return instant;
	}

}

package app.clanstats;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.contributor.Status;
import org.springframework.stereotype.Component;

/**
 * The overall health as a metric ({@code clanstats.health}: 1 while up, 0 otherwise), so that
 * monitoring that scrapes metrics also notices a failing health check, such as a lost database
 * connection.
 */
@Component
class HealthMetrics implements MeterBinder {

    private final HealthEndpoint health;

    HealthMetrics(HealthEndpoint health) {
        this.health = health;
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        Gauge.builder("clanstats.health", this, HealthMetrics::up)
                .description("1 while the application reports itself healthy, 0 otherwise")
                .register(registry);
    }

    private double up() {
        var descriptor = health.health();
        return descriptor != null && Status.UP.equals(descriptor.getStatus()) ? 1 : 0;
    }
}

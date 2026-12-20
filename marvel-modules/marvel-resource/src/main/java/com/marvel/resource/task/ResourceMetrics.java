package com.marvel.resource.task;

import com.marvel.resource.service.AsyncTaskService;
import com.marvel.resource.sse.SseEmitterSessionManager;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import io.micrometer.core.instrument.binder.MeterBinder;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ResourceMetrics implements MeterBinder {
    private final ObjectProvider<AsyncTaskService> tasks;
    private final ObjectProvider<SseEmitterSessionManager> sse;

    @Override
    public void bindTo(MeterRegistry registry) {
        registry.gauge("marvel.sse.connections", this,
            metrics -> Optional.ofNullable(metrics.sse.getIfAvailable()).map(SseEmitterSessionManager::connectionCount).orElse(0));
        for (String state : List.of("WAITING", "RUNNING", "FAILED")) {
            registry.gauge("marvel.tasks", Tags.of("status", state), this,
                metrics -> metrics.tasks.getObject().count(state));
        }
    }
}

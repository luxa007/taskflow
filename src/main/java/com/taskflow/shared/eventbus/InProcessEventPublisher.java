package com.taskflow.shared.eventbus;

import com.taskflow.shared.events.DomainEvent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Default implementation for the monolith phase. Delegates to Spring's own
 * in-JVM event bus, so listeners (e.g. the notification module) don't need
 * to know or care that there's no network hop yet.
 *
 * --- Extraction note ---
 * To promote notification to a real microservice, add a
 * KafkaEventPublisher implementing this same interface, wire it in via a
 * profile/@ConditionalOnProperty, and swap the notification module's
 * in-process @EventListener for a @KafkaListener. Every module that calls
 * publish() needs zero changes.
 */
@Component
@ConditionalOnProperty(name = "taskflow.events.transport", havingValue = "in-process", matchIfMissing = true)
public class InProcessEventPublisher implements EventPublisher {

    private final ApplicationEventPublisher delegate;

    public InProcessEventPublisher(ApplicationEventPublisher delegate) {
        this.delegate = delegate;
    }

    @Override
    public void publish(DomainEvent event) {
        delegate.publishEvent(event);
    }
}

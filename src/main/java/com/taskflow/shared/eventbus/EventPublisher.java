package com.taskflow.shared.eventbus;

import com.taskflow.shared.events.DomainEvent;

/**
 * THE extraction seam.
 *
 * Every module publishes cross-module events through this interface and
 * nothing else. Today it's backed by an in-process Spring event bus
 * (InProcessEventPublisher). When a module — e.g. notification — is
 * extracted into its own deployable service, this interface gets a new
 * implementation (a Kafka producer) and NO calling code changes.
 *
 * This is the single abstraction that makes "designed for independent
 * deployability" a true statement about the code, not just a slide.
 */
public interface EventPublisher {
    void publish(DomainEvent event);
}

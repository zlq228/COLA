package com.alibaba.craftsman.common.event;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * DomainEventPublisher, this is for demo purpose, the Event is sent to EventBus
 *
 * Normally DomainEvent should be sent to Messaging Middleware
 *
 * @author Frank Zhang
 * @date 2019-01-04 11:05 AM
 */
@Component
public class DomainEventPublisher{

    @Resource
    private ApplicationEventPublisher applicationEventPublisher;

    public void publish(Object domainEvent) {
        //eventBus.fire(domainEvent);
        applicationEventPublisher.publishEvent(domainEvent);
    }
}

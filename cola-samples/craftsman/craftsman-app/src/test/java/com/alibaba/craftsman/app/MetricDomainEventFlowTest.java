package com.alibaba.craftsman.app;

import com.alibaba.cola.dto.MultiResponse;
import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
import com.alibaba.craftsman.api.UserProfileServiceI;
import com.alibaba.craftsman.common.event.DomainEventPublisher;
import com.alibaba.craftsman.dto.*;
import com.alibaba.craftsman.dto.clientobject.RefreshAllScoreCO;
import com.alibaba.craftsman.dto.clientobject.UserProfileCO;
import com.alibaba.craftsman.dto.domainevent.MetricItemCreatedEvent;
import com.alibaba.craftsman.dto.domainevent.MetricItemDeletedEvent;
import com.alibaba.craftsman.event.handler.MetricItemCreatedHandler;
import com.alibaba.craftsman.event.handler.MetricItemDeletedHandler;
import org.junit.Assert;
import org.junit.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.event.TransactionalEventListenerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * 领域事件全链路路由与防串台测试（轻量 Spring 容器，零数据库依赖）
 * 验证 DomainEventPublisher -> Spring 事件路由 -> MetricItemDeletedHandler / MetricItemCreatedHandler -> UserProfileServiceI.refreshScore
 */
public class MetricDomainEventFlowTest {

    @Configuration
    static class EventTestConfig {

        @Bean
        public List<String> refreshedUserIds() {
            return new ArrayList<>();
        }

        @Bean
        public UserProfileServiceI userProfileService(List<String> refreshedUserIds) {
            return new UserProfileServiceI() {
                @Override public Response addUserProfile(UserProfileAddCmd cmd) { return Response.buildSuccess(); }
                @Override public Response updateUserProfile(UserProfileUpdateCmd cmd) { return Response.buildSuccess(); }
                @Override public SingleResponse<UserProfileCO> getUserProfileBy(UserProfileGetQry qry) { return SingleResponse.buildSuccess(); }
                @Override public MultiResponse<UserProfileCO> listUserProfileBy(UserProfileListQry qry) { return MultiResponse.buildSuccess(); }

                @Override
                public SingleResponse<RefreshAllScoreCO> refreshAllScore(RefreshAllScoreCmd cmd) {
                    return null;
                }

                @Override
                public Response refreshScore(RefreshScoreCmd cmd) {
                    refreshedUserIds.add(cmd.getUserId());
                    return Response.buildSuccess();
                }
            };
        }

        /**
         * 轻量容器默认未开启 @EnableTransactionManagement，显式注册 TransactionalEventListenerFactory
         * 以激活 @TransactionalEventListener(fallbackExecution = true) 解析
         */
        @Bean
        public TransactionalEventListenerFactory transactionalEventListenerFactory() {
            return new TransactionalEventListenerFactory();
        }
    }

    @Test
    public void testPublishDeletedEventTriggersOnlyDeletedHandler() {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext()) {
            ctx.register(EventTestConfig.class, DomainEventPublisher.class,
                    MetricItemDeletedHandler.class, MetricItemCreatedHandler.class);
            ctx.refresh();

            DomainEventPublisher publisher = ctx.getBean(DomainEventPublisher.class);
            @SuppressWarnings("unchecked")
            List<String> refreshedUserIds = ctx.getBean("refreshedUserIds", List.class);

            MetricItemDeletedEvent deletedEvent = new MetricItemDeletedEvent();
            deletedEvent.setId("1001");
            deletedEvent.setUserId("zhangsan");
            deletedEvent.setMainMetricType("techInfluence");
            deletedEvent.setOperator("wangwu");

            publisher.publish(deletedEvent);

            // 仅触发 MetricItemDeletedHandler 一次，不与 MetricItemCreatedHandler 串台
            Assert.assertEquals(1, refreshedUserIds.size());
            Assert.assertEquals("zhangsan", refreshedUserIds.get(0));
        }
    }

    @Test
    public void testPublishCreatedEventTriggersOnlyCreatedHandler() {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext()) {
            ctx.register(EventTestConfig.class, DomainEventPublisher.class,
                    MetricItemDeletedHandler.class, MetricItemCreatedHandler.class);
            ctx.refresh();

            DomainEventPublisher publisher = ctx.getBean(DomainEventPublisher.class);
            @SuppressWarnings("unchecked")
            List<String> refreshedUserIds = ctx.getBean("refreshedUserIds", List.class);

            MetricItemCreatedEvent createdEvent = new MetricItemCreatedEvent();
            createdEvent.setId("1002");
            createdEvent.setUserId("lisi");
            createdEvent.setMainMetricType("techInfluence");

            publisher.publish(createdEvent);

            // 证明老代码的 MetricItemCreatedHandler 也已接活且不与 DeletedHandler 串台
            Assert.assertEquals(1, refreshedUserIds.size());
            Assert.assertEquals("lisi", refreshedUserIds.get(0));
        }
    }
}

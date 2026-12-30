
package com.drivio.location.infrastructure.websocket;

import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageHandler;
import org.springframework.messaging.simp.broker.SimpleBrokerMessageHandler;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ExecutorChannelInterceptor;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@TestConfiguration(proxyBeanMethods = false)
public class DriverPresenceWebSocketTestConfiguration {

    @Bean
    StompSubscriptionSignal stompSubscriptionSignal() {
        return new StompSubscriptionSignal();
    }

    @Bean
    WebSocketMessageBrokerConfigurer driverPresenceTestBrokerConfigurer(
            StompSubscriptionSignal subscriptionSignal
    ) {
        return new WebSocketMessageBrokerConfigurer() {

            @Override
            public void configureMessageBroker(MessageBrokerRegistry registry) {
                registry.configureBrokerChannel()
                        .interceptors(new ExecutorChannelInterceptor() {

                            @Override
                            public void afterMessageHandled(
                                    Message<?> message,
                                    MessageChannel channel,
                                    MessageHandler handler,
                                    Exception exception
                            ) {
                                if (exception != null
                                        || !(handler instanceof SimpleBrokerMessageHandler)) {
                                    return;
                                }

                                StompHeaderAccessor accessor =
                                        StompHeaderAccessor.wrap(message);

                                if (accessor.getCommand() != StompCommand.SUBSCRIBE) {
                                    return;
                                }

                                String sessionId = accessor.getSessionId();

                                if (sessionId != null) {
                                    subscriptionSignal.signalProcessed(sessionId);
                                }
                            }
                        });
            }
        };
    }

    public static class StompSubscriptionSignal {

        private final ConcurrentHashMap<String, CompletableFuture<Void>>
                pendingSubscriptions = new ConcurrentHashMap<>();

        public CompletableFuture<Void> expect(String sessionId) {
            CompletableFuture<Void> future = new CompletableFuture<>();

            CompletableFuture<Void> existing =
                    pendingSubscriptions.putIfAbsent(sessionId, future);

            if (existing != null) {
                throw new IllegalStateException(
                        "A subscription is already being awaited for session "
                                + sessionId
                );
            }

            return future;
        }

        void signalProcessed(String sessionId) {
            CompletableFuture<Void> future =
                    pendingSubscriptions.get(sessionId);

            if (future != null) {
                future.complete(null);
            }
        }

        public void await(
                String sessionId,
                CompletableFuture<Void> future
        ) throws Exception {
            try {
                future.get(5, TimeUnit.SECONDS);
            } finally {
                pendingSubscriptions.remove(sessionId, future);
            }
        }
    }
}

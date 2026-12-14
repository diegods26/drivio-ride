package com.drivio.shared.infrastructure.messaging.kafka;

import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;

/** Enables annotation-driven Kafka consumers; producer setup remains Boot auto-configured. */
@Configuration(proxyBeanMethods = false)
@EnableKafka
public class KafkaConsumerConfiguration {
}

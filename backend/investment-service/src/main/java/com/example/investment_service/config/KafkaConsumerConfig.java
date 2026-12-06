
package com.example.investment_service.config;

import com.example.core.events.PaymentStatusEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.config.SaslConfigs;
import org.apache.kafka.common.config.SslConfigs;
import org.apache.kafka.common.serialization.Deserializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;

import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableKafka
public class KafkaConsumerConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Value("${spring.kafka.properties.security.protocol}")
    private String securityProtocol;

    @Value("${spring.kafka.properties.sasl.mechanism}")
    private String saslMechanism;

    @Value("${spring.kafka.properties.sasl.jaas.config}")
    private String saslJaasConfig;

    @Value("${spring.kafka.properties.ssl.truststore.location}")
    private String truststoreLocation;

    @Value("${spring.kafka.properties.ssl.truststore.password}")
    private String truststorePassword;

    @Value("${spring.kafka.properties.ssl.truststore.type}")
    private String truststoreType;

    @Bean
    public ConsumerFactory<String, PaymentStatusEvent> paymentStatusConsumerFactory(
            ObjectMapper objectMapper) {

        Deserializer<PaymentStatusEvent> eventDeserializer =
                new Deserializer<>() {

                    @Override
                    public PaymentStatusEvent deserialize(
                            String topic, byte[] data) {

                        if (data == null) {
                            return null;
                        }

                        try {
                            return objectMapper.readValue(
                                    data, PaymentStatusEvent.class);
                        } catch (Exception exception) {
                            throw new IllegalArgumentException(
                                    "Failed to deserialize PaymentStatusEvent",
                                    exception);
                        }
                    }
                };

        Map<String, Object> config = new HashMap<>();

        config.put(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                bootstrapServers);

        config.put(
                ConsumerConfig.GROUP_ID_CONFIG,
                "investment-service-group");

        config.put(
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                "earliest");

        // SASL + SSL security
        config.put(
                "security.protocol",
                securityProtocol
        );

        config.put(
                SaslConfigs.SASL_MECHANISM,
                saslMechanism
        );

        config.put(
                SaslConfigs.SASL_JAAS_CONFIG,
                saslJaasConfig
        );

        // Aiven CA truststore
        config.put(
                SslConfigs.SSL_TRUSTSTORE_LOCATION_CONFIG,
                truststoreLocation
        );

        config.put(
                SslConfigs.SSL_TRUSTSTORE_PASSWORD_CONFIG,
                truststorePassword
        );

        config.put(
                SslConfigs.SSL_TRUSTSTORE_TYPE_CONFIG,
                truststoreType
        );

        return new DefaultKafkaConsumerFactory<>(
                config,
                new StringDeserializer(),
                eventDeserializer);
    }

    @Bean(name = "kafkaListenerContainerFactory")
    public ConcurrentKafkaListenerContainerFactory<String, PaymentStatusEvent>
    kafkaListenerContainerFactory(
            ConsumerFactory<String, PaymentStatusEvent> paymentStatusConsumerFactory) {

        ConcurrentKafkaListenerContainerFactory<String, PaymentStatusEvent> factory =
                new ConcurrentKafkaListenerContainerFactory<>();

        factory.setConsumerFactory(paymentStatusConsumerFactory);

        return factory;
    }

}

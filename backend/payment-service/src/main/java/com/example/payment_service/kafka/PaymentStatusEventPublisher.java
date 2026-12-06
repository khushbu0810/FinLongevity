
package com.example.payment_service.kafka;

import com.example.core.events.PaymentStatusEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class PaymentStatusEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(PaymentStatusEventPublisher.class);

    public static final String PAYMENT_STATUS_TOPIC = "payment-status-events";

    private final KafkaTemplate<String, PaymentStatusEvent> kafkaTemplate;

    public PaymentStatusEventPublisher(KafkaTemplate<String, PaymentStatusEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Publishes a payment status event.
     * Use the payment ID as the Kafka key to keep events for a payment ordered
     * within the same partition.
     */
    public void publish(PaymentStatusEvent event) {
        String key = event.getPaymentId() == null
                ? event.getEventId().toString()
                : event.getPaymentId().toString();

        log.info(
                "Publishing payment event: topic={}, key={}, paymentId={}, status={}",
                PAYMENT_STATUS_TOPIC,
                key,
                event.getPaymentId(),
                event.getStatus()
        );

        kafkaTemplate.send(PAYMENT_STATUS_TOPIC, key, event)
                .whenComplete((result, exception) -> {

                    if (exception != null) {
                        log.error(
                                "Failed to publish payment event. paymentId={}",
                                event.getPaymentId(),
                                exception
                        );
                        return;
                    }

                    log.info(
                            "Payment event published successfully. topic={}, partition={}, offset={}, paymentId={}",
                            result.getRecordMetadata().topic(),
                            result.getRecordMetadata().partition(),
                            result.getRecordMetadata().offset(),
                            event.getPaymentId()
                    );
                });
    }
}
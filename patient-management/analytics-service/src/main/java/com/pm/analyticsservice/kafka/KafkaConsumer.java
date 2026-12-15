package com.pm.analyticsservice.kafka;

import com.google.protobuf.InvalidProtocolBufferException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.slf4j.*;
import patient.events.PatientEvent;

@Service
public class KafkaConsumer {
    private static final Logger LOG = LoggerFactory.getLogger(KafkaConsumer.class);
    @KafkaListener(topics="patient",groupId="analytics-service")
    public void consumeEvent(byte[] bytes) {
        try {
            var e = PatientEvent.parseFrom(bytes);
            if (!"PATIENT_CREATED".equals(e.getEventType()) || e.getPatientId().isBlank()) {
                LOG.warn("Ignored incomplete or unsupported patient event");
                return;
            }
            LOG.info("PATIENT_CREATED patientId={}",e.getPatientId());
        } catch (InvalidProtocolBufferException ex) { LOG.error("Unreadable patient event"); }
    }
}

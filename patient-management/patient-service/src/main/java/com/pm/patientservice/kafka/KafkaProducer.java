package com.pm.patientservice.kafka;

import patient.events.PatientEvent;
import com.pm.patientservice.model.Patient;
import org.slf4j.*;
import org.springframework.stereotype.Service;
import org.springframework.kafka.core.KafkaTemplate;

@Service
public class KafkaProducer {
    private static final Logger LOG = LoggerFactory.getLogger(KafkaProducer.class);
    private final KafkaTemplate<String,byte[]> kafka;
    public KafkaProducer(KafkaTemplate<String,byte[]> kafka) { this.kafka = kafka; }
    public void sendEvent(Patient p) {
        var id = p.getId().toString();
        var evt = PatientEvent.newBuilder().setPatientId(id).setName(p.getName())
            .setEventType("PATIENT_CREATED").setEmail(p.getEmail()).build();
        try {
            kafka.send("patient", id, evt.toByteArray()).whenComplete((result, error) -> {
                if (error != null) LOG.error("Delivery failed patientId={}", id);
                else LOG.info("Delivery confirmed patientId={}", id);
            });
        } catch (RuntimeException ex) { LOG.error("Send failed patientId={}", id); }
    }
}

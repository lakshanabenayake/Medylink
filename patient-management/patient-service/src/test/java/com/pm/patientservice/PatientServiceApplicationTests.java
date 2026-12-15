package com.pm.patientservice;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pm.patientservice.grpc.BillingServiceGrpcClient;
import com.pm.patientservice.kafka.KafkaProducer;
import com.pm.patientservice.model.Patient;
import com.pm.patientservice.repository.PatientRepository;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class PatientServiceApplicationTests {
    @Autowired MockMvc http;
    @Autowired ObjectMapper json;
    @Autowired PatientRepository patients;
    @MockitoBean BillingServiceGrpcClient billing;
    @MockitoBean KafkaProducer kafka;

    private Map<String,String> input() {
        return new HashMap<>(Map.of("name", "Sample", "email", "sample@example.com",
            "address", "Test Road", "dateOfBirth", "1991-06-30", "registeredDate", "2025-01-01"));
    }

    @Test void registrationAndUpdatesPreserveIdentityAndEmitOnlyOnce() throws Exception {
        assertThat(patients.count()).isEqualTo(15);
        var body = input();
        var response = http.perform(post("/patients").contentType("application/json")
                .content(json.writeValueAsBytes(body)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.registeredDate").doesNotExist())
            .andReturn().getResponse();
        var id = UUID.fromString(json.readTree(response.getContentAsByteArray()).get("id").asText());
        var order = inOrder(billing, kafka);
        order.verify(billing).createBillingAccount(id.toString(), "Sample", body.get("email"));
        order.verify(kafka).sendEvent(argThat(p -> id.equals(p.getId())));
        http.perform(post("/patients").contentType("application/json").content(json.writeValueAsBytes(body)))
            .andExpect(status().isBadRequest());
        body.put("name", "Edited");
        body.put("registeredDate", "2026-02-03");
        http.perform(put("/patients/{id}", id).contentType("application/json").content(json.writeValueAsBytes(body)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Edited"));
        body.remove("registeredDate");
        body.put("email", "john.doe@example.com");
        http.perform(put("/patients/{id}", id).contentType("application/json").content(json.writeValueAsBytes(body)))
            .andExpect(status().isBadRequest());
        Patient stored = patients.findById(id).orElseThrow();
        assertThat(stored.getRegisteredDate()).isEqualTo("2025-01-01");
        assertThat(stored.getEmail()).isEqualTo("sample@example.com");
        http.perform(delete("/patients/{id}", id)).andExpect(status().isNoContent());
        assertThat(patients.existsById(id)).isFalse();
        verifyNoMoreInteractions(billing, kafka);
    }

    @Test void rejectsInvalidFieldsBeforeCallingDownstreamServices() throws Exception {
        for (var entry : Map.of("name", " ", "email", "invalid", "address", "a".repeat(256),
                "dateOfBirth", "2025-02-29", "registeredDate", "").entrySet()) {
            var body = input();
            body.put(entry.getKey(), entry.getValue());
            http.perform(post("/patients").contentType("application/json").content(json.writeValueAsBytes(body)))
                .andExpect(status().isBadRequest());
        }
        assertThat(patients.count()).isEqualTo(15);
        verifyNoInteractions(billing, kafka);
    }
}

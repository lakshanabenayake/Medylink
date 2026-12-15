package com.pm.patientservice.service;

import com.pm.patientservice.dto.*;
import com.pm.patientservice.mapper.PatientMapper;
import com.pm.patientservice.exception.*;
import com.pm.patientservice.repository.PatientRepository;
import com.pm.patientservice.grpc.BillingServiceGrpcClient;
import com.pm.patientservice.kafka.KafkaProducer;
import org.springframework.stereotype.Service;
import java.util.*;

@Service
public class PatientService {
    private final PatientRepository patients;
    private final BillingServiceGrpcClient billing;
    private final KafkaProducer events;
    public PatientService(PatientRepository patients, BillingServiceGrpcClient billing, KafkaProducer events) {
        this.patients = patients;
        this.billing = billing;
        this.events = events;
    }
    public List<PatientResponseDTO> getPatients() {
        return patients.findAll().stream().map(PatientMapper::toDTO).toList();
    }
    public PatientResponseDTO createPatient(PatientRequestDTO input) {
        if (patients.existsByEmail(input.email())) throw new EmailAlreadyExistsException();
        var saved = patients.save(PatientMapper.toModel(input));
        billing.createBillingAccount(saved.getId().toString(), saved.getName(), saved.getEmail());
        events.sendEvent(saved);
        return PatientMapper.toDTO(saved);
    }
    public PatientResponseDTO updatePatient(UUID id, PatientRequestDTO input) {
        var p = patients.findById(id).orElseThrow(PatientNotFoundException::new);
        if (patients.existsByEmailAndIdNot(input.email(), id)) throw new EmailAlreadyExistsException();
        PatientMapper.update(p, input);
        return PatientMapper.toDTO(patients.save(p));
    }
    public void deletePatient(UUID id) { patients.deleteById(id); }
}

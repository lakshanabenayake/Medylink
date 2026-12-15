package com.pm.patientservice.controller;

import com.pm.patientservice.dto.*;
import com.pm.patientservice.dto.validators.CreatePatientValidationGroup;
import com.pm.patientservice.service.PatientService;
import jakarta.validation.groups.Default;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.*;

@RestController
@RequestMapping("/patients")
@Tag(name="Patient",description="Manage patients")
public class PatientController {
    private final PatientService service;
    public PatientController(PatientService service) { this.service = service; }

    @GetMapping @Operation(summary="List patients")
    public List<PatientResponseDTO> list() { return service.getPatients(); }

    @PostMapping @Operation(summary="Register a patient")
    public PatientResponseDTO create(
        @Validated({Default.class, CreatePatientValidationGroup.class}) @RequestBody PatientRequestDTO dto) {
        return service.createPatient(dto);
    }

    @PutMapping("/{id}") @Operation(summary="Update a patient")
    public PatientResponseDTO update(@PathVariable("id") UUID id,
        @Validated(Default.class) @RequestBody PatientRequestDTO dto) {
        return service.updatePatient(id, dto);
    }

    @DeleteMapping("/{id}") @Operation(summary="Delete a patient")
    public ResponseEntity<Void> delete(@PathVariable("id") UUID id) {
        service.deletePatient(id);
        return ResponseEntity.noContent().build();
    }
}

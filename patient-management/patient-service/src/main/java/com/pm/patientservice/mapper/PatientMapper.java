package com.pm.patientservice.mapper;

import com.pm.patientservice.dto.*;
import com.pm.patientservice.model.Patient;
import java.time.LocalDate;

public final class PatientMapper {
    public static PatientResponseDTO toDTO(Patient p) {
        return new PatientResponseDTO(p.getId().toString(), p.getName(), p.getEmail(),
            p.getAddress(), p.getDateOfBirth().toString());
    }
    public static Patient toModel(PatientRequestDTO input) {
        var p = new Patient();
        p.setRegisteredDate(LocalDate.parse(input.registeredDate()));
        update(p, input);
        return p;
    }
    public static void update(Patient p, PatientRequestDTO input) {
        p.setDateOfBirth(LocalDate.parse(input.dateOfBirth()));
        p.setName(input.name());
        p.setEmail(input.email());
        p.setAddress(input.address());
    }
}

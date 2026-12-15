package com.pm.patientservice.dto;

import jakarta.validation.constraints.*;
import com.pm.patientservice.dto.validators.CreatePatientValidationGroup;

public record PatientRequestDTO(
    @NotBlank(message="Name is required") @Size(max=100,message="Name cannot exceed 100 characters") String name,
    @NotBlank(message="Email is required") @Size(max=255) @Email(message="Email should be valid") String email,
    @Size(max=255) @NotBlank(message="Address is required") String address,
    @NotBlank(message="Date of birth is required") String dateOfBirth,
    @NotBlank(groups=CreatePatientValidationGroup.class,message="Registered date is required") String registeredDate
) {}

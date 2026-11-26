package com.pharmasync.shared.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record PrescriptionDto(
        @NotBlank(message = "Prescriber registration number is required")
        String prescriberRegNo,
        @NotBlank(message = "Patient name is required")
        String patientName,
        @NotNull(message = "Prescription date is required")
        LocalDate prescriptionDate
) {}

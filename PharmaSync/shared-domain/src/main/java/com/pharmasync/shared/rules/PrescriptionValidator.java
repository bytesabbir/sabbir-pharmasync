package com.pharmasync.shared.rules;

import com.pharmasync.shared.dto.PrescriptionDto;

/**
 * FR8: Validates that prescription-only medicines have complete prescription records.
 */
public final class PrescriptionValidator {

    private PrescriptionValidator() {
    }

    public static void validateIfRequired(boolean requiresPrescription, PrescriptionDto prescription) {
        if (!requiresPrescription) {
            return;
        }
        if (prescription == null) {
            throw new IllegalArgumentException("Prescription record is mandatory for prescription-only medicines.");
        }
        if (prescription.prescriberRegNo() == null || prescription.prescriberRegNo().isBlank()) {
            throw new IllegalArgumentException("Prescriber registration number is required.");
        }
        if (prescription.patientName() == null || prescription.patientName().isBlank()) {
            throw new IllegalArgumentException("Patient name is required for prescription-only sales.");
        }
        if (prescription.prescriptionDate() == null) {
            throw new IllegalArgumentException("Prescription date is required.");
        }
    }
}

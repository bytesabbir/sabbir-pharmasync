package com.pharmasync.headoffice.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "central_prescriptions")
public class CentralPrescriptionEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id", nullable = false, unique = true)
    private CentralSaleEntity sale;

    @Column(nullable = false, length = 30)
    private String branchId;

    @Column(nullable = false, length = 80)
    private String prescriberRegNo;

    @Column(nullable = false, length = 120)
    private String patientName;

    @Column(nullable = false)
    private LocalDate prescriptionDate;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public CentralSaleEntity getSale() { return sale; }
    public void setSale(CentralSaleEntity sale) { this.sale = sale; }

    public String getBranchId() { return branchId; }
    public void setBranchId(String branchId) { this.branchId = branchId; }

    public String getPrescriberRegNo() { return prescriberRegNo; }
    public void setPrescriberRegNo(String prescriberRegNo) { this.prescriberRegNo = prescriberRegNo; }

    public String getPatientName() { return patientName; }
    public void setPatientName(String patientName) { this.patientName = patientName; }

    public LocalDate getPrescriptionDate() { return prescriptionDate; }
    public void setPrescriptionDate(LocalDate prescriptionDate) { this.prescriptionDate = prescriptionDate; }
}

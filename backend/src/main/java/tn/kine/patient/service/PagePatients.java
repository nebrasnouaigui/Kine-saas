package tn.kine.patient.service;

import java.util.List;

public record PagePatients(List<PatientResume> content, int page, int size, long totalElements) {}

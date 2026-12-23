package tn.kine.audit.service;

import java.util.List;

public record PageAudit(List<EntreeAudit> content, int page, int size, long totalElements) {}

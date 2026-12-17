package com.foodbridge.controller;

import com.foodbridge.entity.User;
import com.foodbridge.service.AuthService;
import com.foodbridge.service.ReportExportService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportExportService reportExportService;
    private final AuthService authService;

    public ReportController(ReportExportService reportExportService, AuthService authService) {
        this.reportExportService = reportExportService;
        this.authService = authService;
    }

    @GetMapping(value = "/donor/certificate.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasAnyRole('DONOR','ADMIN')")
    public ResponseEntity<byte[]> donorCertificate(Authentication auth) {
        User actor = authService.getByEmail(auth.getName());
        byte[] pdf = reportExportService.generateDonorImpactCertificatePdf(actor);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"foodbridge-impact-certificate.pdf\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(pdf);
    }

    @GetMapping(value = "/export/donations.csv", produces = "text/csv;charset=UTF-8")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> exportDonationsCsv() {
        return csvDownload("foodbridge-donations.csv", reportExportService.exportDonationsCsv());
    }

    @GetMapping(value = "/export/users.csv", produces = "text/csv;charset=UTF-8")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> exportUsersCsv() {
        return csvDownload("foodbridge-users.csv", reportExportService.exportUsersCsv());
    }

    @GetMapping(value = "/export/deliveries.csv", produces = "text/csv;charset=UTF-8")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> exportDeliveriesCsv() {
        return csvDownload("foodbridge-deliveries.csv", reportExportService.exportDeliveriesCsv());
    }

    private ResponseEntity<byte[]> csvDownload(String filename, String content) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(content.getBytes(StandardCharsets.UTF_8));
    }
}

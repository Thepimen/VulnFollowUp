package com.vulnfollowup.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.vulnfollowup.dto.ApiDtos.DashboardSummaryResponseDto;
import com.vulnfollowup.service.DashboardService;

/**
 * Controlador REST delgado para el cuadro de mando ejecutivo de vulnerabilidades y riesgo DORA.
 * Delega la agregación SQL en {@link DashboardService}.
 */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/summary")
    public ResponseEntity<DashboardSummaryResponseDto> getSummary() {
        return ResponseEntity.ok(dashboardService.getSummary());
    }
}

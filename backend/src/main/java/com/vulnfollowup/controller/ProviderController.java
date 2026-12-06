package com.vulnfollowup.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.vulnfollowup.dto.ApiDtos.IctProviderDto;
import com.vulnfollowup.dto.ApiDtos.IctProviderUpsertRequestDto;
import com.vulnfollowup.dto.ApiDtos.ProviderDoraReportDto;
import com.vulnfollowup.service.ProviderService;

import jakarta.validation.Valid;

/**
 * Controlador REST delgado para proveedores TIC (módulo SGE / EU DORA Capítulo V).
 * Delega la lógica de negocio y transacciones en {@link ProviderService}.
 */
@RestController
@RequestMapping("/api/providers")
public class ProviderController {

    private final ProviderService providerService;

    public ProviderController(ProviderService providerService) {
        this.providerService = providerService;
    }

    @GetMapping
    public ResponseEntity<List<IctProviderDto>> listProviders(
            @RequestParam(required = false) String criticality,
            @RequestParam(required = false) String contractStatus,
            @RequestParam(required = false) Boolean atRiskOnly
    ) {
        return ResponseEntity.ok(providerService.listProviders(criticality, contractStatus, atRiskOnly));
    }

    @PostMapping
    public ResponseEntity<IctProviderDto> createProvider(@Valid @RequestBody IctProviderUpsertRequestDto body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(providerService.createProvider(body));
    }

    @PutMapping("/{id}")
    public ResponseEntity<IctProviderDto> updateProvider(
            @PathVariable Integer id,
            @Valid @RequestBody IctProviderUpsertRequestDto body
    ) {
        return ResponseEntity.ok(providerService.updateProvider(id, body));
    }

    @GetMapping("/{id}/report")
    public ResponseEntity<ProviderDoraReportDto> getDoraReport(@PathVariable Integer id) {
        return ResponseEntity.ok(providerService.getDoraReport(id));
    }
}

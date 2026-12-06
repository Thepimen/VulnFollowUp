package com.vulnfollowup.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.vulnfollowup.dto.ApiDtos.AssetCreateRequestDto;
import com.vulnfollowup.dto.ApiDtos.AssetDto;
import com.vulnfollowup.dto.ApiDtos.PaginatedResponseDto;
import com.vulnfollowup.service.AssetService;

import jakarta.validation.Valid;

/**
 * Controlador REST delgado para el inventario de activos tecnológicos vinculados a proveedores TIC.
 * Delega el filtrado SQL, la paginación y las transacciones en {@link AssetService}.
 */
@RestController
@RequestMapping("/api/assets")
public class AssetController {

    private final AssetService assetService;

    public AssetController(AssetService assetService) {
        this.assetService = assetService;
    }

    @GetMapping
    public ResponseEntity<PaginatedResponseDto<AssetDto>> listAssets(
            @RequestParam(required = false) Integer providerId,
            @RequestParam(required = false) String criticality,
            @RequestParam(required = false) String environment,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(
                assetService.listAssets(providerId, criticality, environment, search, page, size));
    }

    @PostMapping
    public ResponseEntity<AssetDto> createAsset(@Valid @RequestBody AssetCreateRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(assetService.createAsset(request));
    }
}

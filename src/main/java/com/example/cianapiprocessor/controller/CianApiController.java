package com.example.cianapiprocessor.controller;

import com.example.cianapiprocessor.model.Apartment;
import com.example.cianapiprocessor.repository.ApartmentRepository;
import com.example.cianapiprocessor.service.CianApiService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/apartments")
public class CianApiController {
    private final CianApiService cianApiService;
    private final ApartmentRepository apartmentRepository;
    
    public CianApiController(CianApiService cianApiService, ApartmentRepository apartmentRepository) {
        this.cianApiService = cianApiService;
        this.apartmentRepository = apartmentRepository;
    }
    
    @PostMapping
    public ResponseEntity<String> processApartments() {
        try {
            cianApiService.processApartmentData();
            return ResponseEntity.ok("Apartments data processed successfully");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Error processing apartments data: " + e.getMessage());
        }
    }
    
    @GetMapping
    public ResponseEntity<List<Apartment>> getAllApartments() {
        List<Apartment> apartments = apartmentRepository.findAll();
        return ResponseEntity.ok(apartments);
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<Apartment> getApartmentById(@PathVariable Long id) {
        return apartmentRepository.findById(id)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }
} 
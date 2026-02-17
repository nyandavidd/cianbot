package com.example.cianapiprocessor.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_apartments")
@Data
public class UserApartment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false)
    private Double latitude;

    @Column(nullable = false)
    private Double longitude;

    @Column(name = "building_type", nullable = false)
    private String buildingType;

    @Column(name = "apartment_type", nullable = false)
    private String apartmentType;

    @Column(name = "floor_number", nullable = false)
    private Integer floorNumber;

    @Column(name = "floors_count", nullable = false)
    private Integer floorsCount;

    @Column(name = "rooms_count", nullable = false)
    private Integer roomsCount;

    @Column(name = "total_area", nullable = false)
    private Double totalArea;

    @Column(name = "kitchen_area", nullable = false)
    private Double kitchenArea;

    @Column(name = "predicted_price")
    private Double predictedPrice;

    @Column(name = "created_at")
    private LocalDateTime createdAt;
} 
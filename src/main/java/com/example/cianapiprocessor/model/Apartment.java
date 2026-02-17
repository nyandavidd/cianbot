package com.example.cianapiprocessor.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "apartments")
public class Apartment {
    @Id
    private Long id;
    
    private String url;
    private Integer price;
    private LocalDateTime time;
    private LocalDateTime timePublish;
    private LocalDateTime timeCreation;
    private String phone;
    private String personType;
    private String region;
    private String city;
    private String address;
    private String metro;
    private Integer roomsCount;
    private Integer floorNumber;
    private Integer floorsCount;
    private Double area;
    private Double areaKitchen;
    private Double areaLiving;
    private Double areaLand;
    private Integer buildingYear;
    private String dealType;
    private String repairType;
    private String images;
    private String description;
    private String category;
    private String subcategory;
    private Integer categoryId;
    private Integer regionId;
    private Integer cityId;
    private Double latitude;
    private Double longitude;
    private String layout;
    private String classType;
    private String conditionType;
    private Long publishedUserId;
    private Long cianUserId;
    private String buildingMaterialType;
} 
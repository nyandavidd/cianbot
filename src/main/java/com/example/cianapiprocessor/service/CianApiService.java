package com.example.cianapiprocessor.service;

import com.example.cianapiprocessor.model.Apartment;
import com.example.cianapiprocessor.repository.ApartmentRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Service
public class CianApiService {
    private static final Logger logger = LoggerFactory.getLogger(CianApiService.class);
    private final RestTemplate restTemplate;
    private final ApartmentRepository apartmentRepository;
    private final ObjectMapper objectMapper;
    
    @Value("${cian.api.url}")
    private String apiUrl;
    
    @Value("${cian.api.login}")
    private String login;
    
    @Value("${cian.api.token}")
    private String token;
    
    public CianApiService(RestTemplate restTemplate, ApartmentRepository apartmentRepository, ObjectMapper objectMapper) {
        this.restTemplate = restTemplate;
        this.apartmentRepository = apartmentRepository;
        this.objectMapper = objectMapper;
    }
    
    // Запуск каждые 24 часа - 86400000 миллисекунд
    // @Scheduled(fixedRate = 3600000) - каждый час
    //@Scheduled(fixedRate = 86400000)
    @Scheduled(fixedRate = 5000) // 1000 - 1сек
    public void scheduledApartmentUpdate() {
        logger.info("Starting scheduled apartment update at {}", LocalDateTime.now());
        processApartmentData();
        logger.info("Completed scheduled apartment update at {}", LocalDateTime.now());
    }
    
    @Transactional
    public void processApartmentData() {
        try {
            String currentDate = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
            String url = String.format("%s?login=%s&token=%s&category_id=1&deal_id=1&date1=%s&limit=700",
                apiUrl, login, token, currentDate);
            
            logger.info("Making request to CIAN API with URL: {}", url);


            Map<String, Object> response = restTemplate.getForObject(url, Map.class);
            logger.info("Received response from CIAN API: {}", response);
            
            if (response == null) {
                logger.error("Received null response from CIAN API");
                throw new RuntimeException("Received null response from CIAN API");
            }
            
            if (!"ok".equals(response.get("status"))) {
                logger.error("API returned non-ok status: {}", response.get("status"));
                throw new RuntimeException("API returned non-ok status: " + response.get("status"));
            }
            
            List<Map<String, Object>> data = (List<Map<String, Object>>) response.get("data");
            if (data == null || data.isEmpty()) {
                logger.info("No apartments found for the given criteria");
                return;
            }
            
            logger.info("Found {} apartments to process", data.size());


            // Создаем список CompletableFuture для асинхронной обработки
            List<CompletableFuture<Void>> futures = data.stream()
                .map(apartmentData -> CompletableFuture.runAsync(() -> {
                    try {
                        Apartment apartment = mapToApartment(apartmentData);
                        
                        // Проверяем, существует ли уже такая квартира в базе
                        Optional<Apartment> existingApartment = apartmentRepository.findById(apartment.getId());
                        
                        if (existingApartment.isPresent()) {
                            logger.info("Apartment with ID {} already exists, skipping", apartment.getId());
                            return;
                        }
                        
                        logger.info("Saving new apartment to database: {}", apartment);
                        
                        // Сохраняем квартиру в базу данных
                        Apartment savedApartment = apartmentRepository.save(apartment);
                        
                        // Проверяем, что квартира успешно сохранена
                        if (savedApartment != null) {
                            logger.info("Successfully saved apartment with ID: {}", savedApartment.getId());
                            logger.info("Apartment details: price={}, rooms={}, area={}, address={}", 
                                savedApartment.getPrice(), 
                                savedApartment.getRoomsCount(),
                                savedApartment.getArea(),
                                savedApartment.getAddress());
                        } else {
                            logger.error("Failed to save apartment: {}", apartment);
                        }
                    } catch (Exception e) {
                        logger.error("Error processing apartment data: {}", apartmentData, e);
                    }
                }))
                .collect(Collectors.toList());
            
            // Ждем завершения всех задач
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

            afterBatchWrittenPause();

        } catch (Exception e) {
            logger.error("Error in processApartmentData", e);
            throw e;
        }
    }

    private void afterBatchWrittenPause() {
        long totalApartments = apartmentRepository.count();
        logger.info("Total apartments in database: {}", totalApartments);
        sleepMillis(5000);
    }

    private static void sleepMillis(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private Apartment mapToApartment(Map<String, Object> data) {
        Apartment apartment = new Apartment();
        
        // Required fields with null checks
        apartment.setId(getLongValue(data, "Id"));
        apartment.setPrice(getIntegerValue(data, "price"));
        apartment.setTime(parseDateTime(getStringValue(data, "time")));
        apartment.setTimePublish(parseDateTime(getStringValue(data, "time_publish")));
        apartment.setTimeCreation(parseDateTime(getStringValue(data, "time_creation")));
        apartment.setPhone(getStringValue(data, "phone"));
        apartment.setPersonType(getStringValue(data, "person_type"));
        apartment.setCity(getStringValue(data, "city"));
        apartment.setAddress(getStringValue(data, "address"));
        apartment.setMetro(getStringValue(data, "metro"));
        apartment.setRoomsCount(getIntegerValue(data, "rooms_count"));
        apartment.setFloorNumber(getIntegerValue(data, "floor_number"));
        apartment.setFloorsCount(getIntegerValue(data, "floors_count"));
        apartment.setArea(getDoubleValue(data, "area"));
        apartment.setAreaKitchen(getDoubleValue(data, "area_kitchen"));
        apartment.setAreaLiving(getDoubleValue(data, "area_living"));
        apartment.setDealType(getStringValue(data, "deal_type"));
        apartment.setCategory(getStringValue(data, "category"));
        apartment.setCategoryId(getIntegerValue(data, "category_Id"));
        apartment.setCityId(getIntegerValue(data, "city_Id"));
        
        // Optional fields
        apartment.setUrl(getStringValue(data, "url"));
        apartment.setRegion(getStringValue(data, "region"));
        apartment.setAreaLand(getDoubleValue(data, "area_land"));
        apartment.setBuildingYear(getIntegerValue(data, "building_year"));
        apartment.setRepairType(getStringValue(data, "repair_type"));
        apartment.setImages(getStringValue(data, "images"));
        apartment.setDescription(getStringValue(data, "description"));
        apartment.setSubcategory(getStringValue(data, "subcategory"));
        apartment.setRegionId(getIntegerValue(data, "region_Id"));
        
        // Coordinates
        Map<String, Object> coords = (Map<String, Object>) data.get("coords");
        if (coords != null) {
            apartment.setLatitude(getDoubleValue(coords, "lat"));
            apartment.setLongitude(getDoubleValue(coords, "lng"));
        }
        
        // Additional optional fields
        apartment.setLayout(getStringValue(data, "layout"));
        apartment.setClassType(getStringValue(data, "class_type"));
        apartment.setConditionType(getStringValue(data, "condition_type"));
        apartment.setPublishedUserId(getLongValue(data, "published_user_id"));
        apartment.setCianUserId(getLongValue(data, "cian_user_id"));
        apartment.setBuildingMaterialType(getStringValue(data, "building_material_type"));
        
        return apartment;
    }
    
    private String getStringValue(Map<String, Object> data, String key) {
        Object value = data.get(key);
        return value != null ? value.toString() : null;
    }
    
    private Integer getIntegerValue(Map<String, Object> data, String key) {
        Object value = data.get(key);
        return value != null ? Integer.valueOf(value.toString()) : null;
    }
    
    private Long getLongValue(Map<String, Object> data, String key) {
        Object value = data.get(key);
        return value != null ? Long.valueOf(value.toString()) : null;
    }
    
    private Double getDoubleValue(Map<String, Object> data, String key) {
        Object value = data.get(key);
        return value != null ? Double.valueOf(value.toString()) : null;
    }
    
    private LocalDateTime parseDateTime(String dateTimeStr) {
        if (dateTimeStr == null) {
            return null;
        }
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        return LocalDateTime.parse(dateTimeStr, formatter);
    }
} 
package com.example.cianapiprocessor.service;

import com.example.cianapiprocessor.model.Apartment;
import com.example.cianapiprocessor.repository.ApartmentRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Тесты CianApiService")
class CianApiServiceTest {

    @Mock
    private RestTemplate restTemplate;

    @Mock
    private ApartmentRepository apartmentRepository;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private CianApiService cianApiService;

    private Map<String, Object> validApiResponse;

    @BeforeEach
    void setUp() {
        // Настройка значений @Value-полей
        ReflectionTestUtils.setField(cianApiService, "apiUrl", "https://api.cian.ru");
        ReflectionTestUtils.setField(cianApiService, "login", "test_login");
        ReflectionTestUtils.setField(cianApiService, "token", "test_token");

        // Подготовка валидного ответа API
        validApiResponse = new HashMap<>();
        validApiResponse.put("status", "ok");

        Map<String, Object> apartmentData = new HashMap<>();
        apartmentData.put("Id", 12345L);
        apartmentData.put("price", 5000000);
        apartmentData.put("time", "2026-01-15 10:30:00");
        apartmentData.put("time_publish", "2026-01-14 09:00:00");
        apartmentData.put("time_creation", "2026-01-13 08:00:00");
        apartmentData.put("phone", "+79991234567");
        apartmentData.put("person_type", "owner");
        apartmentData.put("city", "Санкт-Петербург");
        apartmentData.put("address", "ул. Невский, д. 1");
        apartmentData.put("metro", "Невский проспект");
        apartmentData.put("rooms_count", 2);
        apartmentData.put("floor_number", 5);
        apartmentData.put("floors_count", 9);
        apartmentData.put("area", 45.5);
        apartmentData.put("area_kitchen", 8.0);
        apartmentData.put("area_living", 30.0);
        apartmentData.put("deal_type", "sale");
        apartmentData.put("category", "flat");
        apartmentData.put("category_Id", 1);
        apartmentData.put("city_Id", 2);
        apartmentData.put("url", "https://cian.ru/12345");
        apartmentData.put("region", "СПб");
        apartmentData.put("building_year", 2020);
        apartmentData.put("repair_type", "euro");
        apartmentData.put("images", "url1,url2");
        apartmentData.put("description", "Просторная квартира");
        apartmentData.put("subcategory", "2-к");
        apartmentData.put("region_Id", 3);

        Map<String, Object> coords = new HashMap<>();
        coords.put("lat", 59.9311);
        coords.put("lng", 30.3609);
        apartmentData.put("coords", coords);

        validApiResponse.put("data", List.of(apartmentData));
    }

    @Test
    @DisplayName("Успешная обработка данных: квартиры сохраняются в БД")
    void processApartmentData_Success() {
        // Arrange
        when(restTemplate.getForObject(anyString(), eq(Map.class))).thenReturn(validApiResponse);
        when(apartmentRepository.findById(anyLong())).thenReturn(Optional.empty());
        when(apartmentRepository.save(any(Apartment.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        cianApiService.processApartmentData();

        // Assert
        verify(apartmentRepository, times(1)).save(any(Apartment.class));
        verify(apartmentRepository, times(1)).findById(12345L);
    }

    @Test
    @DisplayName("Выброс исключения при null-ответе от API")
    void processApartmentData_NullResponse_ThrowsException() {
        // Arrange
        when(restTemplate.getForObject(anyString(), eq(Map.class))).thenReturn(null);

        // Act & Assert
        RuntimeException exception = assertThrows(RuntimeException.class,
                () -> cianApiService.processApartmentData());
        assertTrue(exception.getMessage().contains("null response"));
    }

    @Test
    @DisplayName("Выброс исключения при статусе API, отличном от ok")
    void processApartmentData_NonOkStatus_ThrowsException() {
        // Arrange
        Map<String, Object> errorResponse = new HashMap<>();
        errorResponse.put("status", "error");
        errorResponse.put("error", "Invalid token");
        when(restTemplate.getForObject(anyString(), eq(Map.class))).thenReturn(errorResponse);

        // Act & Assert
        RuntimeException exception = assertThrows(RuntimeException.class,
                () -> cianApiService.processApartmentData());
        assertTrue(exception.getMessage().contains("non-ok status"));
    }

    @Test
    @DisplayName("Пустой список данных не вызывает ошибок и сохранений")
    void processApartmentData_EmptyData_NoSave() {
        // Arrange
        Map<String, Object> emptyResponse = new HashMap<>();
        emptyResponse.put("status", "ok");
        emptyResponse.put("data", List.of());
        when(restTemplate.getForObject(anyString(), eq(Map.class))).thenReturn(emptyResponse);
        when(apartmentRepository.count()).thenReturn(0L);

        // Act
        cianApiService.processApartmentData();

        // Assert
        verify(apartmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Существующая квартира не сохраняется повторно")
    void processApartmentData_DuplicateApartment_SkipsSave() {
        // Arrange
        when(restTemplate.getForObject(anyString(), eq(Map.class))).thenReturn(validApiResponse);
        Apartment existingApartment = new Apartment();
        existingApartment.setId(12345L);
        when(apartmentRepository.findById(12345L)).thenReturn(Optional.of(existingApartment));

        // Act
        cianApiService.processApartmentData();

        // Assert
        verify(apartmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Исключение от RestTemplate пробрасывается наверх")
    void processApartmentData_ApiException_Throws() {
        // Arrange
        when(restTemplate.getForObject(anyString(), eq(Map.class)))
                .thenThrow(new RestClientException("Connection timeout"));

        // Act & Assert
        assertThrows(RuntimeException.class,
                () -> cianApiService.processApartmentData());
    }

    @Test
    @DisplayName("Корректное заполнение всех полей Apartment")
    void mapToApartment_FullData_CorrectFields() {
        // Arrange
        when(restTemplate.getForObject(anyString(), eq(Map.class))).thenReturn(validApiResponse);
        when(apartmentRepository.findById(anyLong())).thenReturn(Optional.empty());

        // Act
        cianApiService.processApartmentData();

        // Assert - захват сохранённой квартиры
        var captor = org.mockito.ArgumentCaptor.forClass(Apartment.class);
        verify(apartmentRepository).save(captor.capture());
        Apartment saved = captor.getValue();

        assertAll(
                () -> assertEquals(12345L, saved.getId()),
                () -> assertEquals(5000000, saved.getPrice()),
                () -> assertEquals("Санкт-Петербург", saved.getCity()),
                () -> assertEquals("ул. Невский, д. 1", saved.getAddress()),
                () -> assertEquals(2, saved.getRoomsCount()),
                () -> assertEquals(45.5, saved.getArea()),
                () -> assertEquals(59.9311, saved.getLatitude()),
                () -> assertEquals(30.3609, saved.getLongitude()),
                () -> assertEquals("sale", saved.getDealType())
        );
    }
}
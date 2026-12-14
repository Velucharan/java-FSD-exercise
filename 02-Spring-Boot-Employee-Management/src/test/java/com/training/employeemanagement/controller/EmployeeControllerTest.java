package com.training.employeemanagement.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.training.employeemanagement.common.exception.DuplicateEmployeeException;
import com.training.employeemanagement.common.exception.ResourceNotFoundException;
import com.training.employeemanagement.dto.EmployeeRequest;
import com.training.employeemanagement.dto.EmployeeResponse;
import com.training.employeemanagement.service.EmployeeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(EmployeeController.class)
class EmployeeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private EmployeeService service;

    private EmployeeRequest validRequest(String email, String mobile) {
        EmployeeRequest r = new EmployeeRequest();
        r.setFirstName("Arun");
        r.setLastName("Kumar");
        r.setEmail(email);
        r.setMobileNumber(mobile);
        r.setDateOfBirth(LocalDate.now().minusYears(28));
        r.setGender("MALE");
        r.setDepartment("IT");
        r.setDesignation("Software Developer");
        r.setSalary(45000.00);
        r.setJoiningDate(LocalDate.now().plusDays(10));
        r.setEmploymentType("FULL_TIME");
        r.setExperience(3);
        r.setSkills(List.of("Java", "Spring Boot", "MongoDB"));
        r.setPinCode("600119");
        r.setAddress("Sholinganallur, Chennai, Tamil Nadu");
        return r;
    }

    private EmployeeResponse sampleResponse(Double salary) {
        return new EmployeeResponse(
                1, "Arun", "Kumar", "arun@gmail.com", "9876543210",
                LocalDate.now().minusYears(28), "MALE", "IT", "Software Developer",
                salary, LocalDate.now().plusDays(10), "FULL_TIME", 3,
                List.of("Java", "Spring Boot", "MongoDB"), "600119",
                "Sholinganallur, Chennai, Tamil Nadu"
        );
    }

    @Test
    void crudAndFilterEndpoints_workEndToEnd() throws Exception {
        EmployeeResponse created = sampleResponse(45000.00);
        EmployeeResponse updatedResp = sampleResponse(55000.00);

        when(service.createEmployee(any(EmployeeRequest.class))).thenReturn(created);
        when(service.getAllEmployees()).thenReturn(List.of(created));
        when(service.getEmployeeById(1)).thenReturn(created);
        when(service.getByDepartment("IT")).thenReturn(List.of(created));
        when(service.getByType("FULL_TIME")).thenReturn(List.of(created));
        when(service.searchByFirstName("aru")).thenReturn(List.of(created));
        when(service.getHighestPaidEmployee()).thenReturn(created);
        when(service.updateEmployee(eq(1), any(EmployeeRequest.class))).thenReturn(updatedResp);
        doNothing().when(service).deleteEmployee(1);

        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest("arun@gmail.com", "9876543210"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Employee created successfully"))
                .andExpect(jsonPath("$.data.employeeId").value(1))
                .andExpect(jsonPath("$.data.department").value("IT"));

        mockMvc.perform(get("/api/employees"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        mockMvc.perform(get("/api/employees/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("arun@gmail.com"));

        mockMvc.perform(get("/api/employees/department/IT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        mockMvc.perform(get("/api/employees/type/FULL_TIME"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        mockMvc.perform(get("/api/employees/search").param("firstName", "aru"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        mockMvc.perform(get("/api/employees/highest-paid"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.firstName").value("Arun"));

        EmployeeRequest updated = validRequest("arun@gmail.com", "9876543210");
        updated.setSalary(55000.00);

        mockMvc.perform(put("/api/employees/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updated)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.salary").value(55000.0));

        mockMvc.perform(delete("/api/employees/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Employee deleted successfully"));
    }

    @Test
    void negativeTestCases_returnExpectedHttpStatuses() throws Exception {
        when(service.createEmployee(any(EmployeeRequest.class)))
                .thenThrow(new DuplicateEmployeeException("Email is already registered"));
        when(service.getByDepartment("INVALID"))
                .thenThrow(new IllegalArgumentException("Invalid department"));
        when(service.getEmployeeById(999))
                .thenThrow(new ResourceNotFoundException("Employee not found with ID: 999"));

        // Duplicate email -> 409 Conflict
        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest("arun@gmail.com", "9876543211"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        // Validation errors -> 400 Bad Request
        EmployeeRequest invalid = validRequest("bad-email", "123");
        invalid.setPinCode("6001");
        invalid.setSalary(5000.0);
        invalid.setExperience(45);
        invalid.setSkills(List.of("A", "B", "C", "D", "E", "F"));

        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.email").exists())
                .andExpect(jsonPath("$.validationErrors.mobileNumber").exists())
                .andExpect(jsonPath("$.validationErrors.pinCode").exists())
                .andExpect(jsonPath("$.validationErrors.salary").exists())
                .andExpect(jsonPath("$.validationErrors.experience").exists())
                .andExpect(jsonPath("$.validationErrors.skills").exists());

        // Invalid department -> 400 Bad Request
        mockMvc.perform(get("/api/employees/department/INVALID"))
                .andExpect(status().isBadRequest());

        // Unknown ID -> 404 Not Found
        mockMvc.perform(get("/api/employees/999"))
                .andExpect(status().isNotFound());
    }
}

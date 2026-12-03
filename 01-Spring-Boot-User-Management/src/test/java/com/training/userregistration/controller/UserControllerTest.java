package com.training.userregistration.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.training.userregistration.dto.RegisterRequest;
import com.training.userregistration.dto.UpdateUserRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private RegisterRequest createRegisterRequest(String email) {
        RegisterRequest req = new RegisterRequest();
        req.setFirstName("Arun");
        req.setLastName("Kumar");
        req.setEmail(email);
        req.setPassword("StrongPass123");
        req.setMobileNumber("9876543210");
        return req;
    }

    @Test
    void crudFlow_worksEndToEnd() throws Exception {
        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRegisterRequest("arun@example.com"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("arun@example.com"))
                .andExpect(jsonPath("$.password").doesNotExist());

        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/users/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Arun"));

        UpdateUserRequest update = new UpdateUserRequest();
        update.setFirstName("Arun Raj");
        update.setLastName("Kumar");
        update.setEmail("arun@example.com");
        update.setMobileNumber("9876543210");

        mockMvc.perform(put("/api/users/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Arun Raj"));

        mockMvc.perform(delete("/api/users/1"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/users/1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void negativeCases_returnExpectedStatusCodes() throws Exception {
        RegisterRequest valid = createRegisterRequest("arun@example.com");
        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(valid)))
                .andExpect(status().isCreated());

        // Duplicate email -> 409 Conflict
        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(valid)))
                .andExpect(status().isConflict());

        // Invalid input -> 400 Bad Request
        RegisterRequest invalid = new RegisterRequest();
        invalid.setFirstName("");
        invalid.setLastName("Kumar");
        invalid.setEmail("not-an-email");
        invalid.setPassword("short");
        invalid.setMobileNumber("12345");

        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.firstName").exists())
                .andExpect(jsonPath("$.details.email").exists())
                .andExpect(jsonPath("$.details.password").exists())
                .andExpect(jsonPath("$.details.mobileNumber").exists());

        // Unknown ID -> 404 Not Found
        mockMvc.perform(get("/api/users/999"))
                .andExpect(status().isNotFound());
    }
}

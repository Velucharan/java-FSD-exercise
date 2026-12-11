package com.training.userregistration.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.training.userregistration.dto.RegisterRequest;
import com.training.userregistration.dto.UpdateUserRequest;
import com.training.userregistration.dto.UserResponse;
import com.training.userregistration.exception.DuplicateEmailException;
import com.training.userregistration.exception.ResourceNotFoundException;
import com.training.userregistration.model.Status;
import com.training.userregistration.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserController.class)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private UserService userService;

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
    void crudEndpoints_returnApiResponseEnvelope() throws Exception {
        UserResponse created = new UserResponse("675a1f2b", "Arun", "Kumar",
                "arun@example.com", "9876543210", Status.ACTIVE);
        when(userService.register(any(RegisterRequest.class))).thenReturn(created);
        when(userService.getAllUsers()).thenReturn(List.of(created));
        when(userService.getUserById("675a1f2b")).thenReturn(created);

        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRegisterRequest("arun@example.com"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("User registered successfully"))
                .andExpect(jsonPath("$.data.id").value("675a1f2b"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.password").doesNotExist());

        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(1));

        mockMvc.perform(get("/api/users/675a1f2b"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.firstName").value("Arun"));

        UserResponse updatedResp = new UserResponse("675a1f2b", "Arun Raj", "Kumar",
                "arun@example.com", "9876543210", Status.INACTIVE);
        when(userService.updateUser(eq("675a1f2b"), any(UpdateUserRequest.class))).thenReturn(updatedResp);

        UpdateUserRequest update = new UpdateUserRequest();
        update.setFirstName("Arun Raj");
        update.setLastName("Kumar");
        update.setEmail("arun@example.com");
        update.setMobileNumber("9876543210");
        update.setStatus(Status.INACTIVE);

        mockMvc.perform(put("/api/users/675a1f2b")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.firstName").value("Arun Raj"))
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));

        doNothing().when(userService).deleteUser("675a1f2b");
        mockMvc.perform(delete("/api/users/675a1f2b"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("User deleted successfully"));
    }

    @Test
    void negativeCases_returnApiErrorResponse() throws Exception {
        when(userService.register(any(RegisterRequest.class)))
                .thenThrow(new DuplicateEmailException("An account with this email already exists"));

        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRegisterRequest("arun@example.com"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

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

        when(userService.getUserById("999")).thenThrow(new ResourceNotFoundException("User not found with id: 999"));
        mockMvc.perform(get("/api/users/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}

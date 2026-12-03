package com.training.userregistration.service;

import com.training.userregistration.dto.RegisterRequest;
import com.training.userregistration.dto.UpdateUserRequest;
import com.training.userregistration.dto.UserResponse;
import com.training.userregistration.exception.DuplicateEmailException;
import com.training.userregistration.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class UserServiceTest {

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(new BCryptPasswordEncoder());
    }

    private RegisterRequest validRegisterRequest(String email) {
        RegisterRequest req = new RegisterRequest();
        req.setFirstName("  Arun  ");
        req.setLastName(" Kumar ");
        req.setEmail(email);
        req.setPassword("StrongPass123");
        req.setMobileNumber("9876543210");
        return req;
    }

    @Test
    void register_success_normalizesEmailAndTrimsNames() {
        UserResponse response = userService.register(validRegisterRequest("  Arun@Example.COM "));

        assertEquals(1, response.id());
        assertEquals("Arun", response.firstName());
        assertEquals("Kumar", response.lastName());
        assertEquals("arun@example.com", response.email());
        assertEquals("9876543210", response.mobileNumber());
    }

    @Test
    void register_duplicateEmail_throwsDuplicateEmailException() {
        userService.register(validRegisterRequest("arun@example.com"));

        assertThrows(DuplicateEmailException.class,
                () -> userService.register(validRegisterRequest("ARUN@example.com")));
    }

    @Test
    void getAllUsers_and_getUserById_work() {
        userService.register(validRegisterRequest("arun@example.com"));
        userService.register(validRegisterRequest("priya@example.com"));

        List<UserResponse> users = userService.getAllUsers();
        assertEquals(2, users.size());
        assertEquals("priya@example.com", userService.getUserById(2).email());
        assertThrows(ResourceNotFoundException.class, () -> userService.getUserById(99));
    }

    @Test
    void updateUser_success_and_duplicateCollision() {
        userService.register(validRegisterRequest("arun@example.com"));
        userService.register(validRegisterRequest("priya@example.com"));

        UpdateUserRequest update = new UpdateUserRequest();
        update.setFirstName("Arun Raj");
        update.setLastName("Kumar");
        update.setEmail("arun.raj@example.com");
        update.setMobileNumber("9123456789");

        UserResponse updated = userService.updateUser(1, update);
        assertEquals("Arun Raj", updated.firstName());
        assertEquals("arun.raj@example.com", updated.email());

        update.setEmail("priya@example.com");
        assertThrows(DuplicateEmailException.class, () -> userService.updateUser(1, update));
    }

    @Test
    void deleteUser_removesUser_andThrowsIfMissing() {
        userService.register(validRegisterRequest("arun@example.com"));

        userService.deleteUser(1);
        assertTrue(userService.getAllUsers().isEmpty());
        assertThrows(ResourceNotFoundException.class, () -> userService.deleteUser(1));
    }
}

package com.training.userregistration.service;

import com.training.userregistration.dto.RegisterRequest;
import com.training.userregistration.dto.UpdateUserRequest;
import com.training.userregistration.dto.UserResponse;
import com.training.userregistration.exception.DuplicateEmailException;
import com.training.userregistration.exception.ResourceNotFoundException;
import com.training.userregistration.model.Status;
import com.training.userregistration.model.User;
import com.training.userregistration.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, new BCryptPasswordEncoder());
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
    void register_success_normalizesEmailHashesPasswordAndSetsActive() {
        when(userRepository.existsByEmailIgnoreCase("arun@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId("675a1f2b9c8e7d6a5b4c3d2e");
            return u;
        });

        UserResponse response = userService.register(validRegisterRequest("  Arun@Example.COM "));

        assertEquals("675a1f2b9c8e7d6a5b4c3d2e", response.id());
        assertEquals("Arun", response.firstName());
        assertEquals("Kumar", response.lastName());
        assertEquals("arun@example.com", response.email());
        assertEquals("9876543210", response.mobileNumber());
        assertEquals(Status.ACTIVE, response.status());
    }

    @Test
    void register_duplicateEmail_throwsDuplicateEmailException() {
        when(userRepository.existsByEmailIgnoreCase("arun@example.com")).thenReturn(true);

        assertThrows(DuplicateEmailException.class,
                () -> userService.register(validRegisterRequest("ARUN@example.com")));
        verify(userRepository, never()).save(any());
    }

    @Test
    void getAllUsers_and_getUserById_work() {
        User u1 = new User("Arun", "Kumar", "arun@example.com", "hash1", "9876543210", Status.ACTIVE);
        u1.setId("id-1");
        User u2 = new User("Priya", "Nair", "priya@example.com", "hash2", "9876543211", Status.ACTIVE);
        u2.setId("id-2");

        when(userRepository.findAll()).thenReturn(List.of(u1, u2));
        when(userRepository.findById("id-2")).thenReturn(Optional.of(u2));
        when(userRepository.findById("missing")).thenReturn(Optional.empty());

        List<UserResponse> users = userService.getAllUsers();
        assertEquals(2, users.size());
        assertEquals("priya@example.com", userService.getUserById("id-2").email());
        assertThrows(ResourceNotFoundException.class, () -> userService.getUserById("missing"));
    }

    @Test
    void updateUser_success_and_duplicateCollision() {
        User existing = new User("Arun", "Kumar", "arun@example.com", "hash", "9876543210", Status.ACTIVE);
        existing.setId("id-1");

        when(userRepository.findById("id-1")).thenReturn(Optional.of(existing));
        when(userRepository.existsByEmailIgnoreCaseAndIdNot("arun.raj@example.com", "id-1")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateUserRequest update = new UpdateUserRequest();
        update.setFirstName("Arun Raj");
        update.setLastName("Kumar");
        update.setEmail("arun.raj@example.com");
        update.setMobileNumber("9123456789");
        update.setStatus(Status.INACTIVE);

        UserResponse updated = userService.updateUser("id-1", update);
        assertEquals("Arun Raj", updated.firstName());
        assertEquals("arun.raj@example.com", updated.email());
        assertEquals(Status.INACTIVE, updated.status());

        when(userRepository.existsByEmailIgnoreCaseAndIdNot("priya@example.com", "id-1")).thenReturn(true);
        update.setEmail("priya@example.com");
        assertThrows(DuplicateEmailException.class, () -> userService.updateUser("id-1", update));
    }

    @Test
    void deleteUser_removesUser_andThrowsIfMissing() {
        User existing = new User("Arun", "Kumar", "arun@example.com", "hash", "9876543210", Status.ACTIVE);
        existing.setId("id-1");

        when(userRepository.findById("id-1")).thenReturn(Optional.of(existing));
        when(userRepository.findById("missing")).thenReturn(Optional.empty());

        userService.deleteUser("id-1");
        verify(userRepository).delete(existing);
        assertThrows(ResourceNotFoundException.class, () -> userService.deleteUser("missing"));
    }
}

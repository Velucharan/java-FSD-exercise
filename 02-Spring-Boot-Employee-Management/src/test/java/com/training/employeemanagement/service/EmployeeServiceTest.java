package com.training.employeemanagement.service;

import com.training.employeemanagement.common.exception.DuplicateEmployeeException;
import com.training.employeemanagement.common.exception.ResourceNotFoundException;
import com.training.employeemanagement.dto.EmployeeRequest;
import com.training.employeemanagement.dto.EmployeeResponse;
import com.training.employeemanagement.model.Employee;
import com.training.employeemanagement.repository.EmployeeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceTest {

    @Mock
    private EmployeeRepository repository;

    private EmployeeService service;

    @BeforeEach
    void setUp() {
        service = new EmployeeService(repository);
    }

    private EmployeeRequest buildRequest(String firstName, String email, String mobile,
                                         String department, Double salary, LocalDate joiningDate) {
        EmployeeRequest r = new EmployeeRequest();
        r.setFirstName(firstName);
        r.setLastName("Kumar");
        r.setEmail(email);
        r.setMobileNumber(mobile);
        r.setDateOfBirth(LocalDate.now().minusYears(28));
        r.setGender("male");
        r.setDepartment(department);
        r.setDesignation("Software Developer");
        r.setSalary(salary);
        r.setJoiningDate(joiningDate);
        r.setEmploymentType("full_time");
        r.setExperience(3);
        r.setSkills(List.of("Java", "Spring Boot"));
        r.setPinCode("600119");
        r.setAddress("Sholinganallur, Chennai, Tamil Nadu");
        return r;
    }

    private Employee entity(Integer id, String firstName, String email, String department, Double salary) {
        return new Employee(
                id, firstName, "Kumar", email, "9876543210",
                LocalDate.now().minusYears(28), "MALE", department, "Software Developer",
                salary, LocalDate.now().plusDays(5), "FULL_TIME", 3,
                List.of("Java", "Spring Boot"), "600119", "Sholinganallur, Chennai, Tamil Nadu"
        );
    }

    @Test
    void createEmployee_and_duplicateChecks() {
        when(repository.existsByEmailIgnoreCase("arun@gmail.com")).thenReturn(false);
        when(repository.existsByMobileNumber("9876543210")).thenReturn(false);
        when(repository.findTopByOrderByEmployeeIdDesc()).thenReturn(Optional.empty());
        when(repository.save(any(Employee.class))).thenAnswer(inv -> inv.getArgument(0));

        EmployeeResponse created = service.createEmployee(
                buildRequest("Arun", "arun@gmail.com", "9876543210", "it", 45000.0, LocalDate.now().plusDays(5)));
        assertEquals(1, created.employeeId());
        assertEquals("IT", created.department());
        assertEquals("MALE", created.gender());
        assertEquals("FULL_TIME", created.employmentType());
        verify(repository).save(any(Employee.class));

        when(repository.existsByEmailIgnoreCase("arun@gmail.com")).thenReturn(true);
        assertThrows(DuplicateEmployeeException.class, () -> service.createEmployee(
                buildRequest("Bala", "ARUN@gmail.com", "9876543211", "IT", 50000.0, LocalDate.now().plusDays(5))));

        when(repository.existsByEmailIgnoreCase("bala@gmail.com")).thenReturn(false);
        when(repository.existsByMobileNumber("9876543210")).thenReturn(true);
        assertThrows(DuplicateEmployeeException.class, () -> service.createEmployee(
                buildRequest("Bala", "bala@gmail.com", "9876543210", "IT", 50000.0, LocalDate.now().plusDays(5))));
    }

    @Test
    void businessRuleValidations_rejectInvalidInput() {
        EmployeeRequest underAge = buildRequest("Arun", "a@gmail.com", "9876543210", "IT", 45000.0, LocalDate.now().plusDays(5));
        underAge.setDateOfBirth(LocalDate.now().minusYears(17));
        assertThrows(IllegalArgumentException.class, () -> service.createEmployee(underAge));

        EmployeeRequest badDept = buildRequest("Arun", "a@gmail.com", "9876543210", "ADMIN", 45000.0, LocalDate.now().plusDays(5));
        assertThrows(IllegalArgumentException.class, () -> service.createEmployee(badDept));

        EmployeeRequest dupSkills = buildRequest("Arun", "a@gmail.com", "9876543210", "IT", 45000.0, LocalDate.now().plusDays(5));
        dupSkills.setSkills(List.of("Java", "java"));
        assertThrows(IllegalArgumentException.class, () -> service.createEmployee(dupSkills));

        EmployeeRequest implausibleExp = buildRequest("Arun", "a@gmail.com", "9876543210", "IT", 45000.0, LocalDate.now().plusDays(5));
        implausibleExp.setDateOfBirth(LocalDate.now().minusYears(20));
        implausibleExp.setExperience(5);
        assertThrows(IllegalArgumentException.class, () -> service.createEmployee(implausibleExp));
    }

    @Test
    void filterSearchSortAndAnalytics_work() {
        LocalDate d1 = LocalDate.now().plusDays(2);
        LocalDate d2 = LocalDate.now().plusDays(10);

        Employee e1 = entity(1, "Arun", "arun@gmail.com", "IT", 45000.0);
        Employee e2 = entity(2, "Divya", "divya@gmail.com", "IT", 65000.0);
        Employee e3 = entity(3, "Karthik", "karthik@gmail.com", "HR", 35000.0);

        when(repository.findByDepartment("IT")).thenReturn(List.of(e1, e2));
        when(repository.findByEmploymentType("FULL_TIME")).thenReturn(List.of(e1, e2, e3));
        when(repository.findByFirstNameContainingIgnoreCase("div")).thenReturn(List.of(e2));
        when(repository.findAllByOrderBySalaryDesc()).thenReturn(List.of(e2, e1, e3));
        when(repository.findBySalaryGreaterThan(40000.0)).thenReturn(List.of(e1, e2));
        when(repository.findTopByOrderBySalaryDesc()).thenReturn(Optional.of(e2));
        when(repository.findAll()).thenReturn(List.of(e1, e2, e3));
        when(repository.findByJoiningDateGreaterThanEqualAndJoiningDateLessThanEqual(d1, d2))
                .thenReturn(List.of(e1, e2));
        when(repository.findById(99)).thenReturn(Optional.empty());

        assertEquals(2, service.getByDepartment("IT").size());
        assertEquals(3, service.getByType("FULL_TIME").size());
        assertEquals(1, service.searchByFirstName("div").size());

        List<EmployeeResponse> sorted = service.sortBySalaryDesc();
        assertEquals("Divya", sorted.get(0).firstName());
        assertEquals("Karthik", sorted.get(2).firstName());

        assertEquals(2, service.getWithSalaryAbove(40000.0).size());
        assertEquals("Divya", service.getHighestPaidEmployee().firstName());

        Map<String, Double> avg = service.getAverageSalaryByDepartment();
        assertEquals(55000.0, avg.get("IT"));
        assertEquals(35000.0, avg.get("HR"));

        assertEquals(2, service.getJoinedBetween(d1, d2).size());
        assertThrows(ResourceNotFoundException.class, () -> service.getEmployeeById(99));
    }
}

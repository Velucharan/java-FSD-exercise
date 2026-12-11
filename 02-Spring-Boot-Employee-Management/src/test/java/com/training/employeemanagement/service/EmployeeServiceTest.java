package com.training.employeemanagement.service;

import com.training.employeemanagement.dto.EmployeeRequest;
import com.training.employeemanagement.dto.EmployeeResponse;
import com.training.employeemanagement.common.exception.DuplicateEmployeeException;
import com.training.employeemanagement.common.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EmployeeServiceTest {

    private EmployeeService service;

    @BeforeEach
    void setUp() {
        service = new EmployeeService();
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

    @Test
    void createEmployee_and_duplicateChecks() {
        EmployeeResponse created = service.createEmployee(
                buildRequest("Arun", "arun@gmail.com", "9876543210", "it", 45000.0, LocalDate.now().plusDays(5)));
        assertEquals(1, created.employeeId());
        assertEquals("IT", created.department());
        assertEquals("MALE", created.gender());
        assertEquals("FULL_TIME", created.employmentType());

        assertThrows(DuplicateEmployeeException.class, () -> service.createEmployee(
                buildRequest("Bala", "ARUN@gmail.com", "9876543211", "IT", 50000.0, LocalDate.now().plusDays(5))));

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
        LocalDate d3 = LocalDate.now().plusDays(30);

        service.createEmployee(buildRequest("Arun", "arun@gmail.com", "9876543210", "IT", 45000.0, d1));
        service.createEmployee(buildRequest("Divya", "divya@gmail.com", "9876543211", "IT", 65000.0, d2));
        service.createEmployee(buildRequest("Karthik", "karthik@gmail.com", "9876543212", "HR", 35000.0, d3));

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

package com.training.employeemanagement.service;

import com.training.employeemanagement.dto.EmployeeRequest;
import com.training.employeemanagement.dto.EmployeeResponse;
import com.training.employeemanagement.common.exception.DuplicateEmployeeException;
import com.training.employeemanagement.common.exception.ResourceNotFoundException;
import com.training.employeemanagement.model.Employee;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.Period;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class EmployeeService {
    private final List<Employee> employees = new ArrayList<>();
    private int nextId = 1;
    private static final Set<String> DEPARTMENTS = Set.of("IT", "HR", "FINANCE", "MARKETING", "SALES", "OPERATIONS");
    private static final Set<String> GENDERS = Set.of("MALE", "FEMALE", "OTHER");
    private static final Set<String> TYPES = Set.of("FULL_TIME", "PART_TIME", "CONTRACT");

    public EmployeeResponse createEmployee(EmployeeRequest r) {
        validateBusinessRules(r);
        checkDuplicates(r, null);
        Employee e = new Employee(
                nextId++,
                r.getFirstName().trim(),
                r.getLastName().trim(),
                normalize(r.getEmail()),
                r.getMobileNumber(),
                r.getDateOfBirth(),
                upper(r.getGender()),
                upper(r.getDepartment()),
                r.getDesignation().trim(),
                r.getSalary(),
                r.getJoiningDate(),
                upper(r.getEmploymentType()),
                r.getExperience(),
                cleanSkills(r.getSkills()),
                r.getPinCode(),
                r.getAddress().trim()
        );
        employees.add(e);
        return toResponse(e);
    }

    public List<EmployeeResponse> getAllEmployees() {
        return employees.stream().map(this::toResponse).toList();
    }

    public EmployeeResponse getEmployeeById(Integer id) {
        return toResponse(findEmployee(id));
    }

    public EmployeeResponse updateEmployee(Integer id, EmployeeRequest r) {
        Employee e = findEmployee(id);
        validateBusinessRules(r);
        checkDuplicates(r, id);
        e.setFirstName(r.getFirstName().trim());
        e.setLastName(r.getLastName().trim());
        e.setEmail(normalize(r.getEmail()));
        e.setMobileNumber(r.getMobileNumber());
        e.setDateOfBirth(r.getDateOfBirth());
        e.setGender(upper(r.getGender()));
        e.setDepartment(upper(r.getDepartment()));
        e.setDesignation(r.getDesignation().trim());
        e.setSalary(r.getSalary());
        e.setJoiningDate(r.getJoiningDate());
        e.setEmploymentType(upper(r.getEmploymentType()));
        e.setExperience(r.getExperience());
        e.setSkills(cleanSkills(r.getSkills()));
        e.setPinCode(r.getPinCode());
        e.setAddress(r.getAddress().trim());
        return toResponse(e);
    }

    public void deleteEmployee(Integer id) {
        employees.remove(findEmployee(id));
    }

    public List<EmployeeResponse> getByDepartment(String department) {
        String d = upper(department);
        if (!DEPARTMENTS.contains(d)) {
            throw new IllegalArgumentException("Invalid department. Allowed: " + DEPARTMENTS);
        }
        return employees.stream()
                .filter(e -> e.getDepartment().equals(d))
                .map(this::toResponse)
                .toList();
    }

    public List<EmployeeResponse> getByType(String type) {
        String t = upper(type);
        if (!TYPES.contains(t)) {
            throw new IllegalArgumentException("Employment type must be FULL_TIME, PART_TIME or CONTRACT");
        }
        return employees.stream()
                .filter(e -> e.getEmploymentType().equals(t))
                .map(this::toResponse)
                .toList();
    }

    public List<EmployeeResponse> searchByFirstName(String firstName) {
        if (firstName == null || firstName.isBlank()) {
            throw new IllegalArgumentException("First name search query is required");
        }
        String query = normalize(firstName);
        return employees.stream()
                .filter(e -> e.getFirstName().toLowerCase(Locale.ROOT).contains(query))
                .map(this::toResponse)
                .toList();
    }

    public List<EmployeeResponse> sortBySalaryDesc() {
        return employees.stream()
                .sorted(Comparator.comparingDouble(Employee::getSalary).reversed())
                .map(this::toResponse)
                .toList();
    }

    public List<EmployeeResponse> getWithSalaryAbove(Double amount) {
        if (amount == null || amount < 0) {
            throw new IllegalArgumentException("Salary threshold must be non-negative");
        }
        return employees.stream()
                .filter(e -> e.getSalary() > amount)
                .map(this::toResponse)
                .toList();
    }

    public Map<String, Double> getAverageSalaryByDepartment() {
        return employees.stream()
                .collect(Collectors.groupingBy(
                        Employee::getDepartment,
                        TreeMap::new,
                        Collectors.averagingDouble(Employee::getSalary)
                ));
    }

    public EmployeeResponse getHighestPaidEmployee() {
        return employees.stream()
                .max(Comparator.comparingDouble(Employee::getSalary))
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("No employees found"));
    }

    public List<EmployeeResponse> getJoinedBetween(LocalDate start, LocalDate end) {
        if (start == null || end == null || start.isAfter(end)) {
            throw new IllegalArgumentException("Start date must be before or equal to end date");
        }
        return employees.stream()
                .filter(e -> !e.getJoiningDate().isBefore(start) && !e.getJoiningDate().isAfter(end))
                .map(this::toResponse)
                .toList();
    }

    private Employee findEmployee(Integer id) {
        return employees.stream()
                .filter(e -> e.getEmployeeId().equals(id))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + id));
    }

    private void validateBusinessRules(EmployeeRequest r) {
        if (!GENDERS.contains(upper(r.getGender()))) {
            throw new IllegalArgumentException("Gender must be MALE, FEMALE or OTHER");
        }
        if (!DEPARTMENTS.contains(upper(r.getDepartment()))) {
            throw new IllegalArgumentException("Invalid department. Allowed: " + DEPARTMENTS);
        }
        if (!TYPES.contains(upper(r.getEmploymentType()))) {
            throw new IllegalArgumentException("Employment type must be FULL_TIME, PART_TIME or CONTRACT");
        }
        int age = Period.between(r.getDateOfBirth(), LocalDate.now()).getYears();
        if (age < 18) {
            throw new IllegalArgumentException("Employee must be at least 18 years old");
        }
        if (r.getJoiningDate().isBefore(r.getDateOfBirth())) {
            throw new IllegalArgumentException("Joining date cannot be earlier than date of birth");
        }
        if (r.getExperience() > age - 18) {
            throw new IllegalArgumentException("Experience exceeds plausible working years for employee age");
        }
        Set<String> seenSkills = new HashSet<>();
        for (String skill : r.getSkills()) {
            if (!seenSkills.add(normalize(skill))) {
                throw new IllegalArgumentException("Duplicate skills are not allowed");
            }
        }
    }

    private void checkDuplicates(EmployeeRequest r, Integer currentId) {
        String email = normalize(r.getEmail());
        boolean emailExists = employees.stream()
                .anyMatch(e -> e.getEmail().equalsIgnoreCase(email) && !e.getEmployeeId().equals(currentId));
        if (emailExists) {
            throw new DuplicateEmployeeException("Email is already registered");
        }
        boolean mobileExists = employees.stream()
                .anyMatch(e -> e.getMobileNumber().equals(r.getMobileNumber()) && !e.getEmployeeId().equals(currentId));
        if (mobileExists) {
            throw new DuplicateEmployeeException("Mobile number is already registered");
        }
    }

    private List<String> cleanSkills(List<String> skills) {
        return skills.stream().map(String::trim).toList();
    }

    private String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private String upper(String value) {
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private EmployeeResponse toResponse(Employee e) {
        return new EmployeeResponse(
                e.getEmployeeId(), e.getFirstName(), e.getLastName(), e.getEmail(),
                e.getMobileNumber(), e.getDateOfBirth(), e.getGender(), e.getDepartment(), e.getDesignation(),
                e.getSalary(), e.getJoiningDate(), e.getEmploymentType(), e.getExperience(), e.getSkills(),
                e.getPinCode(), e.getAddress()
        );
    }
}

package com.training.employeemanagement.service;

import com.training.employeemanagement.common.exception.DuplicateEmployeeException;
import com.training.employeemanagement.common.exception.ResourceNotFoundException;
import com.training.employeemanagement.dto.EmployeeRequest;
import com.training.employeemanagement.dto.EmployeeResponse;
import com.training.employeemanagement.model.Employee;
import com.training.employeemanagement.repository.EmployeeRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.Period;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class EmployeeService {
    private final EmployeeRepository repository;
    private static final Set<String> DEPARTMENTS = Set.of("IT", "HR", "FINANCE", "MARKETING", "SALES", "OPERATIONS");
    private static final Set<String> GENDERS = Set.of("MALE", "FEMALE", "OTHER");
    private static final Set<String> TYPES = Set.of("FULL_TIME", "PART_TIME", "CONTRACT");

    public EmployeeService(EmployeeRepository repository) {
        this.repository = repository;
    }

    public synchronized EmployeeResponse createEmployee(EmployeeRequest r) {
        validateBusinessRules(r);
        checkDuplicates(r, null);
        int nextId = repository.findTopByOrderByEmployeeIdDesc()
                .map(existing -> existing.getEmployeeId() + 1)
                .orElse(1);
        Employee e = new Employee(
                nextId,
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
        return toResponse(repository.save(e));
    }

    public List<EmployeeResponse> getAllEmployees() {
        return repository.findAll().stream().map(this::toResponse).toList();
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
        return toResponse(repository.save(e));
    }

    public void deleteEmployee(Integer id) {
        repository.delete(findEmployee(id));
    }

    public List<EmployeeResponse> getByDepartment(String department) {
        String d = upper(department);
        if (!DEPARTMENTS.contains(d)) {
            throw new IllegalArgumentException("Invalid department. Allowed: " + DEPARTMENTS);
        }
        return repository.findByDepartment(d).stream()
                .map(this::toResponse)
                .toList();
    }

    public List<EmployeeResponse> getByType(String type) {
        String t = upper(type);
        if (!TYPES.contains(t)) {
            throw new IllegalArgumentException("Employment type must be FULL_TIME, PART_TIME or CONTRACT");
        }
        return repository.findByEmploymentType(t).stream()
                .map(this::toResponse)
                .toList();
    }

    public List<EmployeeResponse> searchByFirstName(String firstName) {
        if (firstName == null || firstName.isBlank()) {
            throw new IllegalArgumentException("First name search query is required");
        }
        return repository.findByFirstNameContainingIgnoreCase(firstName.trim()).stream()
                .map(this::toResponse)
                .toList();
    }

    public List<EmployeeResponse> sortBySalaryDesc() {
        return repository.findAllByOrderBySalaryDesc().stream()
                .map(this::toResponse)
                .toList();
    }

    public List<EmployeeResponse> getWithSalaryAbove(Double amount) {
        if (amount == null || amount < 0) {
            throw new IllegalArgumentException("Salary threshold must be non-negative");
        }
        return repository.findBySalaryGreaterThan(amount).stream()
                .map(this::toResponse)
                .toList();
    }

    public Map<String, Double> getAverageSalaryByDepartment() {
        return repository.findAll().stream()
                .collect(Collectors.groupingBy(
                        Employee::getDepartment,
                        TreeMap::new,
                        Collectors.averagingDouble(Employee::getSalary)
                ));
    }

    public EmployeeResponse getHighestPaidEmployee() {
        return repository.findTopByOrderBySalaryDesc()
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("No employees found"));
    }

    public List<EmployeeResponse> getJoinedBetween(LocalDate start, LocalDate end) {
        if (start == null || end == null || start.isAfter(end)) {
            throw new IllegalArgumentException("Start date must be before or equal to end date");
        }
        return repository.findByJoiningDateGreaterThanEqualAndJoiningDateLessThanEqual(start, end).stream()
                .map(this::toResponse)
                .toList();
    }

    private Employee findEmployee(Integer id) {
        return repository.findById(id)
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
        boolean emailExists = currentId == null
                ? repository.existsByEmailIgnoreCase(email)
                : repository.existsByEmailIgnoreCaseAndEmployeeIdNot(email, currentId);
        if (emailExists) {
            throw new DuplicateEmployeeException("Email is already registered");
        }
        boolean mobileExists = currentId == null
                ? repository.existsByMobileNumber(r.getMobileNumber())
                : repository.existsByMobileNumberAndEmployeeIdNot(r.getMobileNumber(), currentId);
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

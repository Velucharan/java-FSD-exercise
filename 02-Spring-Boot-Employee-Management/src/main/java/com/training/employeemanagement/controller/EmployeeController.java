package com.training.employeemanagement.controller;

import com.training.employeemanagement.common.ApiResponse;
import com.training.employeemanagement.dto.EmployeeRequest;
import com.training.employeemanagement.dto.EmployeeResponse;
import com.training.employeemanagement.service.EmployeeService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/employees")
public class EmployeeController {
    private final EmployeeService service;

    public EmployeeController(EmployeeService service) {
        this.service = service;
    }

    @Operation(summary = "Register a new employee")
    @PostMapping
    public ResponseEntity<ApiResponse<EmployeeResponse>> create(@Valid @RequestBody EmployeeRequest request) {
        EmployeeResponse employee = service.createEmployee(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Employee created successfully", employee));
    }

    @Operation(summary = "Get all employees")
    @GetMapping
    public ResponseEntity<ApiResponse<List<EmployeeResponse>>> getAll() {
        return ResponseEntity.ok(
                ApiResponse.success("Employees retrieved successfully", service.getAllEmployees()));
    }

    @Operation(summary = "Get an employee by ID")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<EmployeeResponse>> getById(@PathVariable Integer id) {
        return ResponseEntity.ok(
                ApiResponse.success("Employee retrieved successfully", service.getEmployeeById(id)));
    }

    @Operation(summary = "Update an existing employee")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<EmployeeResponse>> update(
            @PathVariable Integer id,
            @Valid @RequestBody EmployeeRequest request) {
        return ResponseEntity.ok(
                ApiResponse.success("Employee updated successfully", service.updateEmployee(id, request)));
    }

    @Operation(summary = "Delete an employee")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Integer id) {
        service.deleteEmployee(id);
        return ResponseEntity.ok(ApiResponse.success("Employee deleted successfully", null));
    }

    @Operation(summary = "Filter employees by department")
    @GetMapping("/department/{department}")
    public ResponseEntity<ApiResponse<List<EmployeeResponse>>> byDepartment(@PathVariable String department) {
        return ResponseEntity.ok(
                ApiResponse.success("Employees retrieved successfully", service.getByDepartment(department)));
    }

    @Operation(summary = "Filter employees by employment type")
    @GetMapping("/type/{type}")
    public ResponseEntity<ApiResponse<List<EmployeeResponse>>> byType(@PathVariable String type) {
        return ResponseEntity.ok(
                ApiResponse.success("Employees retrieved successfully", service.getByType(type)));
    }

    @Operation(summary = "Search employees by first name")
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<EmployeeResponse>>> searchByFirstName(@RequestParam String firstName) {
        return ResponseEntity.ok(
                ApiResponse.success("Employees retrieved successfully", service.searchByFirstName(firstName)));
    }

    @Operation(summary = "List employees sorted by salary descending")
    @GetMapping("/sorted/salary-desc")
    public ResponseEntity<ApiResponse<List<EmployeeResponse>>> sortBySalaryDesc() {
        return ResponseEntity.ok(
                ApiResponse.success("Employees sorted by salary descending", service.sortBySalaryDesc()));
    }

    @Operation(summary = "Find employees with salary above a given amount")
    @GetMapping("/salary-above/{amount}")
    public ResponseEntity<ApiResponse<List<EmployeeResponse>>> salaryAbove(@PathVariable Double amount) {
        return ResponseEntity.ok(
                ApiResponse.success("Employees retrieved successfully", service.getWithSalaryAbove(amount)));
    }

    @Operation(summary = "Calculate average salary by department")
    @GetMapping("/average-salary-by-department")
    public ResponseEntity<ApiResponse<Map<String, Double>>> averageSalaryByDepartment() {
        return ResponseEntity.ok(
                ApiResponse.success("Average salary by department retrieved", service.getAverageSalaryByDepartment()));
    }

    @Operation(summary = "Find the highest-paid employee")
    @GetMapping("/highest-paid")
    public ResponseEntity<ApiResponse<EmployeeResponse>> highestPaid() {
        return ResponseEntity.ok(
                ApiResponse.success("Highest-paid employee retrieved", service.getHighestPaidEmployee()));
    }

    @Operation(summary = "Find employees who joined between two dates")
    @GetMapping("/joined-between")
    public ResponseEntity<ApiResponse<List<EmployeeResponse>>> joinedBetween(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return ResponseEntity.ok(
                ApiResponse.success("Employees retrieved successfully", service.getJoinedBetween(start, end)));
    }
}

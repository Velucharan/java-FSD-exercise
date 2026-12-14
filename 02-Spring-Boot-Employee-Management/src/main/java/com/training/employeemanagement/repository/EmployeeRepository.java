package com.training.employeemanagement.repository;

import com.training.employeemanagement.model.Employee;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends MongoRepository<Employee, Integer> {
    Optional<Employee> findTopByOrderByEmployeeIdDesc();

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndEmployeeIdNot(String email, Integer employeeId);

    boolean existsByMobileNumber(String mobileNumber);

    boolean existsByMobileNumberAndEmployeeIdNot(String mobileNumber, Integer employeeId);

    List<Employee> findByDepartment(String department);

    List<Employee> findByEmploymentType(String employmentType);

    List<Employee> findByFirstNameContainingIgnoreCase(String firstName);

    List<Employee> findAllByOrderBySalaryDesc();

    List<Employee> findBySalaryGreaterThan(Double amount);

    Optional<Employee> findTopByOrderBySalaryDesc();

    List<Employee> findByJoiningDateGreaterThanEqualAndJoiningDateLessThanEqual(LocalDate start, LocalDate end);
}

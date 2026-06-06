package com.example.linehaul.repository;

import com.example.linehaul.entity.TripAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TripAssignmentRepository extends JpaRepository<TripAssignment, Long> {

    List<TripAssignment> findByTripId(Long tripId);
}

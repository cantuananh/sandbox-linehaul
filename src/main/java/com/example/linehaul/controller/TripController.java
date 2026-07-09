package com.example.linehaul.controller;

import com.example.linehaul.entity.Order;
import com.example.linehaul.entity.Trip;
import com.example.linehaul.entity.TripAssignment;
import com.example.linehaul.repository.OrderRepository;
import com.example.linehaul.repository.TripAssignmentRepository;
import com.example.linehaul.repository.TripRepository;
import jakarta.transaction.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/trips")
public class TripController {

    private final TripRepository tripRepository;
    private final OrderRepository orderRepository;
    private final TripAssignmentRepository tripAssignmentRepository;

    public TripController(
            TripRepository tripRepository,
            OrderRepository orderRepository,
            TripAssignmentRepository tripAssignmentRepository
    ) {
        this.tripRepository = tripRepository;
        this.orderRepository = orderRepository;
        this.tripAssignmentRepository = tripAssignmentRepository;
    }

    @PostMapping
    public ResponseEntity<Trip> createTrip(@RequestBody Trip trip) {
        if (trip.getStatus() == null || trip.getStatus().isBlank()) {
            trip.setStatus("READY");
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(tripRepository.save(trip));
    }

    @GetMapping
    public ResponseEntity<List<Trip>> getTrips() {
        return ResponseEntity.ok(tripRepository.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Trip> getTripById(@PathVariable Long id) {
        Optional<Trip> trip = tripRepository.findById(id);
        return trip.map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/{tripId}/assign")
    @Transactional
    public ResponseEntity<?> assignOrdersToTrip(@PathVariable Long tripId, @RequestBody List<Long> orderIds) {
        Optional<Trip> tripOptional = tripRepository.findById(tripId);
        if (tripOptional.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "Trip not found", "tripId", tripId));
        }

        List<Order> orders = orderRepository.findAllById(orderIds);
        if (orders.size() != orderIds.size()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Some order IDs are invalid"));
        }

        double newOrdersWeight = orders.stream().mapToDouble(order -> order.getWeight() == null ? 0.0 : order.getWeight()).sum();
        Trip trip = tripOptional.get();
        double maxCapacity = trip.getMaxCapacity() == null ? 0.0 : trip.getMaxCapacity();

        List<TripAssignment> existingAssignments = tripAssignmentRepository.findByTripId(tripId);
        double currentWeight = existingAssignments.stream()
                .mapToDouble(assignment -> assignment.getOrder().getWeight() == null ? 0.0 : assignment.getOrder().getWeight())
                .sum();

        double totalWeight = currentWeight + newOrdersWeight;

        if (totalWeight > maxCapacity) {
            Map<String, Object> errorBody = new HashMap<>();
            errorBody.put("message", "Total order weight exceeds trip maxCapacity");
            errorBody.put("tripId", tripId);
            errorBody.put("totalWeight", totalWeight);
            errorBody.put("maxCapacity", maxCapacity);
            return ResponseEntity.badRequest().body(errorBody);
        }

        for (Order order : orders) {
            TripAssignment assignment = TripAssignment.builder()
                    .trip(trip)
                    .order(order)
                    .assignedAt(LocalDateTime.now())
                    .build();
            tripAssignmentRepository.save(assignment);
            order.setStatus("ASSIGNED");
        }
        orderRepository.saveAll(orders);

        Map<String, Object> response = new HashMap<>();
        response.put("message", "Orders assigned successfully");
        response.put("tripId", tripId);
        response.put("assignedOrderIds", orderIds);
        response.put("totalWeight", totalWeight);
        response.put("maxCapacity", maxCapacity);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{tripId}/assignments")
    public ResponseEntity<List<TripAssignment>> getTripAssignments(@PathVariable Long tripId) {
        return ResponseEntity.ok(tripAssignmentRepository.findByTripId(tripId));
    }
}

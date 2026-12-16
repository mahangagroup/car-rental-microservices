package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.HostEarning;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface HostEarningRepository extends MongoRepository<HostEarning, String> {
    Optional<HostEarning> findByBookingId(String bookingId);
    List<HostEarning> findByStatus(String status);
    List<HostEarning> findByHostId(String hostId);
    List<HostEarning> findByHostIdAndStatus(String hostId, String status);
}

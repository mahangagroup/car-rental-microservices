package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.TripMessage;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface TripMessageRepository extends MongoRepository<TripMessage, String> {
    List<TripMessage> findByBookingIdOrderBySentAtAsc(String bookingId);
    long countByBookingIdAndReadFalseAndSenderRoleNot(String bookingId, String senderRole);
}
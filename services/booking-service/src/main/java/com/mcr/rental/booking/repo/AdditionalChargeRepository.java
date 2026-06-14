package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.AdditionalCharge;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.List;

public interface AdditionalChargeRepository extends MongoRepository<AdditionalCharge, String> {
    List<AdditionalCharge> findByBookingId(String bookingId);
    List<AdditionalCharge> findByUserId(String userId);
}

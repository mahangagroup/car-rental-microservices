package com.mcr.rental.booking.review;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface VehicleRatingSummaryRepository extends MongoRepository<VehicleRatingSummary, String> {
}

package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.RentalContract;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface RentalContractRepository extends MongoRepository<RentalContract, String> {
    List<RentalContract>   findByBookingId(String bookingId);
    Optional<RentalContract> findBySigningToken(String signingToken);
    List<RentalContract>   findByUserId(String userId);
    List<RentalContract>   findByStatus(String status);
}

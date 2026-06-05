package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.CashPayment;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface CashPaymentRepository extends MongoRepository<CashPayment, String> {
    List<CashPayment> findByBookingId(String bookingId);
    List<CashPayment> findByStatus(String status);
    List<CashPayment> findByBookingIdAndStatus(String bookingId, String status);
    List<CashPayment> findByUserId(String userId);
}

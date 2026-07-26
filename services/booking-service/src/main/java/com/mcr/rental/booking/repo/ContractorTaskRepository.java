package com.mcr.rental.booking.repo;

import com.mcr.rental.booking.model.ContractorTask;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface ContractorTaskRepository extends MongoRepository<ContractorTask, String> {
    List<ContractorTask> findByContractorId(String contractorId);
    List<ContractorTask> findByStatus(String status);
    List<ContractorTask> findByPaymentStatus(String paymentStatus);
    List<ContractorTask> findByBookingId(String bookingId);
}

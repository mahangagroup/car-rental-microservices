package com.mcr.rental.booking.service;

import com.mcr.rental.booking.model.Booking;
import com.mcr.rental.booking.repo.BookingRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

@Service
public class BookingService {
  private final BookingRepository bookingRepo;

  public BookingService(BookingRepository bookingRepo) {
    this.bookingRepo = bookingRepo;
  }

  /**
   * Returns true if the requested range [start, end] does NOT overlap any confirmed booking days.
   * This blocks any overlapping days. If you prefer partial bookings, change logic accordingly.
   */
  public boolean isAvailable(String vehicleId, LocalDate start, LocalDate end) {
    List<Booking> bookings = bookingRepo.findByVehicleIdAndStatusIn(vehicleId, List.of("CONFIRMED"));
    for (Booking b : bookings) {
      // overlap if start <= b.end && end >= b.start
      LocalDate bStart = b.getStartDate().atZone(ZoneOffset.UTC).toLocalDate();
      LocalDate bEnd   = b.getEndDate().atZone(ZoneOffset.UTC).toLocalDate();
      if (!(end.isBefore(bStart) || start.isAfter(bEnd))) {
        return false;
      }
    }
    return true;
  }

  public Booking save(Booking b) {
    return bookingRepo.save(b);
  }
}

package com.mcr.rental.booking.review;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "vehicle_rating_summaries")
public class VehicleRatingSummary {

  @Id
  private String vehicleId;
  private long reviewCount;
  private long ratingSum;

  public String getVehicleId() { return vehicleId; }
  public void setVehicleId(String vehicleId) { this.vehicleId = vehicleId; }
  public long getReviewCount() { return reviewCount; }
  public void setReviewCount(long reviewCount) { this.reviewCount = reviewCount; }
  public long getRatingSum() { return ratingSum; }
  public void setRatingSum(long ratingSum) { this.ratingSum = ratingSum; }
}

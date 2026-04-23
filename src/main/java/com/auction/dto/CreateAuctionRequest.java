package com.auction.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * DTO for creating a new auction item.
 * The seller identity is resolved from the JWT — not trusted from here.
 */
public class CreateAuctionRequest {

    @NotBlank(message = "Title is required")
    private String title;

    private String description;

    @NotNull
    @DecimalMin(value = "0.01", message = "Starting price must be at least ₹0.01")
    private BigDecimal startingPrice;

    @NotNull
    @Min(value = 1, message = "Duration must be at least 1 hour")
    private Integer durationInHours;

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public BigDecimal getStartingPrice() { return startingPrice; }
    public void setStartingPrice(BigDecimal startingPrice) { this.startingPrice = startingPrice; }

    public Integer getDurationInHours() { return durationInHours; }
    public void setDurationInHours(Integer durationInHours) { this.durationInHours = durationInHours; }
}

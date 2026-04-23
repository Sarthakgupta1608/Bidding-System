package com.auction.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * Payload sent from the frontend via STOMP /app/bid.
 *
 * Intentionally contains ONLY auctionItemId and amount.
 * The bidder's identity is NEVER trusted from the client — it is extracted
 * exclusively from the validated JWT in the SecurityContext on the backend.
 */
public class BidRequest {

    @NotNull
    private Long auctionItemId;

    @NotNull
    @DecimalMin(value = "0.01", inclusive = true)
    private BigDecimal amount;

    public Long getAuctionItemId() {
        return auctionItemId;
    }

    public void setAuctionItemId(Long auctionItemId) {
        this.auctionItemId = auctionItemId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }
}

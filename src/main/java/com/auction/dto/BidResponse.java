package com.auction.dto;

import com.auction.model.Bid;
import java.math.BigDecimal;
import java.time.Instant;

public class BidResponse {
    private Long bidId;
    private Long auctionItemId;
    private Long userId;
    private String username;
    private BigDecimal amount;
    private Instant timestamp;

    public BidResponse() {}

    public BidResponse(Bid bid) {
        this.bidId = bid.getId();
        this.auctionItemId = bid.getAuctionItem().getId();
        this.userId = bid.getUser().getId();
        this.username = bid.getUser().getUsername();
        this.amount = bid.getAmount();
        this.timestamp = bid.getTimestamp();
    }

    public Long getBidId() { return bidId; }
    public void setBidId(Long bidId) { this.bidId = bidId; }

    public Long getAuctionItemId() { return auctionItemId; }
    public void setAuctionItemId(Long auctionItemId) { this.auctionItemId = auctionItemId; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
}

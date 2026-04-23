package com.auction.dto;

import java.math.BigDecimal;

/**
 * DTO sent over WebSocket topic /topic/auction/{id} for every bid update.
 * Also re-used for the "AUCTION_ENDED" broadcast (type = "ENDED").
 */
public class BidUpdateMessage {

    public enum Type { BID, OUTBID, AUCTION_ENDED }

    private Type type;
    private Long auctionItemId;
    private Long bidId;
    private Long userId;
    private String username;
    private BigDecimal amount;
    private String message; // used for AUCTION_ENDED / OUTBID text
    private String timestamp;

    public BidUpdateMessage() {}

    // ── Getters / Setters ──────────────────────────────────────────────────
    public Type getType() { return type; }
    public void setType(Type type) { this.type = type; }

    public Long getAuctionItemId() { return auctionItemId; }
    public void setAuctionItemId(Long auctionItemId) { this.auctionItemId = auctionItemId; }

    public Long getBidId() { return bidId; }
    public void setBidId(Long bidId) { this.bidId = bidId; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }
}

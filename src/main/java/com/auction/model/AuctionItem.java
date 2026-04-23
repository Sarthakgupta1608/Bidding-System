package com.auction.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
    name = "auction_items",
    indexes = {
        @Index(name = "idx_auction_end_time", columnList = "auctionEndTime"),
        @Index(name = "idx_auction_status", columnList = "status")
    }
)
public class AuctionItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;
    private String description;

    private BigDecimal startingPrice;
    private BigDecimal currentHighestBid;

    private Instant auctionEndTime;

    @Enumerated(EnumType.STRING)
    private AuctionStatus status;

    /** The User who created / is selling this item. */
    @ManyToOne
    @JoinColumn(name = "seller_id")
    private User seller;

    /**
     * The user who currently holds the highest bid.
     * Tracked so we can send an "OUTBID" private message to the previous leader.
     */
    @ManyToOne
    @JoinColumn(name = "current_highest_bidder_id")
    private User currentHighestBidder;

    // ── Getters / Setters ──────────────────────────────────────────────────

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public BigDecimal getStartingPrice() { return startingPrice; }
    public void setStartingPrice(BigDecimal startingPrice) { this.startingPrice = startingPrice; }

    public BigDecimal getCurrentHighestBid() { return currentHighestBid; }
    public void setCurrentHighestBid(BigDecimal currentHighestBid) { this.currentHighestBid = currentHighestBid; }

    public Instant getAuctionEndTime() { return auctionEndTime; }
    public void setAuctionEndTime(Instant auctionEndTime) { this.auctionEndTime = auctionEndTime; }

    public AuctionStatus getStatus() { return status; }
    public void setStatus(AuctionStatus status) { this.status = status; }

    public User getSeller() { return seller; }
    public void setSeller(User seller) { this.seller = seller; }

    public User getCurrentHighestBidder() { return currentHighestBidder; }
    public void setCurrentHighestBidder(User currentHighestBidder) { this.currentHighestBidder = currentHighestBidder; }
}

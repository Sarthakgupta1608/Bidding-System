package com.auction.model;

/**
 * The only valid statuses stored in the database.
 * The DB check constraint accepts: ACTIVE, CLOSED
 * Do NOT add ENDED or any other value without a matching migration.
 */
public enum AuctionStatus {
    ACTIVE,
    CLOSED
}

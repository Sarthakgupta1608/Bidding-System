package com.auction.repository;

import com.auction.model.AuctionItem;
import com.auction.model.AuctionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface AuctionItemRepository extends JpaRepository<AuctionItem, Long> {

    List<AuctionItem> findByStatus(AuctionStatus status);

    /**
     * Returns all ACTIVE auctions whose end time is still in the future,
     * ordered by soonest-ending first — the "live feed" query.
     */
    @Query("SELECT a FROM AuctionItem a WHERE a.status = 'ACTIVE' AND a.auctionEndTime > :now ORDER BY a.auctionEndTime ASC")
    List<AuctionItem> findLiveAuctions(Instant now);
}

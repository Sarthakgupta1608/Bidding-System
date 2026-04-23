package com.auction.controller;

import com.auction.dto.CreateAuctionRequest;
import com.auction.model.AuctionItem;
import com.auction.model.AuctionStatus;
import com.auction.model.Bid;
import com.auction.model.User;
import com.auction.model.UserRole;
import com.auction.repository.AuctionItemRepository;
import com.auction.repository.BidRepository;
import com.auction.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auctions")
public class AuctionController {

    private final AuctionItemRepository auctionItemRepository;
    private final BidRepository bidRepository;
    private final UserService userService;

    public AuctionController(AuctionItemRepository auctionItemRepository,
                             BidRepository bidRepository,
                             UserService userService) {
        this.auctionItemRepository = auctionItemRepository;
        this.bidRepository = bidRepository;
        this.userService = userService;
    }

    @GetMapping
    public ResponseEntity<List<AuctionItem>> getActiveAuctions() {
        return ResponseEntity.ok(auctionItemRepository.findByStatus(AuctionStatus.ACTIVE));
    }

    @GetMapping("/live")
    public ResponseEntity<List<AuctionItem>> getLiveAuctions() {
        return ResponseEntity.ok(auctionItemRepository.findLiveAuctions(Instant.now()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getAuctionDetails(@PathVariable Long id) {
        return auctionItemRepository.findById(id).map(auction -> {
            List<Bid> bids = bidRepository.findByAuctionItem_IdOrderByAmountDesc(id);
            Map<String, Object> response = new HashMap<>();
            response.put("auction", auction);
            response.put("bids", bids);
            return ResponseEntity.ok(response);
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/create")
    public ResponseEntity<AuctionItem> createAuction(
            @Valid @RequestBody CreateAuctionRequest req,
            @AuthenticationPrincipal Jwt jwt) {

        User seller = userService.findOrCreateUser(jwt);
        if (seller.getRole() != UserRole.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin privileges required.");
        }

        AuctionItem item = new AuctionItem();
        item.setTitle(req.getTitle());
        item.setDescription(req.getDescription());
        item.setStartingPrice(req.getStartingPrice());
        item.setCurrentHighestBid(req.getStartingPrice());
        item.setAuctionEndTime(Instant.now().plus(req.getDurationInHours(), ChronoUnit.HOURS));
        item.setStatus(AuctionStatus.ACTIVE);
        item.setSeller(seller);

        return ResponseEntity.ok(auctionItemRepository.save(item));
    }
}

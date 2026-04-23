package com.auction.controller;

import com.auction.dto.CreateAuctionRequest;
import com.auction.model.AuctionItem;
import com.auction.model.AuctionStatus;
import com.auction.model.User;
import com.auction.model.UserRole;
import com.auction.repository.AuctionItemRepository;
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
import java.util.Map;

@RestController
@RequestMapping("/api/admin/auctions")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAuctionController {

    private final AuctionItemRepository auctionItemRepository;
    private final UserService userService;

    public AdminAuctionController(AuctionItemRepository auctionItemRepository,
                                  UserService userService) {
        this.auctionItemRepository = auctionItemRepository;
        this.userService = userService;
    }

    @PostMapping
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

    @PutMapping("/{id}/status")
    public ResponseEntity<AuctionItem> updateStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal Jwt jwt) {

        User caller = userService.findOrCreateUser(jwt);
        if (caller.getRole() != UserRole.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin privileges required.");
        }

        return auctionItemRepository.findById(id).map(item -> {
            AuctionStatus newStatus = AuctionStatus.valueOf(body.get("status").toUpperCase());
            item.setStatus(newStatus);
            return ResponseEntity.ok(auctionItemRepository.save(item));
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }
}

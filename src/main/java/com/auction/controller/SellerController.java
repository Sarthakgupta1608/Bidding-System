package com.auction.controller;

import com.auction.model.AuctionItem;
import com.auction.model.User;
import com.auction.model.UserRole;
import com.auction.service.AuctionLifecycleService;
import com.auction.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auctions")
public class SellerController {

    private final AuctionLifecycleService lifecycleService;
    private final UserService userService;

    public SellerController(AuctionLifecycleService lifecycleService, UserService userService) {
        this.lifecycleService = lifecycleService;
        this.userService = userService;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{id}/end")
    public ResponseEntity<AuctionItem> endAuction(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        User caller = userService.findOrCreateUser(jwt);
        if (caller.getRole() != UserRole.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin privileges required.");
        }
        return ResponseEntity.ok(lifecycleService.endAuction(id));
    }
}

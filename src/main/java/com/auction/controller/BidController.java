package com.auction.controller;

import com.auction.config.RedisConfig;
import com.auction.dto.BidRequest;
import com.auction.dto.BidUpdateMessage;
import com.auction.model.Bid;
import com.auction.service.BidService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Controller
public class BidController {

    private final BidService bidService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public BidController(BidService bidService,
                         StringRedisTemplate redisTemplate,
                         ObjectMapper objectMapper) {
        this.bidService = bidService;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * Handles STOMP messages sent to /app/bid.
     *
     * The JWT is extracted from the SimpMessageHeaderAccessor Principal — which was
     * set by our JwtChannelInterceptor on the STOMP CONNECT frame. This is the
     * correct approach for WebSocket handlers; @AuthenticationPrincipal does NOT
     * work inside @MessageMapping because Spring tries to deserialize it from the
     * message payload, causing a MessageConversionException.
     */
    @MessageMapping("/bid")
    public void placeBid(BidRequest bidRequest,
                         SimpMessageHeaderAccessor headerAccessor) {
        // ── 1. Extract JWT from the WebSocket session principal ──────────────
        Principal rawPrincipal = headerAccessor.getUser();

        if (rawPrincipal == null || !(rawPrincipal instanceof JwtAuthenticationToken)) {
            // Not authenticated — silently reject to avoid leaking error info
            System.err.println("[BidController] Unauthenticated bid attempt rejected.");
            return;
        }

        Jwt jwt = ((JwtAuthenticationToken) rawPrincipal).getToken();

        // ── 2. Process the bid (user resolved from JWT inside BidService) ────
        try {
            Bid savedBid = bidService.processBid(bidRequest, jwt);

            // ── 3. Build the public broadcast ──────────────────────────────
            BidUpdateMessage update = new BidUpdateMessage();
            update.setType(BidUpdateMessage.Type.BID);
            update.setAuctionItemId(savedBid.getAuctionItem().getId());
            update.setBidId(savedBid.getId());
            update.setUserId(savedBid.getUser().getId());
            update.setUsername(savedBid.getUser().getUsername());
            update.setAmount(savedBid.getAmount());
            update.setTimestamp(savedBid.getTimestamp().toString());

            // ── 4. Publish to Redis Pub/Sub → fans out to all server instances
            redisTemplate.convertAndSend(
                    RedisConfig.BID_CHANNEL,
                    objectMapper.writeValueAsString(update)
            );

        } catch (JsonProcessingException e) {
            System.err.println("[BidController] JSON serialisation error: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("[BidController] Bid rejected: " + e.getMessage());
        }
    }
}

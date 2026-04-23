package com.auction.service;

import com.auction.dto.BidRequest;
import com.auction.dto.BidUpdateMessage;
import com.auction.model.AuctionItem;
import com.auction.model.AuctionStatus;
import com.auction.model.Bid;
import com.auction.model.User;
import com.auction.repository.AuctionItemRepository;
import com.auction.repository.BidRepository;
import com.auction.repository.UserRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Service
public class BidService {

    private final AuctionItemRepository auctionItemRepository;
    private final BidRepository bidRepository;
    private final UserRepository userRepository;
    private final RedissonClient redissonClient;
    private final TransactionTemplate transactionTemplate;
    private final SimpMessagingTemplate messagingTemplate;
    private final UserService userService;
    private final Counter bidsCounter;

    public BidService(AuctionItemRepository auctionItemRepository,
                      BidRepository bidRepository,
                      UserRepository userRepository,
                      RedissonClient redissonClient,
                      TransactionTemplate transactionTemplate,
                      SimpMessagingTemplate messagingTemplate,
                      UserService userService,
                      MeterRegistry meterRegistry) {
        this.auctionItemRepository = auctionItemRepository;
        this.bidRepository = bidRepository;
        this.userRepository = userRepository;
        this.redissonClient = redissonClient;
        this.transactionTemplate = transactionTemplate;
        this.messagingTemplate = messagingTemplate;
        this.userService = userService;
        this.bidsCounter = Counter.builder("auction.bids.total")
                .description("Total successful bids")
                .register(meterRegistry);
    }

    public Bid processBid(BidRequest bidRequest, Jwt jwt) {
        // Identity resolved from JWT — frontend payload is never trusted for user identity
        User authenticatedUser = userService.findOrCreateUser(jwt);

        Long auctionId = bidRequest.getAuctionItemId();

        // Redis distributed lock — prevents concurrent bids from racing on the same auction
        RLock lock = redissonClient.getLock("auction_lock:" + auctionId);

        try {
            if (!lock.tryLock(5, 10, TimeUnit.SECONDS)) {
                throw new RuntimeException("Could not acquire lock for auction: " + auctionId);
            }

            Bid[] savedBidRef       = new Bid[1];
            User[] previousBidderRef = new User[1];

            transactionTemplate.execute(status -> {
                AuctionItem item = auctionItemRepository.findById(auctionId)
                        .orElseThrow(() -> new IllegalArgumentException("Auction not found: " + auctionId));

                if (item.getStatus() == AuctionStatus.CLOSED) {
                    throw new IllegalStateException("Auction has already ended.");
                }
                if (item.getStatus() != AuctionStatus.ACTIVE) {
                    throw new IllegalStateException("Auction is not active.");
                }

                // Server-side wall-clock guard — client timer is cosmetic only
                if (item.getAuctionEndTime() != null && Instant.now().isAfter(item.getAuctionEndTime())) {
                    item.setStatus(AuctionStatus.CLOSED);
                    auctionItemRepository.save(item);
                    throw new IllegalArgumentException("Auction has ended");
                }

                BigDecimal floor = item.getCurrentHighestBid() != null
                        ? item.getCurrentHighestBid()
                        : item.getStartingPrice();
                if (bidRequest.getAmount().compareTo(floor) <= 0) {
                    throw new IllegalArgumentException("Bid must exceed current highest bid of " + floor);
                }

                previousBidderRef[0] = item.getCurrentHighestBidder();

                Bid bid = new Bid();
                bid.setAmount(bidRequest.getAmount());
                bid.setTimestamp(Instant.now());
                bid.setUser(authenticatedUser);
                bid.setAuctionItem(item);
                savedBidRef[0] = bidRepository.save(bid);

                item.setCurrentHighestBid(bidRequest.getAmount());
                item.setCurrentHighestBidder(authenticatedUser);
                auctionItemRepository.save(item);

                return null;
            });

            bidsCounter.increment();

            // Private OUTBID notification to the displaced highest bidder
            User previousBidder = previousBidderRef[0];
            if (previousBidder != null && !previousBidder.getId().equals(authenticatedUser.getId())) {
                BidUpdateMessage outbidMsg = new BidUpdateMessage();
                outbidMsg.setType(BidUpdateMessage.Type.OUTBID);
                outbidMsg.setAuctionItemId(auctionId);
                outbidMsg.setAmount(bidRequest.getAmount());
                outbidMsg.setUsername(authenticatedUser.getUsername());
                outbidMsg.setMessage("You have been outbid by " + authenticatedUser.getUsername()
                        + " with " + bidRequest.getAmount());
                messagingTemplate.convertAndSendToUser(
                        previousBidder.getGoogleSubId(),
                        "/queue/outbid",
                        outbidMsg
                );
            }

            return savedBidRef[0];

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Bid processing interrupted", e);
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}

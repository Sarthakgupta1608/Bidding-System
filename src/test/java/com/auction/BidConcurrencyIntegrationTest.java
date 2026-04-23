package com.auction;

import com.auction.dto.BidRequest;
import com.auction.model.AuctionItem;
import com.auction.model.AuctionStatus;
import com.auction.model.User;
import com.auction.repository.AuctionItemRepository;
import com.auction.repository.BidRepository;
import com.auction.repository.UserRepository;
import com.auction.service.BidService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
public class BidConcurrencyIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(DockerImageName.parse("postgres:15-alpine"))
            .withDatabaseName("auctiondb")
            .withUsername("test")
            .withPassword("test");

    @Container
    static GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(6379);

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "update");
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", redis::getFirstMappedPort);
    }

    @Autowired
    private BidService bidService;

    @Autowired
    private AuctionItemRepository auctionItemRepository;

    @Autowired
    private BidRepository bidRepository;

    @Autowired
    private UserRepository userRepository;

    private Long auctionItemId;
    private Long userId;

    @BeforeEach
    void setUp() {
        bidRepository.deleteAll();
        auctionItemRepository.deleteAll();
        userRepository.deleteAll();

        User user = new User("testuser", "test@test.com");
        user = userRepository.save(user);
        userId = user.getId();

        AuctionItem item = new AuctionItem();
        item.setTitle("Vintage Watch");
        item.setDescription("Rolex Daytona");
        item.setStartingPrice(new BigDecimal("1000.00"));
        item.setCurrentHighestBid(new BigDecimal("1000.00"));
        item.setAuctionEndTime(Instant.now().plus(1, ChronoUnit.DAYS));
        item.setStatus(AuctionStatus.ACTIVE);
        item = auctionItemRepository.save(item);
        auctionItemId = item.getId();
    }

    @Test
    void testConcurrentBids() throws InterruptedException {
        int numberOfThreads = 50;
        ExecutorService executorService = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch readyLatch = new CountDownLatch(numberOfThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(numberOfThreads);

        for (int i = 0; i < numberOfThreads; i++) {
            final int bidIncrement = i + 1;
            executorService.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await(); // wait until all threads are ready
                    BidRequest request = new BidRequest();
                    request.setAuctionItemId(auctionItemId);
                    request.setUserId(userId);
                    request.setAmount(new BigDecimal("1000").add(new BigDecimal(bidIncrement)));
                    bidService.processBid(request);
                } catch (Exception e) {
                    // Ignore exceptions for rejected bids
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        readyLatch.await(); // wait until all threads have submitted their tasks
        startLatch.countDown(); // FIRE!
        doneLatch.await(); // wait for all threads to finish

        executorService.shutdown();

        AuctionItem updatedItem = auctionItemRepository.findById(auctionItemId).orElseThrow();

        // The maximum bid submitted is 1000 + 50 = 1050
        assertThat(updatedItem.getCurrentHighestBid()).isEqualByComparingTo(new BigDecimal("1050.00"));
    }
}

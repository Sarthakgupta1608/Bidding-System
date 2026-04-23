package com.auction.service;

import com.auction.dto.BidUpdateMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;

/**
 * Listens on the Redis "auction_bids" Pub/Sub channel and relays every
 * message to the local in-memory STOMP broker.
 *
 * This is the bridge that makes horizontal scaling work: a bid received on
 * Instance A is published to Redis → every instance (including B, C, …)
 * picks it up here and broadcasts it to its own connected WebSocket clients.
 *
 * IMPORTANT: SimpMessagingTemplate.convertAndSend() does NOT require an
 * authenticated security context — it talks directly to the in-process
 * message broker, not through the security filter chain.  The previous
 * version was deserializing into BidResponse, which no longer matches the
 * BidUpdateMessage that BidController publishes, causing a silent
 * deserialization failure and zero broadcasts.
 */
@Service
public class RedisMessageSubscriber implements MessageListener {

    private final SimpMessagingTemplate messagingTemplate;
    private final ObjectMapper objectMapper;

    public RedisMessageSubscriber(SimpMessagingTemplate messagingTemplate,
                                  ObjectMapper objectMapper) {
        this.messagingTemplate = messagingTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            // Deserialise into BidUpdateMessage — matches what BidController publishes
            BidUpdateMessage update = objectMapper.readValue(message.getBody(), BidUpdateMessage.class);

            // Fan out to all WebSocket clients subscribed to this auction's topic
            messagingTemplate.convertAndSend(
                    "/topic/auction/" + update.getAuctionItemId(),
                    update
            );

        } catch (IOException e) {
            System.err.println("[RedisMessageSubscriber] Failed to deserialise bid message: " + e.getMessage());
        }
    }
}

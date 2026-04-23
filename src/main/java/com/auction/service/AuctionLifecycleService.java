package com.auction.service;

import com.auction.dto.BidUpdateMessage;
import com.auction.model.AuctionItem;
import com.auction.model.AuctionStatus;
import com.auction.model.Bid;
import com.auction.repository.AuctionItemRepository;
import com.auction.repository.BidRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AuctionLifecycleService {

    private final AuctionItemRepository auctionItemRepository;
    private final BidRepository bidRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public AuctionLifecycleService(AuctionItemRepository auctionItemRepository,
                                   BidRepository bidRepository,
                                   SimpMessagingTemplate messagingTemplate) {
        this.auctionItemRepository = auctionItemRepository;
        this.bidRepository = bidRepository;
        this.messagingTemplate = messagingTemplate;
    }

    public AuctionItem endAuction(Long auctionId) {
        AuctionItem item = auctionItemRepository.findById(auctionId)
                .orElseThrow(() -> new IllegalArgumentException("Auction not found: " + auctionId));

        if (item.getStatus() == AuctionStatus.CLOSED) {
            throw new IllegalStateException("Auction is already closed.");
        }

        item.setStatus(AuctionStatus.CLOSED);
        auctionItemRepository.save(item);

        List<Bid> bids = bidRepository.findByAuctionItem_IdOrderByAmountDesc(auctionId);
        String winnerName   = bids.isEmpty() ? null : bids.get(0).getUser().getUsername();
        String winnerAmount = bids.isEmpty() ? null : bids.get(0).getAmount().toPlainString();

        BidUpdateMessage endMsg = new BidUpdateMessage();
        endMsg.setType(BidUpdateMessage.Type.AUCTION_ENDED);
        endMsg.setAuctionItemId(auctionId);
        endMsg.setUsername(winnerName);
        endMsg.setMessage(winnerAmount != null
            ? "🏆 Auction closed! Winner: " + winnerName + " with ₹" + winnerAmount
            : "Auction closed with no bids.");

        messagingTemplate.convertAndSend("/topic/auction/" + auctionId, endMsg);

        return item;
    }
}

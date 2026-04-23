// app.js — auction.html bidding room; auth delegated to auth.js

const params     = new URLSearchParams(window.location.search);
const AUCTION_ID = parseInt(params.get('id') || '1', 10);
const RECONNECT_MS = 5000;

let stompClient  = null;
let auctionEnded = false;
let countdownInterval = null;

document.addEventListener('auth:ready', ({ detail }) => {
    document.getElementById('guestSection')?.classList.add('hidden');
    if (!auctionEnded) document.getElementById('bidSection')?.classList.remove('hidden');
    setStatus('Signed in! Connecting…', 'success');
    if (stompClient) stompClient.deactivate();
    connectWebSocket(detail.jwt);
});

document.addEventListener('auth:signout', () => {
    document.getElementById('guestSection')?.classList.remove('hidden');
    document.getElementById('bidSection')?.classList.add('hidden');
    if (stompClient) stompClient.deactivate();
    connectWebSocket(null);
    setStatus('Signed out.', '');
});

function connectWebSocket(jwt) {
    showOverlay(false);
    const connectHeaders = {};
    if (jwt) connectHeaders['Authorization'] = 'Bearer ' + jwt;

    stompClient = new window.StompJs.Client({
        webSocketFactory: () => new SockJS('/ws'),
        connectHeaders,
        reconnectDelay: RECONNECT_MS,
        heartbeatIncoming: 10000,
        heartbeatOutgoing: 10000,
        debug: str => console.debug('[STOMP]', str)
    });

    stompClient.onConnect = () => {
        showOverlay(false);
        setStatus('🟢 Connected', 'success');
        loadAuctionData();

        stompClient.subscribe(`/topic/auction/${AUCTION_ID}`, msg => {
            handleIncomingMessage(JSON.parse(msg.body));
        });

        if (jwt) {
            stompClient.subscribe('/user/queue/outbid', msg => {
                showOutbidAlert(JSON.parse(msg.body));
            });
        }
    };

    stompClient.onDisconnect = () => showOverlay(true);
    stompClient.onStompError = frame => {
        console.error('[STOMP error]', frame.headers['message']);
        showOverlay(true);
    };

    stompClient.activate();
}

async function loadAuctionData() {
    try {
        const res = await fetch(`/api/auctions/${AUCTION_ID}`);
        if (!res.ok) { document.getElementById('auctionTitle').textContent = 'Auction not found'; return; }
        const data    = await res.json();
        const auction = data.auction;

        document.title = `${escapeHtml(auction.title)} — LiveBid`;
        document.getElementById('auctionTitle').textContent = escapeHtml(auction.title);
        document.getElementById('auctionDesc').textContent  = escapeHtml(auction.description || '');
        document.getElementById('currentPrice').textContent = formatINR(auction.currentHighestBid || auction.startingPrice);

        startCountdown(auction.auctionEndTime);

        if (auction.status === 'CLOSED') {
            handleAuctionEnded({ message: 'This auction has already ended.' });
        }

        const bids = data.bids || [];
        if (bids.length > 0) {
            document.getElementById('bidTimeline').innerHTML = '';
            bids.forEach(bid => prependBidToTimeline({
                username:  bid.user?.username || 'Bidder',
                amount:    bid.amount,
                timestamp: bid.timestamp
            }, false));
        }
    } catch (e) {
        console.error('Failed to load auction data', e);
    }
}

function startCountdown(endTimeStr) {
    if (!endTimeStr) return;
    const endTime = new Date(endTimeStr).getTime();
    const timerEl = document.getElementById('countdownTimer');
    const barEl   = document.getElementById('countdownBar');

    if (countdownInterval) clearInterval(countdownInterval);

    function tick() {
        const remaining = endTime - Date.now();
        if (remaining <= 0) {
            timerEl.textContent = 'Auction Ended';
            barEl.classList.add('countdown-expired');
            clearInterval(countdownInterval);
            document.getElementById('bidSection')?.classList.add('hidden');
            document.getElementById('guestSection')?.classList.add('hidden');
            document.getElementById('auctionBadge').textContent = 'CLOSED';
            document.getElementById('auctionBadge').classList.add('ended');
            auctionEnded = true;
            return;
        }
        if (remaining < 300_000) barEl.classList.add('countdown-urgent');
        const h = Math.floor(remaining / 3_600_000);
        const m = Math.floor((remaining % 3_600_000) / 60_000);
        const s = Math.floor((remaining % 60_000) / 1_000);
        timerEl.textContent = `${pad(h)}h ${pad(m)}m ${pad(s)}s`;
    }
    tick();
    countdownInterval = setInterval(tick, 1000);
}

function pad(n) { return String(n).padStart(2, '0'); }

function handleIncomingMessage(data) {
    if (data.type === 'BID') {
        updatePrice(data.amount);
        prependBidToTimeline(data, true);
    } else if (data.type === 'AUCTION_ENDED') {
        handleAuctionEnded(data);
    }
}

function handleAuctionEnded(data) {
    auctionEnded = true;
    if (countdownInterval) clearInterval(countdownInterval);
    document.getElementById('auctionBadge').textContent = 'CLOSED';
    document.getElementById('auctionBadge').classList.add('ended');
    document.getElementById('countdownTimer').textContent = 'Auction Ended';
    document.getElementById('countdownBar').classList.add('countdown-expired');
    document.getElementById('bidSection')?.classList.add('hidden');
    document.getElementById('guestSection')?.classList.add('hidden');

    const banner = document.createElement('div');
    banner.className = 'winner-banner';
    banner.textContent = escapeHtml(data.message || 'Auction has ended.');
    document.querySelector('.auction-card')?.appendChild(banner);
}

function showOutbidAlert(data) {
    setStatus('⚠️ You have been outbid! ' + escapeHtml(data.message || ''), 'error');
}

document.addEventListener('DOMContentLoaded', () => {
    if (!window.__auth?.jwt) connectWebSocket(null);

    document.getElementById('placeBidBtn')?.addEventListener('click', () => {
        if (auctionEnded) { setStatus('This auction has ended.', 'error'); return; }
        const jwt = window.__auth?.jwt;
        if (!jwt) { setStatus('Please sign in to bid.', 'error'); return; }

        const input  = document.getElementById('bidAmount');
        const amount = parseFloat(input.value.trim());
        if (!amount || amount <= 0) { setStatus('Please enter a valid bid amount.', 'error'); return; }
        if (!stompClient?.connected) { setStatus('Not connected. Please wait…', 'error'); return; }

        setBidButtonLoading(true);
        input.value = '';
        setStatus('Submitting bid…', '');

        // JWT sent in STOMP headers only — never in the JSON body
        stompClient.publish({
            destination: '/app/bid',
            headers: { 'Authorization': 'Bearer ' + jwt },
            body: JSON.stringify({ auctionItemId: AUCTION_ID, amount })
        });

        setTimeout(() => setBidButtonLoading(false), 2000);
    });
});

function updatePrice(newAmount) {
    const el        = document.getElementById('currentPrice');
    const formatted = formatINR(newAmount);
    if (el.textContent !== formatted) {
        el.textContent = formatted;
        el.classList.remove('price-update-flash');
        void el.offsetWidth;
        el.classList.add('price-update-flash');
    }
}

function prependBidToTimeline(bid, isNew) {
    const timeline = document.getElementById('bidTimeline');
    timeline.querySelector('.timeline-empty')?.remove();
    const entry = document.createElement('div');
    entry.className = 'timeline-entry' + (isNew ? ' new-entry' : '');
    const time = bid.timestamp
        ? new Date(bid.timestamp).toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit', second: '2-digit' })
        : '—';
    entry.innerHTML = `
        <div class="bid-user">👤 ${escapeHtml(bid.username || 'Bidder')}</div>
        <div class="bid-amount">${formatINR(bid.amount)}</div>
        <div class="bid-time">${time}</div>
    `;
    timeline.insertBefore(entry, timeline.firstChild);
    if (isNew) {
        setBidButtonLoading(false);
        setStatus(`New high bid: ${formatINR(bid.amount)}`, 'success');
        setTimeout(() => setStatus('', ''), 4000);
        setTimeout(() => entry.classList.remove('new-entry'), 4000);
    }
}

function setBidButtonLoading(loading) {
    const btn = document.getElementById('placeBidBtn');
    if (!btn) return;
    btn.disabled = loading;
    document.getElementById('btnText').textContent = loading ? 'Placing…' : 'Place Bid';
    document.getElementById('btnSpinner').classList.toggle('hidden', !loading);
}

function showOverlay(visible) {
    document.getElementById('connectionOverlay')?.classList.toggle('hidden', !visible);
}

function formatINR(amount) {
    return new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', minimumFractionDigits: 2 }).format(amount);
}

function setStatus(msg, type) {
    const el = document.getElementById('statusMessage');
    if (!el) return;
    el.textContent = msg;
    el.className   = 'status-message';
    if (type === 'success') el.classList.add('status-success');
    if (type === 'error')   el.classList.add('status-error');
}

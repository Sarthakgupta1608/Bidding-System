// marketplace.js — drives index.html; auth delegated to auth.js

let countdownIntervals = [];

// Show "List Item" button only after backend confirms ADMIN role
document.addEventListener('auth:role', ({ detail }) => {
    const btn = document.getElementById('createAuctionBtn');
    if (!btn) return;
    if (detail.role === 'ADMIN') {
        btn.classList.remove('hidden');
        btn.style.display = '';
    } else {
        btn.classList.add('hidden');
        btn.style.display = 'none';
    }
});

document.addEventListener('auth:signout', () => {
    const btn = document.getElementById('createAuctionBtn');
    if (btn) { btn.classList.add('hidden'); btn.style.display = 'none'; }
});

async function loadLiveAuctions() {
    const grid = document.getElementById('auctionGrid');
    try {
        const res = await fetch('/api/auctions/live');
        const auctions = await res.json();

        countdownIntervals.forEach(clearInterval);
        countdownIntervals = [];

        if (!auctions || auctions.length === 0) {
            grid.innerHTML = `
                <div class="grid-empty">
                    <p>🏷️ No live auctions right now.</p>
                    <p>Check back soon!</p>
                </div>`;
            return;
        }

        grid.innerHTML = '';
        auctions.forEach(auction => {
            grid.appendChild(buildAuctionCard(auction));
            startCountdown(auction.id, auction.auctionEndTime);
        });

    } catch (e) {
        grid.innerHTML = `<div class="grid-empty"><p>Failed to load auctions. Is the server running?</p></div>`;
        console.error(e);
    }
}

function buildAuctionCard(auction) {
    const card = document.createElement('div');
    card.className = 'auction-grid-card';
    card.id = `card-${auction.id}`;

    const bid = auction.currentHighestBid || auction.startingPrice;
    card.innerHTML = `
        <div class="card-badge">LIVE</div>
        <h3 class="card-title">${escapeHtml(auction.title)}</h3>
        <p class="card-desc">${escapeHtml(auction.description || '')}</p>
        <div class="card-price-row">
            <span class="card-price-label">Highest Bid</span>
            <span class="card-price" id="price-${auction.id}">${formatINR(bid)}</span>
        </div>
        <div class="card-countdown" id="countdown-${auction.id}">⏱ Calculating…</div>
        <a href="auction.html?id=${auction.id}" class="card-join-btn">Join Auction →</a>
    `;
    return card;
}

function startCountdown(auctionId, endTimeStr) {
    const endTime = new Date(endTimeStr).getTime();
    const el   = document.getElementById(`countdown-${auctionId}`);
    const card = document.getElementById(`card-${auctionId}`);

    function tick() {
        const remaining = endTime - Date.now();
        if (remaining <= 0) {
            if (el)   el.textContent = '⏱ Auction Ended';
            if (card) card.classList.add('card-ended');
            return;
        }
        const h = Math.floor(remaining / 3_600_000);
        const m = Math.floor((remaining % 3_600_000) / 60_000);
        const s = Math.floor((remaining % 60_000) / 1_000);
        if (el) el.textContent = `⏱ ${pad(h)}h ${pad(m)}m ${pad(s)}s`;
        if (remaining < 300_000 && el) el.classList.add('countdown-urgent');
    }
    tick();
    countdownIntervals.push(setInterval(tick, 1000));
}

function pad(n) { return String(n).padStart(2, '0'); }

function openCreateModal() {
    if (window.__auth?.role !== 'ADMIN') return;
    document.getElementById('createModal').classList.remove('hidden');
}

function closeCreateModal() {
    document.getElementById('createModal').classList.add('hidden');
    document.getElementById('modalStatus').textContent = '';
}

async function submitCreateAuction() {
    const jwt = window.__auth?.jwt;
    if (!jwt || window.__auth?.role !== 'ADMIN') return;

    const title           = document.getElementById('m-title').value.trim();
    const description     = document.getElementById('m-desc').value.trim();
    const startingPrice   = parseFloat(document.getElementById('m-price').value);
    const durationInHours = parseInt(document.getElementById('m-duration').value);
    const statusEl        = document.getElementById('modalStatus');

    if (!title || !startingPrice || !durationInHours) {
        statusEl.textContent = 'Please fill in all required fields.';
        statusEl.className = 'status-message status-error';
        return;
    }

    const btn = document.getElementById('submitAuctionBtn');
    btn.disabled = true;
    btn.textContent = 'Creating…';
    statusEl.textContent = '';

    try {
        const res = await fetch('/api/auctions/create', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'Authorization': 'Bearer ' + jwt },
            body: JSON.stringify({ title, description, startingPrice, durationInHours })
        });
        if (!res.ok) throw new Error(await res.text() || 'Server error');

        statusEl.textContent = '✅ Auction created!';
        statusEl.className = 'status-message status-success';
        ['m-title','m-desc','m-price','m-duration'].forEach(id => document.getElementById(id).value = '');
        setTimeout(() => { closeCreateModal(); loadLiveAuctions(); }, 1200);
    } catch (e) {
        statusEl.textContent = '❌ ' + escapeHtml(e.message);
        statusEl.className = 'status-message status-error';
    } finally {
        btn.disabled = false;
        btn.textContent = 'Create Auction';
    }
}

function formatINR(amount) {
    return new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', minimumFractionDigits: 2 }).format(amount);
}

function escapeHtml(str) {
    return String(str || '')
        .replace(/&/g, '&amp;').replace(/</g, '&lt;')
        .replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#039;');
}

document.addEventListener('DOMContentLoaded', () => {
    loadLiveAuctions();
    setInterval(loadLiveAuctions, 30_000);
});

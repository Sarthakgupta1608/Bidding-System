// admin.js — Admin Dashboard; auth and RBAC guarded by auth.js

document.getElementById('adminContent')?.classList.add('hidden');
document.getElementById('accessGate')?.classList.remove('hidden');

document.addEventListener('auth:role', ({ detail }) => {
    if (detail.role === 'ADMIN') {
        document.getElementById('accessGate')?.classList.add('hidden');
        document.getElementById('adminContent')?.classList.remove('hidden');
        loadActiveAuctions();
    }
});

document.addEventListener('DOMContentLoaded', () => {
    if (!localStorage.getItem('livebid_token')) {
        const gate = document.getElementById('accessGate');
        if (gate) gate.innerHTML =
            '<p style="color:var(--muted);padding:4rem;text-align:center">🔒 Please sign in with an admin Google account.</p>';
    }
});

async function loadActiveAuctions() {
    const wrap = document.getElementById('auctionTableWrap');
    wrap.innerHTML = '<div class="grid-loading"><div class="spinner"></div><p>Loading…</p></div>';

    try {
        const res      = await fetch('/api/auctions/live');
        const auctions = await res.json();

        if (!auctions || auctions.length === 0) {
            wrap.innerHTML = '<p class="timeline-empty">No active auctions found.</p>';
            return;
        }

        wrap.innerHTML = '';
        const table = document.createElement('table');
        table.className = 'admin-table';
        table.innerHTML = `
            <thead>
                <tr>
                    <th>ID</th><th>Title</th><th>Current Bid</th><th>Ends At</th><th>Action</th>
                </tr>
            </thead>
            <tbody id="auctionTableBody"></tbody>
        `;
        wrap.appendChild(table);

        const tbody = document.getElementById('auctionTableBody');
        auctions.forEach(auction => {
            const tr      = document.createElement('tr');
            tr.id         = `row-${auction.id}`;
            const endTime = auction.auctionEndTime
                ? new Date(auction.auctionEndTime).toLocaleString('en-IN')
                : '—';
            const bid     = auction.currentHighestBid || auction.startingPrice;

            tr.innerHTML = `
                <td class="table-id">#${escapeHtml(String(auction.id))}</td>
                <td class="table-title">${escapeHtml(auction.title)}</td>
                <td class="table-bid">${formatINR(bid)}</td>
                <td class="table-time">${escapeHtml(endTime)}</td>
                <td>
                    <button class="btn-end" id="end-btn-${auction.id}"
                            onclick="endAuction(${auction.id})">End Auction</button>
                </td>
            `;
            tbody.appendChild(tr);
        });

    } catch (e) {
        wrap.innerHTML = `<p class="status-error" style="padding:1rem">Failed to load: ${escapeHtml(e.message)}</p>`;
    }
}

async function endAuction(auctionId) {
    const jwt = window.__auth?.jwt;
    if (!jwt) return;

    const btn = document.getElementById(`end-btn-${auctionId}`);
    if (btn) { btn.disabled = true; btn.textContent = 'Ending…'; }

    try {
        const res = await fetch(`/api/auctions/${auctionId}/end`, {
            method: 'PATCH',
            headers: { 'Authorization': 'Bearer ' + jwt }
        });
        if (!res.ok) throw new Error(await res.text() || `HTTP ${res.status}`);

        const row = document.getElementById(`row-${auctionId}`);
        if (row) { row.style.opacity = '0.45'; row.style.textDecoration = 'line-through'; }
        if (btn) { btn.textContent = '✅ Ended'; btn.className = 'btn-end btn-ended'; }

    } catch (e) {
        if (btn) { btn.disabled = false; btn.textContent = 'End Auction'; }
        alert('Failed to end auction: ' + e.message);
    }
}

async function adminCreateAuction() {
    const jwt = window.__auth?.jwt;
    if (!jwt) return;

    const title           = document.getElementById('aTitle').value.trim();
    const description     = document.getElementById('aDesc').value.trim();
    const startingPrice   = parseFloat(document.getElementById('aPrice').value);
    const durationInHours = parseInt(document.getElementById('aDuration').value);
    const statusEl        = document.getElementById('createStatus');

    if (!title || !startingPrice || !durationInHours) {
        statusEl.textContent = 'Please fill in all required fields.';
        statusEl.className   = 'status-message status-error';
        return;
    }

    const btn = document.getElementById('createBtn');
    btn.disabled = true;
    btn.textContent = 'Creating…';
    statusEl.textContent = '';

    try {
        const res = await fetch('/api/admin/auctions', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'Authorization': 'Bearer ' + jwt },
            body: JSON.stringify({ title, description, startingPrice, durationInHours })
        });
        if (!res.ok) throw new Error(await res.text() || 'Server error');

        statusEl.textContent = '✅ Auction created!';
        statusEl.className   = 'status-message status-success';
        ['aTitle','aDesc','aPrice','aDuration'].forEach(id => document.getElementById(id).value = '');
        setTimeout(() => loadActiveAuctions(), 1000);
    } catch (e) {
        statusEl.textContent = '❌ ' + escapeHtml(e.message);
        statusEl.className   = 'status-message status-error';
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

/**
 * CampusPulse - Lecturer Availability Management System Frontend
 */

let currentUser = null;
let currentLecturer = null;
let countdown = 15;
let timerInterval = null;
let cachedLecturers = [];
let adminCache = { lecturers: [], users: [], appointments: [] };
let modalTimetable = [];

// -------------------------------------------------------------
// SHARED HELPERS
// -------------------------------------------------------------
async function apiFetch(url, postParams = null) {
    const opts = postParams ? {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams(postParams).toString()
    } : {};
    const res = await fetch(url, opts);
    const data = await res.json();
    return { ok: res.ok && data.success !== false, status: res.status, data };
}

function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

function shortTime(t) { return t ? String(t).slice(0, 5) : ''; }

function formatTime(ts) {
    if (!ts) return 'Recently';
    const d = new Date(String(ts).replace(' ', 'T'));
    if (isNaN(d.getTime())) return ts;
    const sec = Math.floor((Date.now() - d.getTime()) / 1000);
    if (sec < 60) return 'Just now';
    if (sec < 3600) return `${Math.floor(sec / 60)} min ago`;
    if (sec < 86400) return `${Math.floor(sec / 3600)} hr ago`;
    return d.toLocaleDateString() + ' ' + d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
}

function todayISO() {
    const d = new Date();
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

function nextDateForDay(dayName) {
    const map = { SUNDAY: 0, MONDAY: 1, TUESDAY: 2, WEDNESDAY: 3, THURSDAY: 4, FRIDAY: 5, SATURDAY: 6 };
    const target = map[dayName] ?? 1;
    const d = new Date();
    let diff = (target - d.getDay() + 7) % 7;
    if (diff === 0) diff = 7;
    d.setDate(d.getDate() + diff);
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

function showAlert(el, msg, type = 'error') {
    if (!el) return;
    el.className = `alert alert-${type}`;
    el.style.display = 'block';
    el.textContent = msg;
}

function openModal(id) { const el = document.getElementById(id); if (el) el.classList.add('open'); }
function closeModal(id) { const el = document.getElementById(id); if (el) el.classList.remove('open'); }

async function logoutUser() {
    try { await apiFetch('/api/auth', { action: 'logout' }); } catch (_) {}
    window.location.href = 'index.html';
}

// -------------------------------------------------------------
// NOTIFICATIONS (Shared for Student & Lecturer)
// -------------------------------------------------------------
async function loadNotifications() {
    if (!currentUser) return;
    try {
        const { ok, data } = await apiFetch('/api/notifications');
        if (!ok) return;
        const badge = document.getElementById('notifBadge');
        if (badge) {
            badge.style.display = data.unreadCount > 0 ? 'inline-flex' : 'none';
            badge.textContent = data.unreadCount;
        }
        const listEl = document.getElementById('notifList');
        if (!listEl) return;
        const items = data.notifications || [];
        if (items.length === 0) {
            listEl.innerHTML = '<div class="empty-state"><h3>All Caught Up</h3><p>No notifications yet.</p></div>';
            return;
        }
        listEl.innerHTML = items.map(n => `
            <div class="notif-item ${n.isRead ? '' : 'unread'}">
                <div>
                    <div class="notif-title">${escapeHtml(n.title)}</div>
                    <div class="notif-msg">${escapeHtml(n.message)}</div>
                    <div class="notif-time">${formatTime(n.createdAt)}</div>
                </div>
                ${n.isRead ? '<span style="font-size:0.72rem;color:var(--text-muted);">Read</span>' :
                    `<button class="btn btn-outline btn-sm" onclick="markNotifRead(${n.id})">Mark Read</button>`}
            </div>
        `).join('');
    } catch (_) {}
}

function openNotifModal() { openModal('notifModal'); loadNotifications(); }
async function markNotifRead(id) { await apiFetch('/api/notifications', { action: 'read', id }); loadNotifications(); }
async function markAllNotifsRead() { await apiFetch('/api/notifications', { action: 'read_all' }); loadNotifications(); }

// -------------------------------------------------------------
// PUBLIC & STUDENT DASHBOARD (index.html)
// -------------------------------------------------------------
async function initStudentDashboard() {
    try {
        const { data } = await apiFetch('/api/auth');
        if (data.authenticated && data.user) currentUser = data.user;
    } catch (_) {}

    renderNavbarActions();
    loadDepartments();
    loadLecturers();
    if (currentUser) loadNotifications();

    const searchInput = document.getElementById('searchInput');
    const deptFilter = document.getElementById('deptFilter');
    const statusFilter = document.getElementById('statusFilter');
    const refreshBtn = document.getElementById('refreshBtn');

    let debounce;
    if (searchInput) searchInput.addEventListener('input', () => { clearTimeout(debounce); debounce = setTimeout(loadLecturers, 250); });
    if (deptFilter) deptFilter.addEventListener('change', loadLecturers);
    if (statusFilter) statusFilter.addEventListener('change', loadLecturers);
    if (refreshBtn) refreshBtn.addEventListener('click', () => { countdown = 15; loadLecturers(); });

    const stuFilter = document.getElementById('studentApptFilter');
    if (stuFilter) stuFilter.addEventListener('change', loadStudentAppointments);

    const bookDate = document.getElementById('bookDate');
    if (bookDate) {
        bookDate.min = todayISO();
        bookDate.addEventListener('change', refreshModalDateSlots);
    }

    const bookForm = document.getElementById('bookAppointmentForm');
    if (bookForm) bookForm.addEventListener('submit', submitBooking);

    initFeedbackModal();
    startAutoRefreshTimer();
}

function renderNavbarActions() {
    const nav = document.getElementById('navActions');
    const tabBar = document.getElementById('studentTabBar');
    if (!nav) return;

    if (!currentUser) {
        nav.innerHTML = `<a href="login.html" class="btn btn-primary">Sign In / Register &rarr;</a>`;
        if (tabBar) tabBar.style.display = 'none';
        return;
    }

    let portalBtn = '';
    if (currentUser.role === 'LECTURER') portalBtn = `<a href="dashboard.html" class="btn btn-primary">Lecturer Portal</a>`;
    else if (currentUser.role === 'ADMIN') portalBtn = `<a href="admin.html" class="btn btn-primary">Admin Dashboard</a>`;

    const notifBtn = (currentUser.role === 'STUDENT' || currentUser.role === 'LECTURER')
        ? `<button class="btn btn-outline notif-btn" onclick="openNotifModal()" title="Notifications">🔔 <span id="notifBadge" class="notif-badge" style="display:none;">0</span></button>` : '';

    nav.innerHTML = `
        <span style="font-size:0.85rem;font-weight:600;color:#334155;">${escapeHtml(currentUser.name)} <small style="color:var(--primary);">(${currentUser.role})</small></span>
        ${notifBtn}
        ${portalBtn}
        <button class="btn btn-danger btn-sm" onclick="logoutUser()">Log Out</button>
    `;
    if (tabBar && currentUser.role === 'STUDENT') tabBar.style.display = 'flex';
}

function switchStudentTab(tab) {
    document.getElementById('viewBoard').style.display = tab === 'board' ? 'block' : 'none';
    document.getElementById('viewAppointments').style.display = tab === 'appointments' ? 'block' : 'none';
    document.getElementById('btnViewBoard').classList.toggle('active', tab === 'board');
    document.getElementById('btnViewAppts').classList.toggle('active', tab === 'appointments');
    if (tab === 'appointments') loadStudentAppointments();
}

function startAutoRefreshTimer() {
    if (timerInterval) clearInterval(timerInterval);
    countdown = 15;
    const el = document.getElementById('countdownVal');
    if (el) el.innerText = countdown;
    timerInterval = setInterval(() => {
        countdown--;
        if (el) el.innerText = countdown;
        if (countdown <= 0) {
            countdown = 15;
            loadLecturers();
            if (currentUser) loadNotifications();
        }
    }, 1000);
}

async function loadDepartments() {
    const sel = document.getElementById('deptFilter');
    if (!sel) return;
    try {
        const { ok, data } = await apiFetch('/api/lecturers?action=departments');
        if (ok && data.departments) {
            const cur = sel.value;
            sel.innerHTML = '<option value="ALL">All Departments</option>';
            data.departments.forEach(d => {
                const o = document.createElement('option');
                o.value = d; o.textContent = d;
                if (d === cur) o.selected = true;
                sel.appendChild(o);
            });
        }
    } catch (_) {}
}

async function loadLecturers() {
    const grid = document.getElementById('lecturerGrid');
    const alertBox = document.getElementById('dashboardAlert');
    const search = encodeURIComponent(document.getElementById('searchInput')?.value.trim() || '');
    const dept = encodeURIComponent(document.getElementById('deptFilter')?.value || 'ALL');
    const status = encodeURIComponent(document.getElementById('statusFilter')?.value || 'ALL');

    try {
        const { ok, data } = await apiFetch(`/api/lecturers?search=${search}&department=${dept}&status=${status}`);
        if (!ok) {
            showAlert(alertBox, data.message || 'Unable to load lecturers.', 'error');
            if (grid) grid.innerHTML = '<div class="empty-state"><h3>No Lecturers Found</h3><p>Database unavailable.</p></div>';
            return;
        }
        if (alertBox) alertBox.style.display = 'none';
        cachedLecturers = data.lecturers || [];
        updateStatsFromList(cachedLecturers);
        renderLecturerGrid(cachedLecturers);
    } catch (_) {
        showAlert(alertBox, 'Connection error: Cannot reach backend server.', 'error');
    }
}

function updateStatsFromList(list) {
    let a = 0, b = 0, ab = 0;
    list.forEach(l => {
        const s = (l.status || '').toUpperCase();
        if (s === 'AVAILABLE') a++; else if (s === 'BUSY') b++; else if (s === 'ABSENT') ab++;
    });
    const set = (id, v) => { const e = document.getElementById(id); if (e) e.innerText = v; };
    set('statTotal', list.length); set('statAvailable', a); set('statBusy', b); set('statAbsent', ab);
}

function renderLecturerGrid(list) {
    const grid = document.getElementById('lecturerGrid');
    if (!grid) return;
    if (!list.length) {
        grid.innerHTML = '<div class="empty-state"><h3>No Lecturers Found</h3><p>No lecturers match your search or filter criteria.</p></div>';
        return;
    }
    grid.innerHTML = list.map(l => {
        const status = (l.status || 'AVAILABLE').toUpperCase();
        const badge = status === 'AVAILABLE' ? 'status-available' : status === 'BUSY' ? 'status-busy' : 'status-absent';
        const ratingText = l.reviewCount > 0 ? `★ ${Number(l.avgRating).toFixed(1)} (${l.reviewCount})` : '★ No reviews yet';
        return `
        <div class="lecturer-card">
            <div>
                <div class="card-top">
                    <div>
                        <h3 class="lecturer-name">${escapeHtml(l.name)}</h3>
                        <div class="lecturer-dept">${escapeHtml(l.department)}</div>
                    </div>
                    <span class="status-badge ${badge}"><span class="status-dot"></span>${status}</span>
                </div>
                <div class="details-list">
                    <div class="detail-item"><span class="detail-label">Subject:</span><span class="detail-val">${escapeHtml(l.subject)}</span></div>
                    <div class="detail-item"><span class="detail-label">Room:</span><span class="room-badge">${escapeHtml(l.roomNumber || 'TBD')}</span></div>
                </div>
                <div class="card-rating">${ratingText}</div>
                ${l.message ? `<div class="card-message">"${escapeHtml(l.message)}"</div>` : ''}
            </div>
            <div>
                <div class="card-actions">
                    <button class="btn btn-primary btn-sm" onclick="openLecturerModal(${l.id}, 'book')">📅 Timetable &amp; Book</button>
                    <button class="btn btn-outline btn-sm" onclick="openLecturerModal(${l.id}, 'reviews')">⭐ Reviews</button>
                </div>
                <div class="card-footer">
                    <span>Updated: <strong>${formatTime(l.updatedAt)}</strong></span>
                    <span style="color:#94a3b8;font-size:0.7rem;">ID: #${l.id}</span>
                </div>
            </div>
        </div>`;
    }).join('');
}

// Lecturer Detail / Timetable / Booking Modal
async function openLecturerModal(lecId, tab = 'book') {
    const lec = cachedLecturers.find(x => x.id === lecId);
    document.getElementById('modalLecName').textContent = lec ? lec.name : 'Lecturer';
    document.getElementById('modalLecMeta').textContent = lec ? `${lec.department} • ${lec.subject} • Room ${lec.roomNumber}` : '';
    document.getElementById('bookLecturerId').value = lecId;
    document.getElementById('bookSlotId').value = '0';
    document.getElementById('bookingAlert').style.display = 'none';

    const dateEl = document.getElementById('bookDate');
    if (dateEl && !dateEl.value) dateEl.value = todayISO();

    const isStudent = currentUser && currentUser.role === 'STUDENT';
    document.getElementById('bookAppointmentForm').style.display = isStudent ? 'block' : 'none';
    document.getElementById('bookingAuthPrompt').style.display = isStudent ? 'none' : 'block';

    switchModalTab(tab);
    openModal('lecturerModal');
    await refreshModalDateSlots();
}

function switchModalTab(tab) {
    document.getElementById('modalBookSection').style.display = tab === 'book' ? 'block' : 'none';
    document.getElementById('modalReviewsSection').style.display = tab === 'reviews' ? 'block' : 'none';
    document.getElementById('modalTabBook').classList.toggle('active', tab === 'book');
    document.getElementById('modalTabReviews').classList.toggle('active', tab === 'reviews');
}

async function refreshModalDateSlots() {
    const lecId = document.getElementById('bookLecturerId').value;
    const dateVal = document.getElementById('bookDate').value || todayISO();
    const { ok, data } = await apiFetch(`/api/lecturers?action=details&id=${lecId}&date=${encodeURIComponent(dateVal)}`);
    if (!ok) return;

    modalTimetable = data.timetable || [];
    const booked = data.bookedSlots || [];
    const listEl = document.getElementById('modalTimetableList');
    if (!modalTimetable.length) {
        listEl.innerHTML = '<div class="empty-state" style="grid-column:1/-1;padding:1.25rem;"><p>No weekly timetable slots configured yet.</p></div>';
    } else {
        listEl.innerHTML = modalTimetable.map(s => {
            const avail = s.slotStatus === 'AVAILABLE';
            return `
            <div class="slot-card ${avail ? 'slot-available slot-selectable' : 'slot-occupied'}"
                 onclick="${avail ? `selectSlot(${s.id}, '${s.dayOfWeek}', '${shortTime(s.startTime)}', '${shortTime(s.endTime)}')` : ''}">
                <div class="slot-day">${s.dayOfWeek} &bull; ${s.slotStatus}</div>
                <div class="slot-time">${shortTime(s.startTime)} - ${shortTime(s.endTime)}</div>
                <div class="slot-meta">${escapeHtml(s.title || 'Consultation')} (${escapeHtml(s.roomNumber || 'Office')})</div>
            </div>`;
        }).join('');
    }

    const hintEl = document.getElementById('dateBookedHint');
    if (hintEl) {
        hintEl.innerHTML = booked.length
            ? `<strong style="color:#b91c1c;">Already booked on ${dateVal}:</strong> ` + booked.map(b => `${shortTime(b.startTime)}-${shortTime(b.endTime)} (${b.status})`).join(', ')
            : `<span style="color:#15803d;">No appointments booked yet on ${dateVal}.</span>`;
    }

    const reviewsEl = document.getElementById('modalReviewsList');
    const fb = data.feedback || [];
    reviewsEl.innerHTML = !fb.length
        ? '<div class="empty-state"><h3>No Reviews Yet</h3><p>Be the first student to rate a completed session.</p></div>'
        : fb.map(r => `
            <div class="review-card">
                <div style="display:flex;justify-content:space-between;align-items:center;">
                    <strong>${escapeHtml(r.studentName)}</strong>
                    <span style="color:#f59e0b;font-weight:700;">${'★'.repeat(r.rating)}${'☆'.repeat(5 - r.rating)}</span>
                </div>
                <p style="margin-top:0.35rem;font-size:0.88rem;color:#334155;">${escapeHtml(r.comment)}</p>
                <div style="font-size:0.75rem;color:var(--text-muted);margin-top:0.3rem;">Session: ${r.appointmentDate}</div>
            </div>`).join('');
}

function selectSlot(slotId, dayOfWeek, start, end) {
    document.getElementById('bookSlotId').value = slotId;
    document.getElementById('bookStart').value = start;
    document.getElementById('bookEnd').value = end;
    const dateEl = document.getElementById('bookDate');
    const chosen = new Date(dateEl.value + 'T00:00:00');
    const days = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'];
    if (isNaN(chosen.getTime()) || days[chosen.getDay()] !== dayOfWeek) {
        dateEl.value = nextDateForDay(dayOfWeek);
        refreshModalDateSlots();
    }
}

async function submitBooking(e) {
    e.preventDefault();
    const alertBox = document.getElementById('bookingAlert');
    const { ok, data } = await apiFetch('/api/appointments', {
        action: 'book',
        lecturer_id: document.getElementById('bookLecturerId').value,
        slot_id: document.getElementById('bookSlotId').value,
        appointment_date: document.getElementById('bookDate').value,
        start_time: document.getElementById('bookStart').value,
        end_time: document.getElementById('bookEnd').value,
        reason: document.getElementById('bookReason').value.trim()
    });
    if (ok) {
        showAlert(alertBox, data.message, 'success');
        document.getElementById('bookReason').value = '';
        refreshModalDateSlots();
    } else {
        showAlert(alertBox, data.message || 'Could not book appointment.', 'error');
    }
}

async function loadStudentAppointments() {
    const listEl = document.getElementById('studentApptList');
    if (!listEl) return;
    const status = document.getElementById('studentApptFilter')?.value || 'ALL';
    const { ok, data } = await apiFetch(`/api/appointments?status=${encodeURIComponent(status)}`);
    if (!ok) { listEl.innerHTML = `<div class="alert alert-error">${escapeHtml(data.message)}</div>`; return; }
    const list = data.appointments || [];
    if (!list.length) {
        listEl.innerHTML = '<div class="empty-state"><h3>No Appointments</h3><p>Book a slot from any lecturer card on the Live Board.</p></div>';
        return;
    }
    listEl.innerHTML = `<div class="table-wrap"><table class="data-table">
        <thead><tr><th>Date &amp; Time</th><th>Lecturer</th><th>Reason &amp; Note</th><th>Status</th><th>Actions</th></tr></thead>
        <tbody>${list.map(a => {
            const canCancel = ['PENDING', 'ACCEPTED', 'RESCHEDULED'].includes(a.status);
            const canRate = a.status === 'COMPLETED' && !a.feedbackId;
            return `<tr>
                <td><strong>${a.appointmentDate}</strong><br><small>${shortTime(a.startTime)} - ${shortTime(a.endTime)}</small></td>
                <td><strong>${escapeHtml(a.lecturerName)}</strong><br><small>${escapeHtml(a.department)} &bull; ${escapeHtml(a.roomNumber)}</small></td>
                <td>${escapeHtml(a.reason)}${a.lecturerNote ? `<br><small style="color:var(--primary);">Note: ${escapeHtml(a.lecturerNote)}</small>` : ''}</td>
                <td><span class="appt-badge appt-${a.status}">${a.status}</span></td>
                <td>
                    ${canCancel ? `<button class="btn btn-danger btn-sm" onclick="cancelAppointment(${a.id})">Cancel</button>` : ''}
                    ${canRate ? `<button class="btn btn-primary btn-sm" onclick="openFeedbackModal(${a.id})">★ Rate</button>` : ''}
                    ${a.feedbackId ? `<span style="color:#f59e0b;font-weight:700;">${'★'.repeat(a.rating)}</span>` : ''}
                </td>
            </tr>`;
        }).join('')}</tbody></table></div>`;
}

async function cancelAppointment(id) {
    const { ok, data } = await apiFetch('/api/appointments', { action: 'cancel', id });
    showAlert(document.getElementById('dashboardAlert'), data.message, ok ? 'success' : 'error');
    loadStudentAppointments();
}

function initFeedbackModal() {
    const stars = document.querySelectorAll('#starPicker span');
    stars.forEach(s => s.addEventListener('click', () => {
        const val = Number(s.dataset.v);
        document.getElementById('fbRating').value = val;
        stars.forEach(x => x.classList.toggle('active', Number(x.dataset.v) <= val));
    }));
    const form = document.getElementById('feedbackForm');
    if (form) form.addEventListener('submit', async e => {
        e.preventDefault();
        const alertBox = document.getElementById('feedbackAlert');
        const { ok, data } = await apiFetch('/api/feedback', {
            appointment_id: document.getElementById('fbApptId').value,
            rating: document.getElementById('fbRating').value,
            comment: document.getElementById('fbComment').value.trim()
        });
        if (ok) {
            closeModal('feedbackModal');
            showAlert(document.getElementById('dashboardAlert'), data.message, 'success');
            loadStudentAppointments();
            loadLecturers();
        } else showAlert(alertBox, data.message, 'error');
    });
}

function openFeedbackModal(apptId) {
    document.getElementById('fbApptId').value = apptId;
    document.getElementById('fbComment').value = '';
    document.getElementById('fbRating').value = '5';
    document.querySelectorAll('#starPicker span').forEach(x => x.classList.add('active'));
    document.getElementById('feedbackAlert').style.display = 'none';
    openModal('feedbackModal');
}

// -------------------------------------------------------------
// LOGIN & REGISTRATION PAGE (login.html)
// -------------------------------------------------------------
function initLoginPage() {
    const loginForm = document.getElementById('loginForm');
    const regForm = document.getElementById('registerForm');
    const alertBox = document.getElementById('loginAlert');
    const tabIn = document.getElementById('tabSignIn');
    const tabUp = document.getElementById('tabSignUp');

    if (tabIn && tabUp) {
        tabIn.addEventListener('click', () => {
            tabIn.classList.add('active'); tabUp.classList.remove('active');
            loginForm.style.display = 'block'; regForm.style.display = 'none'; alertBox.style.display = 'none';
        });
        tabUp.addEventListener('click', () => {
            tabUp.classList.add('active'); tabIn.classList.remove('active');
            regForm.style.display = 'block'; loginForm.style.display = 'none'; alertBox.style.display = 'none';
        });
    }

    const redirectByRole = role => {
        if (role === 'ADMIN') window.location.href = 'admin.html';
        else if (role === 'LECTURER') window.location.href = 'dashboard.html';
        else window.location.href = 'index.html';
    };

    if (loginForm) loginForm.addEventListener('submit', async e => {
        e.preventDefault();
        const email = document.getElementById('email').value.trim();
        const password = document.getElementById('password').value;
        if (!email || !password) { showAlert(alertBox, 'Please enter both email and password.', 'error'); return; }
        const btn = document.getElementById('loginSubmitBtn');
        btn.disabled = true; btn.innerText = 'Signing In...';
        try {
            const { ok, data } = await apiFetch('/api/auth', { action: 'login', email, password });
            if (ok) { showAlert(alertBox, 'Login successful! Redirecting...', 'success'); setTimeout(() => redirectByRole(data.role), 350); }
            else { showAlert(alertBox, data.message || 'Invalid credentials.', 'error'); btn.disabled = false; btn.innerText = 'Sign In'; }
        } catch (_) { showAlert(alertBox, 'Server error. Check Java server.', 'error'); btn.disabled = false; btn.innerText = 'Sign In'; }
    });

    if (regForm) regForm.addEventListener('submit', async e => {
        e.preventDefault();
        const { ok, data } = await apiFetch('/api/auth', {
            action: 'register',
            name: document.getElementById('regName').value.trim(),
            email: document.getElementById('regEmail').value.trim(),
            department: document.getElementById('regDept').value.trim(),
            password: document.getElementById('regPassword').value
        });
        if (ok) { showAlert(alertBox, 'Account created! Redirecting...', 'success'); setTimeout(() => redirectByRole('STUDENT'), 400); }
        else showAlert(alertBox, data.message || 'Registration failed.', 'error');
    });
}

// -------------------------------------------------------------
// LECTURER PORTAL (dashboard.html)
// -------------------------------------------------------------
async function initLecturerDashboard() {
    try {
        const { data } = await apiFetch('/api/auth');
        if (!data.authenticated || data.role !== 'LECTURER' || !data.lecturer) {
            window.location.href = data.authenticated ? 'index.html' : 'login.html';
            return;
        }
        currentUser = data.user;
        currentLecturer = data.lecturer;
        populateLecturerPortal(currentLecturer);
    } catch (_) { window.location.href = 'login.html'; return; }

    loadNotifications();
    loadLecturerTimetable();
    loadLecturerAppointments();
    loadLecturerFeedback();

    document.querySelectorAll('.status-radio-label').forEach(lbl => lbl.addEventListener('click', () => {
        document.querySelectorAll('.status-radio-label').forEach(l => l.classList.remove('active'));
        lbl.classList.add('active');
        const r = lbl.querySelector('input'); if (r) r.checked = true;
        updatePreviewCard();
    }));

    ['statusMessage', 'roomNumber'].forEach(id => document.getElementById(id)?.addEventListener('input', updatePreviewCard));

    document.getElementById('statusUpdateForm')?.addEventListener('submit', async e => {
        e.preventDefault();
        const status = document.querySelector('input[name="status"]:checked')?.value || 'AVAILABLE';
        const { ok, data } = await apiFetch('/api/lecturers', {
            status,
            message: document.getElementById('statusMessage').value.trim(),
            room_number: document.getElementById('roomNumber').value.trim()
        });
        if (ok && data.lecturer) {
            currentLecturer = data.lecturer;
            populateLecturerPortal(currentLecturer);
            showAlert(document.getElementById('portalAlert'), 'Status published successfully!', 'success');
        } else showAlert(document.getElementById('portalAlert'), data.message, 'error');
    });

    document.getElementById('slotForm')?.addEventListener('submit', saveTimetableSlot);
    document.getElementById('lecApptFilter')?.addEventListener('change', loadLecturerAppointments);
    document.getElementById('apptActionForm')?.addEventListener('submit', submitLecturerApptAction);
    document.getElementById('logoutBtn')?.addEventListener('click', logoutUser);
}

function switchLecturerTab(tab) {
    const map = { status: 'lecPanelStatus', timetable: 'lecPanelTimetable', appointments: 'lecPanelAppointments', feedback: 'lecPanelFeedback' };
    const btns = { status: 'lecTabStatus', timetable: 'lecTabTimetable', appointments: 'lecTabAppointments', feedback: 'lecTabFeedback' };
    Object.keys(map).forEach(k => {
        document.getElementById(map[k]).style.display = k === tab ? (k === 'status' ? 'grid' : 'block') : 'none';
        document.getElementById(btns[k]).classList.toggle('active', k === tab);
    });
}

function populateLecturerPortal(l) {
    const set = (id, v) => { const e = document.getElementById(id); if (e) e.innerText = v; };
    set('navLecturerName', l.name); set('navLecturerDept', l.department);
    set('profileName', l.name); set('profileEmail', l.email);
    set('profileDept', l.department); set('profileSubject', l.subject);
    document.getElementById('roomNumber').value = l.roomNumber || '';
    document.getElementById('statusMessage').value = l.message || '';
    const r = document.querySelector(`input[name="status"][value="${(l.status || 'AVAILABLE').toUpperCase()}"]`);
    if (r) {
        r.checked = true;
        document.querySelectorAll('.status-radio-label').forEach(x => x.classList.remove('active'));
        r.closest('.status-radio-label')?.classList.add('active');
    }
    updatePreviewCard();
}

function updatePreviewCard() {
    if (!currentLecturer) return;
    const status = document.querySelector('input[name="status"]:checked')?.value || 'AVAILABLE';
    const room = document.getElementById('roomNumber')?.value.trim() || currentLecturer.roomNumber;
    const msg = document.getElementById('statusMessage')?.value.trim() || '';
    const badge = status === 'AVAILABLE' ? 'status-available' : status === 'BUSY' ? 'status-busy' : 'status-absent';
    document.getElementById('previewCardContainer').innerHTML = `
    <div class="lecturer-card" style="margin:0;box-shadow:none;">
        <div>
            <div class="card-top">
                <div><h3 class="lecturer-name">${escapeHtml(currentLecturer.name)}</h3><div class="lecturer-dept">${escapeHtml(currentLecturer.department)}</div></div>
                <span class="status-badge ${badge}"><span class="status-dot"></span>${status}</span>
            </div>
            <div class="details-list">
                <div class="detail-item"><span class="detail-label">Subject:</span><span class="detail-val">${escapeHtml(currentLecturer.subject)}</span></div>
                <div class="detail-item"><span class="detail-label">Room:</span><span class="room-badge">${escapeHtml(room || 'TBD')}</span></div>
            </div>
            ${msg ? `<div class="card-message">"${escapeHtml(msg)}"</div>` : ''}
        </div>
        <div class="card-footer"><span>Last updated: <strong>Just now</strong></span><span>Student Preview</span></div>
    </div>`;
}

async function loadLecturerTimetable() {
    const grid = document.getElementById('lecTimetableGrid');
    if (!grid) return;
    const { ok, data } = await apiFetch('/api/timetable');
    const slots = ok ? (data.slots || []) : [];
    if (!slots.length) {
        grid.innerHTML = '<div class="empty-state" style="grid-column:1/-1;"><h3>No Slots Added</h3><p>Add your weekly office hours and occupied class times above.</p></div>';
        return;
    }
    grid.innerHTML = slots.map(s => `
        <div class="slot-card ${s.slotStatus === 'AVAILABLE' ? 'slot-available' : 'slot-occupied'}">
            <div class="slot-day">${s.dayOfWeek} &bull; ${s.slotStatus}</div>
            <div class="slot-time">${shortTime(s.startTime)} - ${shortTime(s.endTime)}</div>
            <div class="slot-meta">${escapeHtml(s.title || 'Slot')} (${escapeHtml(s.roomNumber || 'Office')})</div>
            <div style="display:flex;gap:0.4rem;margin-top:0.6rem;">
                <button class="btn btn-outline btn-sm" onclick='editSlot(${JSON.stringify(s)})'>Edit</button>
                <button class="btn btn-danger btn-sm" onclick="deleteSlot(${s.id})">Delete</button>
            </div>
        </div>
    `).join('');
}

function editSlot(s) {
    document.getElementById('slotId').value = s.id;
    document.getElementById('slotDay').value = s.dayOfWeek;
    document.getElementById('slotStatus').value = s.slotStatus;
    document.getElementById('slotStart').value = shortTime(s.startTime);
    document.getElementById('slotEnd').value = shortTime(s.endTime);
    document.getElementById('slotTitle').value = s.title || '';
    document.getElementById('slotRoom').value = s.roomNumber || '';
    document.getElementById('slotFormTitle').innerText = '✏️ Edit Weekly Timetable Slot';
    document.getElementById('slotCancelEdit').style.display = 'inline-flex';
}

function resetSlotForm() {
    document.getElementById('slotForm').reset();
    document.getElementById('slotId').value = '0';
    document.getElementById('slotFormTitle').innerText = '➕ Add Weekly Timetable Slot';
    document.getElementById('slotCancelEdit').style.display = 'none';
}

async function saveTimetableSlot(e) {
    e.preventDefault();
    const { ok, data } = await apiFetch('/api/timetable', {
        action: 'save',
        id: document.getElementById('slotId').value,
        day_of_week: document.getElementById('slotDay').value,
        slot_status: document.getElementById('slotStatus').value,
        start_time: document.getElementById('slotStart').value,
        end_time: document.getElementById('slotEnd').value,
        title: document.getElementById('slotTitle').value.trim(),
        room_number: document.getElementById('slotRoom').value.trim()
    });
    showAlert(document.getElementById('portalAlert'), data.message, ok ? 'success' : 'error');
    if (ok) { resetSlotForm(); loadLecturerTimetable(); }
}

async function deleteSlot(id) {
    const { ok, data } = await apiFetch('/api/timetable', { action: 'delete', id });
    showAlert(document.getElementById('portalAlert'), data.message, ok ? 'success' : 'error');
    if (ok) loadLecturerTimetable();
}

async function loadLecturerAppointments() {
    const listEl = document.getElementById('lecApptList');
    if (!listEl) return;
    const status = document.getElementById('lecApptFilter')?.value || 'ALL';
    const { ok, data } = await apiFetch(`/api/appointments?status=${encodeURIComponent(status)}`);
    const list = ok ? (data.appointments || []) : [];
    if (!list.length) {
        listEl.innerHTML = '<div class="empty-state"><h3>No Appointment Requests</h3><p>Student requests will appear here.</p></div>';
        return;
    }
    listEl.innerHTML = `<div class="table-wrap"><table class="data-table">
        <thead><tr><th>Date &amp; Time</th><th>Student</th><th>Reason</th><th>Status</th><th>Actions</th></tr></thead>
        <tbody>${list.map(a => `<tr>
            <td><strong>${a.appointmentDate}</strong><br><small>${shortTime(a.startTime)} - ${shortTime(a.endTime)}</small></td>
            <td><strong>${escapeHtml(a.studentName)}</strong><br><small>${escapeHtml(a.studentEmail)}</small></td>
            <td>${escapeHtml(a.reason)}${a.lecturerNote ? `<br><small style="color:var(--primary);">Note: ${escapeHtml(a.lecturerNote)}</small>` : ''}</td>
            <td><span class="appt-badge appt-${a.status}">${a.status}</span></td>
            <td><div class="table-actions">
                ${['PENDING', 'RESCHEDULED'].includes(a.status) ? `<button class="btn btn-success btn-sm" onclick="openApptAction(${a.id},'accept','${a.appointmentDate}','${shortTime(a.startTime)}','${shortTime(a.endTime)}')">Accept</button>` : ''}
                ${['PENDING', 'ACCEPTED', 'RESCHEDULED'].includes(a.status) ? `<button class="btn btn-warning btn-sm" onclick="openApptAction(${a.id},'reschedule','${a.appointmentDate}','${shortTime(a.startTime)}','${shortTime(a.endTime)}')">Reschedule</button>` : ''}
                ${['PENDING', 'ACCEPTED', 'RESCHEDULED'].includes(a.status) ? `<button class="btn btn-danger btn-sm" onclick="openApptAction(${a.id},'reject','${a.appointmentDate}','${shortTime(a.startTime)}','${shortTime(a.endTime)}')">Reject</button>` : ''}
                ${['ACCEPTED', 'RESCHEDULED'].includes(a.status) ? `<button class="btn btn-primary btn-sm" onclick="openApptAction(${a.id},'complete','${a.appointmentDate}','${shortTime(a.startTime)}','${shortTime(a.endTime)}')">Complete</button>` : ''}
            </div></td>
        </tr>`).join('')}</tbody></table></div>`;
}

function openApptAction(id, type, date, start, end) {
    document.getElementById('actApptId').value = id;
    document.getElementById('actApptType').value = type;
    document.getElementById('actNote').value = '';
    document.getElementById('apptActionAlert').style.display = 'none';
    const titles = { accept: 'Accept Appointment', reject: 'Reject Appointment', reschedule: 'Reschedule Appointment', complete: 'Complete Session' };
    document.getElementById('apptActionTitle').textContent = titles[type] || 'Update Appointment';
    const rFields = document.getElementById('rescheduleFields');
    rFields.style.display = type === 'reschedule' ? 'block' : 'none';
    if (type === 'reschedule') {
        const dEl = document.getElementById('actDate');
        dEl.min = todayISO(); dEl.value = date;
        document.getElementById('actStart').value = start;
        document.getElementById('actEnd').value = end;
    }
    openModal('apptActionModal');
}

async function submitLecturerApptAction(e) {
    e.preventDefault();
    const { ok, data } = await apiFetch('/api/appointments', {
        id: document.getElementById('actApptId').value,
        action: document.getElementById('actApptType').value,
        appointment_date: document.getElementById('actDate').value,
        start_time: document.getElementById('actStart').value,
        end_time: document.getElementById('actEnd').value,
        lecturer_note: document.getElementById('actNote').value.trim()
    });
    if (ok) {
        closeModal('apptActionModal');
        showAlert(document.getElementById('portalAlert'), data.message, 'success');
        loadLecturerAppointments();
    } else showAlert(document.getElementById('apptActionAlert'), data.message, 'error');
}

async function loadLecturerFeedback() {
    const listEl = document.getElementById('lecFeedbackList');
    const sumEl = document.getElementById('lecFeedbackSummary');
    if (!listEl) return;
    const { ok, data } = await apiFetch('/api/feedback');
    const fb = ok ? (data.feedback || []) : [];
    if (!fb.length) {
        sumEl.textContent = 'No student ratings yet.';
        listEl.innerHTML = '<div class="empty-state"><h3>No Feedback Yet</h3><p>Ratings appear here after students review completed sessions.</p></div>';
        return;
    }
    const avg = (fb.reduce((s, r) => s + Number(r.rating), 0) / fb.length).toFixed(1);
    sumEl.innerHTML = `Average Rating: <span style="color:#b45309;">★ ${avg} / 5.0</span> (${fb.length} review${fb.length > 1 ? 's' : ''})`;
    listEl.innerHTML = fb.map(r => `
        <div class="review-card">
            <div style="display:flex;justify-content:space-between;"><strong>${escapeHtml(r.studentName)}</strong><span style="color:#f59e0b;">${'★'.repeat(r.rating)}</span></div>
            <p style="margin-top:0.35rem;font-size:0.88rem;">${escapeHtml(r.comment)}</p>
            <small style="color:var(--text-muted);">Session Date: ${r.appointmentDate}</small>
        </div>`).join('');
}

// -------------------------------------------------------------
// ADMIN DASHBOARD (admin.html)
// -------------------------------------------------------------
async function initAdminDashboard() {
    try {
        const { data } = await apiFetch('/api/auth');
        if (!data.authenticated || data.role !== 'ADMIN') {
            window.location.href = data.authenticated ? 'index.html' : 'login.html';
            return;
        }
        document.getElementById('adminNavName').textContent = data.user.name;
    } catch (_) { window.location.href = 'login.html'; return; }

    document.getElementById('adminLogoutBtn')?.addEventListener('click', logoutUser);
    document.getElementById('admUserRoleFilter')?.addEventListener('change', renderAdminUsers);
    document.getElementById('admLecForm')?.addEventListener('submit', saveAdminLecturer);
    document.getElementById('admUserForm')?.addEventListener('submit', saveAdminUser);
    loadAdminOverview();
}

function switchAdminTab(tab) {
    const panels = { lecturers: 'admPanelLecturers', users: 'admPanelUsers', appointments: 'admPanelAppts' };
    const tabs = { lecturers: 'admTabLecturers', users: 'admTabUsers', appointments: 'admTabAppts' };
    Object.keys(panels).forEach(k => {
        document.getElementById(panels[k]).style.display = k === tab ? 'block' : 'none';
        document.getElementById(tabs[k]).classList.toggle('active', k === tab);
    });
}

async function loadAdminOverview() {
    const { ok, data } = await apiFetch('/api/admin');
    if (!ok) { showAlert(document.getElementById('adminAlert'), data.message, 'error'); return; }
    const s = data.stats || {};
    document.getElementById('admTotalLec').textContent = s.totalLecturers ?? 0;
    document.getElementById('admLecBreakdown').textContent = `${s.availableLecturers ?? 0} Available • ${s.busyLecturers ?? 0} Busy • ${s.absentLecturers ?? 0} Absent`;
    document.getElementById('admTotalStu').textContent = s.totalStudents ?? 0;
    document.getElementById('admTotalAppt').textContent = s.totalAppointments ?? 0;
    document.getElementById('admApptBreakdown').textContent = `${s.pendingAppointments ?? 0} Pending • ${s.completedAppointments ?? 0} Completed`;
    document.getElementById('admAvgRating').textContent = `${Number(s.avgRating ?? 0).toFixed(1)} ★`;
    document.getElementById('admFeedbackCount').textContent = `${s.totalFeedback ?? 0} total reviews`;

    adminCache = { lecturers: data.lecturers || [], users: data.users || [], appointments: data.appointments || [] };
    renderAdminLecturers();
    renderAdminUsers();
    renderAdminAppts();
}

function renderAdminLecturers() {
    document.getElementById('admLecturersBody').innerHTML = adminCache.lecturers.map(l => `
        <tr>
            <td><strong>${escapeHtml(l.name)}</strong></td>
            <td>${escapeHtml(l.email)}</td>
            <td>${escapeHtml(l.department)}</td>
            <td>${escapeHtml(l.subject)}</td>
            <td><span class="room-badge">${escapeHtml(l.roomNumber)}</span></td>
            <td><span class="status-badge status-${(l.status || 'available').toLowerCase()}">${l.status}</span></td>
            <td>★ ${Number(l.avgRating || 0).toFixed(1)} (${l.reviewCount || 0})</td>
            <td><div class="table-actions">
                <button class="btn btn-outline btn-sm" onclick="openAdminLecturerModal(${l.id})">Edit</button>
                <button class="btn btn-danger btn-sm" onclick="deleteAdminLecturer(${l.id})">Delete</button>
            </div></td>
        </tr>`).join('');
}

function renderAdminUsers() {
    const role = document.getElementById('admUserRoleFilter')?.value || 'ALL';
    const list = role === 'ALL' ? adminCache.users : adminCache.users.filter(u => u.role === role);
    document.getElementById('admUsersBody').innerHTML = list.map(u => `
        <tr>
            <td><strong>${escapeHtml(u.name)}</strong></td>
            <td>${escapeHtml(u.email)}</td>
            <td><span class="appt-badge appt-${u.role === 'ADMIN' ? 'COMPLETED' : u.role === 'LECTURER' ? 'RESCHEDULED' : 'ACCEPTED'}">${u.role}</span></td>
            <td>${escapeHtml(u.department || '-')}</td>
            <td>${u.isActive ? '✅ Active' : '⛔ Disabled'}</td>
            <td><div class="table-actions">
                <button class="btn btn-outline btn-sm" onclick="openUserModal(${u.id})">Edit</button>
                <button class="btn btn-danger btn-sm" onclick="deleteAdminUser(${u.id})">Delete</button>
            </div></td>
        </tr>`).join('');
}

function renderAdminAppts() {
    document.getElementById('admApptsBody').innerHTML = adminCache.appointments.map(a => `
        <tr>
            <td><strong>${a.appointmentDate}</strong><br><small>${shortTime(a.startTime)} - ${shortTime(a.endTime)}</small></td>
            <td>${escapeHtml(a.studentName)}</td>
            <td>${escapeHtml(a.lecturerName)}</td>
            <td>${escapeHtml(a.reason)}</td>
            <td><span class="appt-badge appt-${a.status}">${a.status}</span></td>
        </tr>`).join('');
}

function openAdminLecturerModal(id = 0) {
    if (document.getElementById('admLecForm')) {
        const l = adminCache.lecturers.find(x => x.id === id);
        document.getElementById('admLecModalTitle').textContent = l ? 'Edit Lecturer' : 'Add Lecturer';
        document.getElementById('admLecId').value = l ? l.id : 0;
        document.getElementById('admLecName').value = l ? l.name : '';
        document.getElementById('admLecEmail').value = l ? l.email : '';
        document.getElementById('admLecDept').value = l ? l.department : '';
        document.getElementById('admLecSubject').value = l ? l.subject : '';
        document.getElementById('admLecRoom').value = l ? l.roomNumber : '';
        document.getElementById('admLecStatus').value = l ? l.status : 'AVAILABLE';
        document.getElementById('admLecPass').value = '';
        document.getElementById('admLecFormAlert').style.display = 'none';
        openModal('admLecModal');
    }
};

function openUserModal(id = 0) {
    const u = adminCache.users.find(x => x.id === id);
    document.getElementById('admUserModalTitle').textContent = u ? 'Edit User' : 'Add User';
    document.getElementById('admUserId').value = u ? u.id : 0;
    document.getElementById('admUserName').value = u ? u.name : '';
    document.getElementById('admUserEmail').value = u ? u.email : '';
    document.getElementById('admUserRole').value = u ? u.role : 'STUDENT';
    document.getElementById('admUserDept').value = u ? (u.department || '') : '';
    document.getElementById('admUserActive').value = u ? (u.isActive ? '1' : '0') : '1';
    document.getElementById('admUserPass').value = '';
    document.getElementById('admUserFormAlert').style.display = 'none';
    openModal('admUserModal');
}

async function saveAdminLecturer(e) {
    e.preventDefault();
    const { ok, data } = await apiFetch('/api/admin', {
        action: 'save_lecturer',
        id: document.getElementById('admLecId').value,
        name: document.getElementById('admLecName').value.trim(),
        email: document.getElementById('admLecEmail').value.trim(),
        department: document.getElementById('admLecDept').value.trim(),
        subject: document.getElementById('admLecSubject').value.trim(),
        room_number: document.getElementById('admLecRoom').value.trim(),
        status: document.getElementById('admLecStatus').value,
        password: document.getElementById('admLecPass').value
    });
    if (ok) { closeModal('admLecModal'); showAlert(document.getElementById('adminAlert'), data.message, 'success'); loadAdminOverview(); }
    else showAlert(document.getElementById('admLecFormAlert'), data.message, 'error');
}

async function deleteAdminLecturer(id) {
    if (!confirm('Delete this lecturer account and all associated timetable/appointments?')) return;
    const { ok, data } = await apiFetch('/api/admin', { action: 'delete_lecturer', id });
    showAlert(document.getElementById('adminAlert'), data.message, ok ? 'success' : 'error');
    loadAdminOverview();
}

async function saveAdminUser(e) {
    e.preventDefault();
    const { ok, data } = await apiFetch('/api/admin', {
        action: 'save_user',
        id: document.getElementById('admUserId').value,
        name: document.getElementById('admUserName').value.trim(),
        email: document.getElementById('admUserEmail').value.trim(),
        role: document.getElementById('admUserRole').value,
        department: document.getElementById('admUserDept').value.trim(),
        is_active: document.getElementById('admUserActive').value,
        password: document.getElementById('admUserPass').value
    });
    if (ok) { closeModal('admUserModal'); showAlert(document.getElementById('adminAlert'), data.message, 'success'); loadAdminOverview(); }
    else showAlert(document.getElementById('admUserFormAlert'), data.message, 'error');
}

async function deleteAdminUser(id) {
    if (!confirm('Delete this user account?')) return;
    const { ok, data } = await apiFetch('/api/admin', { action: 'delete_user', id });
    showAlert(document.getElementById('adminAlert'), data.message, ok ? 'success' : 'error');
    loadAdminOverview();
}

/**
 * Lecturer Availability Management System - Core Frontend Script
 */

// Helper to format timestamps into relative or readable time
function formatTime(timestamp) {
    if (!timestamp) return 'Recently';
    const date = new Date(timestamp);
    if (isNaN(date.getTime())) return timestamp;
    const diffSec = Math.floor((new Date() - date) / 1000);
    if (diffSec < 60) return 'Just now';
    if (diffSec < 3600) return `${Math.floor(diffSec / 60)} min${Math.floor(diffSec / 60) === 1 ? '' : 's'} ago`;
    if (diffSec < 86400) return `${Math.floor(diffSec / 3600)} hr${Math.floor(diffSec / 3600) === 1 ? '' : 's'} ago`;
    return date.toLocaleDateString() + ' ' + date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
}

// -------------------------------------------------------------
// STUDENT AVAILABILITY DASHBOARD (index.html)
// -------------------------------------------------------------
let countdown = 15;
let timerInterval = null;

function initStudentDashboard() {
    const searchInput = document.getElementById('searchInput');
    const deptFilter = document.getElementById('deptFilter');
    const statusFilter = document.getElementById('statusFilter');
    const refreshBtn = document.getElementById('refreshBtn');

    loadDepartments();
    loadLecturers();

    // Debounced search
    let debounceTimer;
    if (searchInput) {
        searchInput.addEventListener('input', () => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => {
                loadLecturers();
            }, 250);
        });
    }

    if (deptFilter) deptFilter.addEventListener('change', loadLecturers);
    if (statusFilter) statusFilter.addEventListener('change', loadLecturers);
    if (refreshBtn) {
        refreshBtn.addEventListener('click', () => {
            countdown = 15;
            loadLecturers();
        });
    }

    // 15-second auto-refresh countdown
    startAutoRefreshTimer();
}

function startAutoRefreshTimer() {
    if (timerInterval) clearInterval(timerInterval);
    countdown = 15;
    const timerDisplay = document.getElementById('countdownVal');
    if (timerDisplay) timerDisplay.innerText = countdown;

    timerInterval = setInterval(() => {
        countdown--;
        if (timerDisplay) timerDisplay.innerText = countdown;
        if (countdown <= 0) {
            countdown = 15;
            loadLecturers(true); // silent refresh
        }
    }, 1000);
}

async function loadDepartments() {
    const deptFilter = document.getElementById('deptFilter');
    if (!deptFilter) return;
    try {
        const res = await fetch('/api/lecturers?action=departments');
        const data = await res.json();
        if (data.success && data.departments) {
            const current = deptFilter.value;
            deptFilter.innerHTML = '<option value="ALL">All Departments</option>';
            data.departments.forEach(dept => {
                const opt = document.createElement('option');
                opt.value = dept;
                opt.textContent = dept;
                if (dept === current) opt.selected = true;
                deptFilter.appendChild(opt);
            });
        }
    } catch (e) {
        console.warn('Could not load departments list:', e);
    }
}

async function loadLecturers(isSilent = false) {
    const grid = document.getElementById('lecturerGrid');
    const alertBox = document.getElementById('dashboardAlert');
    const searchInput = document.getElementById('searchInput');
    const deptFilter = document.getElementById('deptFilter');
    const statusFilter = document.getElementById('statusFilter');

    const search = searchInput ? encodeURIComponent(searchInput.value.trim()) : '';
    const dept = deptFilter ? encodeURIComponent(deptFilter.value) : 'ALL';
    const status = statusFilter ? encodeURIComponent(statusFilter.value) : 'ALL';

    const url = `/api/lecturers?search=${search}&department=${dept}&status=${status}`;

    try {
        const res = await fetch(url);
        const data = await res.json();

        if (!data.success) {
            if (alertBox) {
                alertBox.className = 'alert alert-error';
                alertBox.style.display = 'block';
                alertBox.innerHTML = `<strong>Database Notice:</strong> ${data.message || 'Unable to load lecturers.'}`;
            }
            if (grid) grid.innerHTML = renderEmptyState('No lecturers available or database disconnected.');
            updateStats([], 0, 0, 0);
            return;
        }

        if (alertBox) alertBox.style.display = 'none';
        const list = data.lecturers || [];
        updateStatsFromList(list);
        renderLecturerGrid(list);
    } catch (err) {
        console.error('Fetch error:', err);
        if (alertBox) {
            alertBox.className = 'alert alert-error';
            alertBox.style.display = 'block';
            alertBox.innerHTML = `<strong>Connection Error:</strong> Cannot reach backend service or MySQL database is not connected.`;
        }
        if (grid) grid.innerHTML = renderEmptyState('Failed to connect to the server.');
    }
}

function updateStatsFromList(list) {
    let available = 0, busy = 0, absent = 0;
    list.forEach(l => {
        const st = (l.status || '').toUpperCase();
        if (st === 'AVAILABLE') available++;
        else if (st === 'BUSY') busy++;
        else if (st === 'ABSENT') absent++;
    });
    updateStats(list.length, available, busy, absent);
}

function updateStats(total, available, busy, absent) {
    const elTotal = document.getElementById('statTotal');
    const elAvail = document.getElementById('statAvailable');
    const elBusy = document.getElementById('statBusy');
    const elAbsent = document.getElementById('statAbsent');
    if (elTotal) elTotal.innerText = total;
    if (elAvail) elAvail.innerText = available;
    if (elBusy) elBusy.innerText = busy;
    if (elAbsent) elAbsent.innerText = absent;
}

function renderLecturerGrid(list) {
    const grid = document.getElementById('lecturerGrid');
    if (!grid) return;

    if (!list || list.length === 0) {
        grid.innerHTML = renderEmptyState('No lecturers match your search or filter criteria.');
        return;
    }

    grid.innerHTML = list.map(l => {
        const status = (l.status || 'AVAILABLE').toUpperCase();
        const badgeClass = status === 'AVAILABLE' ? 'status-available' : status === 'BUSY' ? 'status-busy' : 'status-absent';
        const timeFormatted = formatTime(l.updatedAt);

        return `
        <div class="lecturer-card">
            <div>
                <div class="card-top">
                    <div>
                        <h3 class="lecturer-name">${escapeHtml(l.name)}</h3>
                        <div class="lecturer-dept">${escapeHtml(l.department)}</div>
                    </div>
                    <span class="status-badge ${badgeClass}">
                        <span class="status-dot"></span>
                        ${status}
                    </span>
                </div>
                
                <div class="details-list">
                    <div class="detail-item">
                        <span class="detail-label">Subject:</span>
                        <span class="detail-val">${escapeHtml(l.subject)}</span>
                    </div>
                    <div class="detail-item">
                        <span class="detail-label">Room:</span>
                        <span class="room-badge">${escapeHtml(l.roomNumber || 'TBD')}</span>
                    </div>
                </div>

                ${l.message ? `<div class="card-message">"${escapeHtml(l.message)}"</div>` : ''}
            </div>

            <div class="card-footer">
                <span>Last updated: <strong>${timeFormatted}</strong></span>
                <span style="color: #94a3b8; font-size: 0.7rem;">ID: #${l.id}</span>
            </div>
        </div>
        `;
    }).join('');
}

function renderEmptyState(message) {
    return `
    <div class="empty-state">
        <h3>No Lecturers Found</h3>
        <p>${escapeHtml(message)}</p>
    </div>
    `;
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

// -------------------------------------------------------------
// LECTURER LOGIN (login.html)
// -------------------------------------------------------------
function initLoginPage() {
    const form = document.getElementById('loginForm');
    const alertBox = document.getElementById('loginAlert');
    const submitBtn = document.getElementById('loginSubmitBtn');

    if (!form) return;

    form.addEventListener('submit', async (e) => {
        e.preventDefault();
        const email = document.getElementById('email').value.trim();
        const password = document.getElementById('password').value;

        if (!email || !password) {
            showAlert(alertBox, 'Please enter both email and password.', 'error');
            return;
        }

        if (submitBtn) {
            submitBtn.disabled = true;
            submitBtn.innerText = 'Signing In...';
        }

        try {
            const res = await fetch('/api/auth', {
                method: 'POST',
                headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                body: `action=login&email=${encodeURIComponent(email)}&password=${encodeURIComponent(password)}`
            });
            const data = await res.json();

            if (data.success) {
                showAlert(alertBox, 'Login successful! Redirecting...', 'success');
                setTimeout(() => {
                    window.location.href = 'dashboard.html';
                }, 400);
            } else {
                showAlert(alertBox, data.message || 'Invalid credentials.', 'error');
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.innerText = 'Sign In';
                }
            }
        } catch (err) {
            showAlert(alertBox, 'Server error. Please verify the Java server is running.', 'error');
            if (submitBtn) {
                submitBtn.disabled = false;
                submitBtn.innerText = 'Sign In';
            }
        }
    });
}

// -------------------------------------------------------------
// LECTURER DASHBOARD (dashboard.html)
// -------------------------------------------------------------
let currentLecturer = null;

async function initLecturerDashboard() {
    const alertBox = document.getElementById('portalAlert');
    const updateForm = document.getElementById('statusUpdateForm');
    const logoutBtn = document.getElementById('logoutBtn');

    // Verify session
    try {
        const res = await fetch('/api/auth');
        const data = await res.json();
        if (!data.authenticated || !data.lecturer) {
            window.location.href = 'login.html';
            return;
        }
        currentLecturer = data.lecturer;
        populateLecturerPortal(currentLecturer);
    } catch (e) {
        window.location.href = 'login.html';
        return;
    }

    // Radio buttons toggle styling
    const labels = document.querySelectorAll('.status-radio-label');
    labels.forEach(lbl => {
        lbl.addEventListener('click', () => {
            labels.forEach(l => l.classList.remove('active'));
            lbl.classList.add('active');
            const radio = lbl.querySelector('input[type="radio"]');
            if (radio) radio.checked = true;
            updatePreviewCard();
        });
    });

    // Inputs live-update preview
    const msgInput = document.getElementById('statusMessage');
    const roomInput = document.getElementById('roomNumber');
    if (msgInput) msgInput.addEventListener('input', updatePreviewCard);
    if (roomInput) roomInput.addEventListener('input', updatePreviewCard);

    // Form submit
    if (updateForm) {
        updateForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const checkedRadio = document.querySelector('input[name="status"]:checked');
            const status = checkedRadio ? checkedRadio.value : 'AVAILABLE';
            const message = msgInput ? msgInput.value.trim() : '';
            const roomNumber = roomInput ? roomInput.value.trim() : '';

            try {
                const res = await fetch('/api/lecturers', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                    body: `status=${encodeURIComponent(status)}&message=${encodeURIComponent(message)}&room_number=${encodeURIComponent(roomNumber)}`
                });
                const data = await res.json();
                if (data.success && data.lecturer) {
                    currentLecturer = data.lecturer;
                    populateLecturerPortal(currentLecturer);
                    showAlert(alertBox, 'Your availability status has been updated successfully!', 'success');
                } else {
                    showAlert(alertBox, data.message || 'Failed to update status.', 'error');
                }
            } catch (err) {
                showAlert(alertBox, 'Connection error while updating status.', 'error');
            }
        });
    }

    // Logout
    if (logoutBtn) {
        logoutBtn.addEventListener('click', async (e) => {
            e.preventDefault();
            try {
                await fetch('/api/auth', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                    body: 'action=logout'
                });
            } catch (ignored) {}
            window.location.href = 'index.html';
        });
    }
}

function populateLecturerPortal(l) {
    const nameEl = document.getElementById('navLecturerName');
    const deptEl = document.getElementById('navLecturerDept');
    const profileName = document.getElementById('profileName');
    const profileEmail = document.getElementById('profileEmail');
    const profileDept = document.getElementById('profileDept');
    const profileSubject = document.getElementById('profileSubject');
    const roomInput = document.getElementById('roomNumber');
    const msgInput = document.getElementById('statusMessage');

    if (nameEl) nameEl.innerText = l.name;
    if (deptEl) deptEl.innerText = l.department;
    if (profileName) profileName.innerText = l.name;
    if (profileEmail) profileEmail.innerText = l.email;
    if (profileDept) profileDept.innerText = l.department;
    if (profileSubject) profileSubject.innerText = l.subject;
    if (roomInput) roomInput.value = l.roomNumber || '';
    if (msgInput) msgInput.value = l.message || '';

    // Check status radio
    const st = (l.status || 'AVAILABLE').toUpperCase();
    const radio = document.querySelector(`input[name="status"][value="${st}"]`);
    if (radio) {
        radio.checked = true;
        const labels = document.querySelectorAll('.status-radio-label');
        labels.forEach(lbl => lbl.classList.remove('active'));
        const parentLabel = radio.closest('.status-radio-label');
        if (parentLabel) parentLabel.classList.add('active');
    }

    updatePreviewCard();
}

function updatePreviewCard() {
    if (!currentLecturer) return;
    const checkedRadio = document.querySelector('input[name="status"]:checked');
    const status = checkedRadio ? checkedRadio.value : (currentLecturer.status || 'AVAILABLE');
    const room = document.getElementById('roomNumber') ? document.getElementById('roomNumber').value.trim() : currentLecturer.roomNumber;
    const msg = document.getElementById('statusMessage') ? document.getElementById('statusMessage').value.trim() : currentLecturer.message;

    const previewContainer = document.getElementById('previewCardContainer');
    if (!previewContainer) return;

    const badgeClass = status === 'AVAILABLE' ? 'status-available' : status === 'BUSY' ? 'status-busy' : 'status-absent';

    previewContainer.innerHTML = `
    <div class="lecturer-card" style="margin: 0; box-shadow: none;">
        <div>
            <div class="card-top">
                <div>
                    <h3 class="lecturer-name">${escapeHtml(currentLecturer.name)}</h3>
                    <div class="lecturer-dept">${escapeHtml(currentLecturer.department)}</div>
                </div>
                <span class="status-badge ${badgeClass}">
                    <span class="status-dot"></span>
                    ${status}
                </span>
            </div>
            
            <div class="details-list">
                <div class="detail-item">
                    <span class="detail-label">Subject:</span>
                    <span class="detail-val">${escapeHtml(currentLecturer.subject)}</span>
                </div>
                <div class="detail-item">
                    <span class="detail-label">Room:</span>
                    <span class="room-badge">${escapeHtml(room || 'TBD')}</span>
                </div>
            </div>

            ${msg ? `<div class="card-message">"${escapeHtml(msg)}"</div>` : ''}
        </div>

        <div class="card-footer">
            <span>Last updated: <strong>Just now</strong></span>
            <span style="color: #94a3b8; font-size: 0.7rem;">Student View Preview</span>
        </div>
    </div>
    `;
}

function showAlert(el, msg, type) {
    if (!el) return;
    el.className = `alert alert-${type}`;
    el.style.display = 'block';
    el.innerHTML = escapeHtml(msg);
}

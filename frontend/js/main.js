// Point frontend API calls to the backend server. When running the backend locally
// (the jar started on port 8081 by default in dev profile), leave this as
// 'http://localhost:8081'. Change if your backend runs on a different host/port.
const API_BASE = 'http://localhost:8081';
const STORAGE_KEYS = { authToken: 'lf_jwt', profile: 'lf_profile' };

function setToken(token){ localStorage.setItem(STORAGE_KEYS.authToken, token) }
function getToken(){ return localStorage.getItem(STORAGE_KEYS.authToken) }
function clearAuth(){ localStorage.removeItem(STORAGE_KEYS.authToken); localStorage.removeItem(STORAGE_KEYS.profile); }

// Check if user is authenticated
function isAuthenticated() {
  return !!getToken();
}

// Redirect to login if not authenticated
function requireAuth() {
  if (!isAuthenticated()) {
    clearAuth();
    window.location.href = './index.html';
    return false;
  }
  return true;
}

async function api(path, options={}){
  console.log(`Making API call: ${path}`, options);
  const headers = options.headers || {};
  if (!(options.body instanceof FormData)) headers['Content-Type'] = headers['Content-Type'] || 'application/json';
  const token = getToken();
  if (token) headers['Authorization'] = `Bearer ${token}`;
  console.log('Request headers:', headers);
  console.log('Request body:', options.body);
  
  // Do not send credentials by default; backend uses JWT in Authorization header.
  const res = await fetch(`${API_BASE}${path}`, { ...options, headers });
  console.log(`Response status: ${res.status}`);

  // normalize response body
  const ct = res.headers.get('content-type') || '';
  let body = null;
  if (ct.includes('application/json')) {
    try { body = await res.json(); } catch { body = null; }
  } else {
    try { body = await res.text(); } catch { body = null; }
  }
  
  console.log('Response body:', body);

  if (res.status === 401) {
    console.log('401 Unauthorized - clearing auth and redirecting to login');
    clearAuth();
    // redirect to login page
    window.location.href = './index.html';
    const err = new Error('Unauthorized'); err.status = 401; err.body = body; throw err;
  }

  // Handle 500 errors that might be caused by invalid user references
  if (res.status === 500 && body?.message === 'Server error') {
    console.log('500 Server error - might be invalid user token, clearing auth');
    clearAuth();
    window.location.href = './index.html';
    const err = new Error('Session expired. Please login again.'); err.status = 500; err.body = body; throw err;
  }

  if (!res.ok) {
    const message = (body && (body.message || body.error)) || res.statusText || `HTTP ${res.status}`;
    const err = new Error(message);
    err.status = res.status;
    err.body = body;
    throw err;
  }

  return body;
}

function getCachedProfile(){ try { return JSON.parse(localStorage.getItem(STORAGE_KEYS.profile)||'null') } catch { return null }
}
function setCachedProfile(p){ localStorage.setItem(STORAGE_KEYS.profile, JSON.stringify(p)) }

function initNav(){
  const prof = getCachedProfile();
  const nameEls = document.querySelectorAll('[data-user-name]');
  
  // Only show user name if we have valid profile data and user is authenticated
  if (prof && isAuthenticated()) {
    nameEls.forEach(el => el.textContent = prof?.name || prof?.email || 'Student');
  } else {
    // If no valid profile or not authenticated, redirect to login
    clearAuth();
    window.location.href = './index.html';
    return;
  }
  
  const logoutBtn = document.querySelector('[data-action="logout"]');
  if (logoutBtn) logoutBtn.addEventListener('click', () => { clearAuth(); window.location.href = './index.html'; });
  document.querySelectorAll('.nav-links a').forEach(a => { if (location.pathname.endsWith(a.getAttribute('href'))) a.classList.add('active'); });
}

async function ensureProfile(){
  if (!requireAuth()) return null;
  let prof = getCachedProfile();
  if (!prof) { 
    try {
      prof = await api('/api/auth/profile'); 
      setCachedProfile(prof); 
    } catch (error) {
      console.error('Failed to get profile:', error);
      // If profile fetch fails, clear auth and redirect
      clearAuth();
      window.location.href = './index.html';
      return null;
    }
  }
  return prof;
}

// Auth
async function handleLoginSubmit(e){
  e.preventDefault();
  const f = e.currentTarget;
  const email = f.email.value.trim();
  const password = f.password.value;
  const errEl = f.querySelector('[data-error]');
  errEl.textContent='';
  if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email)) { errEl.textContent='Please enter a valid email.'; return; }
  if (password.length < 6) { errEl.textContent='Password must be at least 6 characters.'; return; }
  try {
    // attempt register if first time, ignore error
    await api('/api/auth/signup', { method:'POST', body: JSON.stringify({ fullName: email.split('@')[0], email, password }) });
  } catch {}

  try {
    const data = await api('/api/auth/login', { method:'POST', body: JSON.stringify({ email, password }) });
    if (data?.token){ setToken(data.token); await ensureProfile(); window.location.href = './home.html'; }
  } catch (err) {
    console.error('Login failed', err);
    errEl.textContent = err?.body?.message || err?.message || 'Login failed. Please try again.';
  }
}

// Home summary
async function initHome(){ 
  if (!requireAuth()) return;
  await ensureProfile(); 
  initNav();
  
  // Load summary data
  const lost = await api('/api/lost');
  const found = await api('/api/found');
  const lEl = document.querySelector('[data-summary-lost]');
  const fEl = document.querySelector('[data-summary-found]');
  if (lEl) lEl.textContent = String(lost?.length || 0);
  if (fEl) fEl.textContent = String(found?.length || 0);
  
  // Load and display lost items with user details
  await loadLostItemsForHome();
}

async function loadLostItemsForHome() {
  try {
    const lostItemsWithUsers = await api('/api/lost/with-users');
    const listEl = document.querySelector('[data-lost-items-list]');
    if (!listEl) return;
    
    if (!lostItemsWithUsers || lostItemsWithUsers.length === 0) {
      listEl.innerHTML = '<div class="help" style="grid-column: 1/-1; text-align: center; padding: 40px;">No lost items reported yet</div>';
      return;
    }
    
    // Use the same renderItems function that shows images and buttons
    renderItems(listEl, lostItemsWithUsers, 'lost', true);
  } catch (error) {
    console.error('Error loading lost items:', error);
    const listEl = document.querySelector('[data-lost-items-list]');
    if (listEl) {
      listEl.innerHTML = '<div class="help" style="grid-column: 1/-1; text-align: center; padding: 40px;">Error loading lost items</div>';
    }
  }
}

async function showItemDetails(itemId, itemType) {
  try {
    const endpoint = itemType === 'lost' ? `/api/lost/${itemId}/details` : `/api/found/${itemId}/details`;
    const item = await api(endpoint);
    
    // Populate modal with item details
    document.getElementById('modal-item-title').textContent = `${itemType === 'lost' ? 'Lost' : 'Found'} Item Details`;
    document.getElementById('modal-item-name').textContent = item.itemName || item.itemType || 'Unknown Item';
    document.getElementById('modal-item-category').textContent = item.category || 'Unknown';
    document.getElementById('modal-item-location').textContent = item.location || 'Unknown';
    document.getElementById('modal-item-date').textContent = item.dateLost || item.dateFound || 'Unknown';
    document.getElementById('modal-user-name').textContent = item.userName || 'Unknown';
    
    const emailEl = document.getElementById('modal-user-email');
    if (item.userEmail) {
      emailEl.textContent = item.userEmail;
      emailEl.href = `mailto:${item.userEmail}?subject=Found your ${itemType} item: ${item.itemName || item.itemType}`;
    } else {
      emailEl.textContent = 'Not available';
      emailEl.href = '#';
    }
    
    // Set photo - show image if available, otherwise show initials
    const photoEl = document.getElementById('modal-item-photo');
    if (item.photoUrl) {
      photoEl.innerHTML = `<img src="${item.photoUrl}" alt="${item.itemName || item.itemType}" style="width: 100%; height: 100%; object-fit: cover; border-radius: 50%;" />`;
    } else {
      const initials = (item.itemName || item.itemType || '?')[0].toUpperCase();
      photoEl.innerHTML = initials;
    }
    
    // Show modal
    const modal = document.getElementById('item-detail-modal');
    modal.style.display = 'flex';
    
  } catch (error) {
    console.error('Error loading item details:', error);
    alert('Error loading item details: ' + (error.message || 'Unknown error'));
  }
}

// Initialize modal close functionality
function initModal() {
  const modal = document.getElementById('item-detail-modal');
  const closeBtn = modal.querySelector('.modal-close');
  
  // Close modal when clicking the X button
  closeBtn.addEventListener('click', () => {
    modal.style.display = 'none';
  });
  
  // Close modal when clicking outside the modal content
  modal.addEventListener('click', (e) => {
    if (e.target === modal) {
      modal.style.display = 'none';
    }
  });
  
  // Close modal with Escape key
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && modal.style.display === 'flex') {
      modal.style.display = 'none';
    }
  });
}

// Render helpers
function renderItems(listEl, items, kind, clickable = false){
  listEl.innerHTML = (items||[]).map(it => {
    const title = kind==='lost' ? it.itemName : it.itemType;
    const sub = `${it.location} · ${kind==='lost'?it.dateLost:it.dateFound} · ${it.category}`;
    const initials = title ? title[0].toUpperCase() : '?';
    const clickableClass = clickable ? 'clickable' : '';
    const dataAttrs = clickable ? `data-item-id="${it.id}" data-item-type="${kind}"` : '';
    
    // Image display logic
    const imageHtml = it.photoUrl ? 
      `<div class="item-photo item-photo-image"><img src="${it.photoUrl}" alt="${title}" /></div>` :
      `<div class="item-photo">${initials}</div>`;
    
    // Action buttons - always show for testing
    const actionButtons = kind === 'lost' ? 
      `<button class="btn btn-success btn-sm action-btn" onclick="markAsFound(${it.id})" title="I found this item!">Found it!</button>` :
      `<button class="btn btn-primary btn-sm action-btn" onclick="requestItem(${it.id})" title="This is my item!">Claim</button>`;
    
    return `<div class="card pad item-card ${clickableClass} fade-in" ${dataAttrs}>
      ${imageHtml}
      <div class="item-meta">
        <div class="item-title">${title}</div>
        <div class="item-sub">${sub}</div>
        <div class="item-actions">${actionButtons}</div>
      </div>
    </div>`;
  }).join('');
  
  // Add click event listeners if clickable
  if (clickable) {
    const itemCards = listEl.querySelectorAll('.item-card.clickable');
    itemCards.forEach(card => {
      card.addEventListener('click', (e) => {
        // Don't trigger modal if clicking on action buttons
        if (e.target.classList.contains('action-btn')) {
          e.stopPropagation();
          return;
        }
        const itemId = card.getAttribute('data-item-id');
        const itemType = card.getAttribute('data-item-type');
        showItemDetails(itemId, itemType);
      });
    });
  }
}

function applyFilters(items, q, cat){ q=(q||'').toLowerCase(); return (items||[]).filter(it=>{ const t=(it.itemName||it.itemType||'').toLowerCase(); const mq=!q||t.includes(q); const mc=!cat||cat==='All'||it.category===cat; return mq&&mc; }); }

// Lost page
async function initLost(){ 
  if (!requireAuth()) return;
  await ensureProfile(); 
  initNav();
  const listEl = document.querySelector('[data-list]'); 
  const searchEl = document.querySelector('[data-search]'); 
  const catEl = document.querySelector('[data-category]');
  let all = await api('/api/lost');
  function update(){ renderItems(listEl, applyFilters(all, searchEl.value, catEl.value), 'lost', true); }
  searchEl.addEventListener('input', update); 
  catEl.addEventListener('change', update); 
  update();
  
  const form = document.querySelector('[data-form-lost]');
  if (!form) {
    console.error('Lost form not found!');
    return;
  }
  
  console.log('Lost form found, attaching event listener');
  form.addEventListener('submit', async (e) => { 
    console.log('Lost form submitted');
    e.preventDefault(); 
    try {
      const fd = new FormData(form);
      console.log('FormData entries:');
      for (let [key, value] of fd.entries()) {
        console.log(`${key}: ${value}`);
      }
      
      const body = { 
        itemName: fd.get('name'), 
        location: fd.get('location'), 
        dateLost: fd.get('date'), 
        category: fd.get('category'), 
        photoUrl: fd.get('photoUrl') || '' 
      };
      
      console.log('Submitting lost item:', body);
      
      // Validate required fields
      if (!body.itemName || !body.location || !body.dateLost || !body.category) {
        alert('Please fill in all required fields');
        return;
      }
      
      const result = await api('/api/lost', { method: 'POST', body: JSON.stringify(body) });
      console.log('Lost item submitted successfully:', result);
      
      all = await api('/api/lost'); 
      form.reset(); 
      update(); 
      alert('Lost item reported successfully!');
    } catch (error) {
      console.error('Error submitting lost item:', error);
      alert('Failed to submit lost item: ' + (error.message || 'Unknown error'));
    }
  });
}

// Found page
async function initFound(){ 
  if (!requireAuth()) return;
  await ensureProfile(); 
  initNav();
  const listEl = document.querySelector('[data-list]'); 
  const searchEl = document.querySelector('[data-search]'); 
  const catEl = document.querySelector('[data-category]');
  let all = await api('/api/found');
  function update(){ renderItems(listEl, applyFilters(all, searchEl.value, catEl.value), 'found', true); }
  searchEl.addEventListener('input', update); 
  catEl.addEventListener('change', update); 
  update();
  
  const form = document.querySelector('[data-form-found]');
  form.addEventListener('submit', async (e) => { 
    e.preventDefault(); 
    try {
      const fd = new FormData(form);
      const body = { 
        itemType: fd.get('type'), 
        location: fd.get('location'), 
        dateFound: fd.get('date'), 
        category: fd.get('category'), 
        photoUrl: fd.get('photoUrl') || '' 
      };
      
      console.log('Submitting found item:', body);
      const result = await api('/api/found', { method: 'POST', body: JSON.stringify(body) });
      console.log('Found item submitted successfully:', result);
      
      all = await api('/api/found'); 
      form.reset(); 
      update(); 
      alert('Found item reported successfully!');
    } catch (error) {
      console.error('Error submitting found item:', error);
      alert('Failed to submit found item: ' + (error.message || 'Unknown error'));
    }
  });
}

// Dashboard
async function initDashboard(){ 
  if (!requireAuth()) return;
  await ensureProfile(); 
  initNav();
  
  const lostTbody = document.querySelector('[data-tbody-lost]');
  const foundTbody = document.querySelector('[data-tbody-found]');
  
  async function loadAndRender() {
    try {
      const data = await api('/api/dashboard');
      lostTbody.innerHTML = (data.lost||[]).map(it=>`<tr><td>${it.itemName}</td><td>${it.location}</td><td>${it.dateLost}</td><td><span class="status open">open</span></td><td class="table-actions"><button class="btn ghost" data-del-lost="${it.id}">Delete</button></td></tr>`).join('');
      foundTbody.innerHTML = (data.found||[]).map(it=>`<tr><td>${it.itemType}</td><td>${it.location}</td><td>${it.dateFound}</td><td><span class="status open">open</span></td><td class="table-actions"><button class="btn ghost" data-del-found="${it.id}">Delete</button></td></tr>`).join('');
    } catch (error) {
      console.error('Error loading dashboard data:', error);
    }
  }

  await loadAndRender();

  document.addEventListener('click', async (e)=>{
    const t=e.target; 
    if(!(t instanceof HTMLElement)) return; 
    
    const dl=t.getAttribute('data-del-lost'); 
    if (dl) {
      if (confirm('Are you sure you want to delete this lost item report?')) {
        try {
          await api(`/api/lost/${dl}`, { method: 'DELETE' });
          await loadAndRender(); // Re-render after delete
        } catch (error) {
          console.error('Error deleting lost item:', error);
          alert('Failed to delete item: ' + (error.message || 'Unknown error'));
        }
      }
    }

    const df=t.getAttribute('data-del-found');
    if (df) {
      if (confirm('Are you sure you want to delete this found item report?')) {
        try {
          await api(`/api/found/${df}`, { method: 'DELETE' });
          await loadAndRender(); // Re-render after delete
        } catch (error) {
          console.error('Error deleting found item:', error);
          alert('Failed to delete item: ' + (error.message || 'Unknown error'));
        }
      }
    }
  });
}

// Profile
async function initProfile(){ 
  if (!requireAuth()) return;
  const prof = await ensureProfile(); 
  initNav();
  const form = document.querySelector('[data-form-profile]');
  form.name.value = prof.name || ''; form.email.value = prof.email || '';
  form.addEventListener('submit', async (e)=>{ e.preventDefault(); alert('Profile saved (implement PUT /api/profile if needed).'); });
}

// Handle signup form submission
async function handleSignupSubmit(e) {
  e.preventDefault();
  const f = e.currentTarget;
  const fullName = f.fullName.value.trim();
  const email = f.email.value.trim();
  const password = f.password.value;
  const confirmPassword = f.confirmPassword.value;
  const errEl = f.querySelector('[data-error]');
  
  errEl.textContent = '';
  
  // Validation
  if (!fullName) { errEl.textContent = 'Please enter your full name.'; return; }
  if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email)) { errEl.textContent = 'Please enter a valid email.'; return; }
  if (password.length < 6) { errEl.textContent = 'Password must be at least 6 characters.'; return; }
  if (password !== confirmPassword) { errEl.textContent = 'Passwords do not match.'; return; }

  try {
    // First sign up
    await api('/api/auth/signup', {
      method: 'POST',
      body: JSON.stringify({ fullName, email, password })
    });

    // Then login to get the token
    const data = await api('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password })
    });

    if (data?.token) {
      setToken(data.token);
      await ensureProfile();
      window.location.href = './home.html';
    }
  } catch (err) {
    console.error('Signup failed', err);
    errEl.textContent = err?.body?.message || err?.message || 'Signup failed. Please try again.';
  }
}

document.addEventListener('DOMContentLoaded', async ()=>{
  const page = document.body.getAttribute('data-page');
  
  // Initialize modal functionality for all pages
  if (document.getElementById('item-detail-modal')) {
    initModal();
  }
  
  // Handle auth pages (login/signup)
  if (page === 'auth') { 
    // If already authenticated, redirect to home
    if (isAuthenticated()) {
      window.location.href = './home.html';
      return;
    }
    
    const loginForm = document.querySelector('[data-form-login]'); 
    const signupForm = document.querySelector('[data-form-signup]');
    
    if (loginForm) {
      loginForm.addEventListener('submit', handleLoginSubmit);
      const toggle = document.querySelector('[data-toggle-auth]');
      toggle?.addEventListener('click', () => { window.location.href = './signup.html' });
    }
    
    if (signupForm) {
      signupForm.addEventListener('submit', handleSignupSubmit);
      const toggle = document.querySelector('[data-toggle-auth]');
      toggle?.addEventListener('click', () => { window.location.href = './index.html' });
    }
  }
  
  // Handle protected pages - require authentication
  if (page==='home') initHome();
  if (page==='lost') initLost();
  if (page==='found') initFound();
  if (page==='dashboard') initDashboard();
  if (page==='notifications') initNotifications();
  if (page==='profile') initProfile();
});

// Action button functions
async function markAsFound(lostItemId) {
  if (!confirm('Are you sure you have found this item? The owner will be notified.')) {
    return;
  }
  
  try {
    await api(`/api/lost/${lostItemId}/found`, { method: 'POST' });
    alert('Success! The owner has been notified that you found their item.');
    // Refresh the current page
    location.reload();
  } catch (error) {
    console.error('Error marking item as found:', error);
    alert('Error: ' + (error.message || 'Could not mark item as found'));
  }
}

async function requestItem(foundItemId) {
  if (!confirm('Are you sure this is your item? The finder will be notified of your request.')) {
    return;
  }
  
  try {
    await api(`/api/found/${foundItemId}/request`, { method: 'POST' });
    alert('Success! Your request has been sent to the finder.');
    // Refresh the current page
    location.reload();
  } catch (error) {
    console.error('Error requesting item:', error);
    alert('Error: ' + (error.message || 'Could not send request'));
  }
}

// Notifications page
async function initNotifications() {
  if (!requireAuth()) return;
  await ensureProfile();
  initNav();
  
  await loadNotifications();
  initNotificationModal();
}

async function loadNotifications() {
  try {
    // Load lost item notifications (people who found your items)
    const lostNotifications = await api('/api/notifications/lost');
    renderNotifications(document.querySelector('[data-lost-notifications-list]'), lostNotifications, 'lost');
    
    // Load found item notifications (people claiming your found items)
    const foundNotifications = await api('/api/notifications/found');
    renderNotifications(document.querySelector('[data-found-notifications-list]'), foundNotifications, 'found');
    
    // Load all matches for history
    const allMatches = await api('/api/notifications/all');
    renderNotifications(document.querySelector('[data-all-matches-list]'), allMatches, 'all');
    
  } catch (error) {
    console.error('Error loading notifications:', error);
  }
}

function renderNotifications(container, notifications, type) {
  if (!container) return;
  
  if (!notifications || notifications.length === 0) {
    const emptyMessage = type === 'lost' ? 'No one has reported finding your lost items yet.' :
                        type === 'found' ? 'No one has claimed your found items yet.' :
                        'No match history available.';
    container.innerHTML = `<div class="help">${emptyMessage}</div>`;
    return;
  }
  
  container.innerHTML = notifications.map(notification => {
    const statusClass = notification.status === 'RESOLVED' ? 'status closed' : 
                       notification.status === 'PENDING' ? 'status pending' : 'status open';
    
    const actionButton = notification.status === 'PENDING' ? 
      `<button class="btn btn-sm" onclick="showNotificationModal(${notification.matchId}, '${notification.itemName}', '${notification.otherUserName}', '${notification.otherUserEmail}')">
        Review
      </button>` : '';
    
    const imageHtml = notification.photoUrl ? 
      `<div class="item-photo item-photo-image"><img src="${notification.photoUrl}" alt="${notification.itemName}" /></div>` :
      `<div class="item-photo">${(notification.itemName || '?')[0].toUpperCase()}</div>`;
    
    return `
      <div class="card pad item-card" style="margin-bottom: 12px;">
        ${imageHtml}
        <div class="item-meta">
          <div class="item-title">${notification.itemName}</div>
          <div class="item-sub">${notification.location} · ${notification.date} · ${notification.category}</div>
          <div class="help">${notification.message}</div>
          <div style="margin-top: 8px; display: flex; align-items: center; gap: 12px;">
            <span class="${statusClass}">${notification.status}</span>
            <span class="help">Contact: ${notification.otherUserName} (${notification.otherUserEmail})</span>
            ${actionButton}
          </div>
        </div>
      </div>
    `;
  }).join('');
}

function showNotificationModal(matchId, itemName, userName, userEmail) {
  const modal = document.getElementById('notification-modal');
  const details = document.getElementById('notification-details');
  
  details.innerHTML = `
    <p><strong>Item:</strong> ${itemName}</p>
    <p><strong>Contact:</strong> ${userName}</p>
    <p><strong>Email:</strong> <a href="mailto:${userEmail}">${userEmail}</a></p>
    <p>Would you like to confirm this match or reject it?</p>
  `;
  
  // Set up action buttons
  document.getElementById('confirm-match-btn').onclick = () => confirmMatch(matchId);
  document.getElementById('reject-match-btn').onclick = () => rejectMatch(matchId);
  
  modal.style.display = 'flex';
}

async function confirmMatch(matchId) {
  try {
    await api(`/api/notifications/${matchId}/confirm`, 'POST');
    alert('Match confirmed! The item has been marked as resolved.');
    document.getElementById('notification-modal').style.display = 'none';
    await loadNotifications(); // Refresh the notifications
  } catch (error) {
    console.error('Error confirming match:', error);
    alert('Error: ' + (error.message || 'Could not confirm match'));
  }
}

async function rejectMatch(matchId) {
  if (!confirm('Are you sure you want to reject this match? This action cannot be undone.')) {
    return;
  }
  
  try {
    await api(`/api/notifications/${matchId}/reject`, 'POST');
    alert('Match rejected.');
    document.getElementById('notification-modal').style.display = 'none';
    await loadNotifications(); // Refresh the notifications
  } catch (error) {
    console.error('Error rejecting match:', error);
    alert('Error: ' + (error.message || 'Could not reject match'));
  }
}

function initNotificationModal() {
  const modal = document.getElementById('notification-modal');
  const closeBtns = modal.querySelectorAll('.modal-close');
  
  closeBtns.forEach(btn => {
    btn.addEventListener('click', () => {
      modal.style.display = 'none';
    });
  });
  
  // Close when clicking outside
  modal.addEventListener('click', (e) => {
    if (e.target === modal) {
      modal.style.display = 'none';
    }
  });
  
  // Close with Escape key
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && modal.style.display === 'flex') {
      modal.style.display = 'none';
    }
  });
}







export interface Session {
  id: string;
  username: string;
  role: string;
  token: string;
  expiresAt: string;
}

let expiryTimer: number | undefined;

export function clearSession() {
  window.clearTimeout(expiryTimer);
  for (const key of ['token', 'userId', 'userRole', 'username', 'expiresAt']) {
    localStorage.removeItem(key);
  }
}

export function currentToken() {
  const token = localStorage.getItem('token');
  const expires = Date.parse(localStorage.getItem('expiresAt') ?? '');
  if (token && expires > Date.now()) return token;
  clearSession();
  return null;
}

function scheduleExpiry() {
  window.clearTimeout(expiryTimer);
  if (!currentToken()) return;
  const remaining = Date.parse(localStorage.getItem('expiresAt')!) - Date.now();
  expiryTimer = window.setTimeout(() => {
    if (currentToken()) scheduleExpiry();
    else window.location.reload();
  }, Math.min(remaining + 10, 2147483647));
}

export function saveSession(session: Session) {
  clearSession();
  localStorage.setItem('userId', session.id);
  localStorage.setItem('username', session.username);
  localStorage.setItem('userRole', session.role);
  localStorage.setItem('expiresAt', session.expiresAt);
  localStorage.setItem('token', session.token);
  scheduleExpiry();
}

window.addEventListener('storage', event => {
  if (event.key === 'token') window.location.reload();
});
scheduleExpiry();

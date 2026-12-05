const TOKEN_KEY = 'token';
const USER_NAME_KEY = 'userName';

export function getToken() {
  return localStorage.getItem(TOKEN_KEY);
}

export function getUserName() {
  return localStorage.getItem(USER_NAME_KEY);
}

export function setAuthSession({ token, userName }) {
  if (token) {
    localStorage.setItem(TOKEN_KEY, token);
  }
  if (userName) {
    localStorage.setItem(USER_NAME_KEY, userName);
  }
}

export function clearAuthSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_NAME_KEY);
}

/**
 * Checks whether a JWT exists and its exp claim (if present) has not elapsed.
 * Signature verification is enforced by the backend on every protected request.
 */
export function isTokenValid() {
  const token = getToken();
  if (!token) {
    return false;
  }

  const parts = token.split('.');
  if (parts.length !== 3) {
    clearAuthSession();
    return false;
  }

  try {
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
    const payload = JSON.parse(atob(padded));

    if (typeof payload.exp === 'number' && payload.exp * 1000 <= Date.now()) {
      clearAuthSession();
      return false;
    }

    return true;
  } catch {
    clearAuthSession();
    return false;
  }
}

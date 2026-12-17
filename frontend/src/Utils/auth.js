const TOKEN_KEY = 'token';
const USER_NAME_KEY = 'userName';
const AUTH_PROFILE_KEY = 'auth-profile';

export function getToken() {
  try {
    return localStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

export function getUserName() {
  try {
    return localStorage.getItem(USER_NAME_KEY);
  } catch {
    return null;
  }
}

export function setAuthSession({ token, userName }) {
  if (!token) {
    return false;
  }

  try {
    localStorage.setItem(TOKEN_KEY, token);
    if (userName) {
      localStorage.setItem(USER_NAME_KEY, userName);
    } else {
      localStorage.removeItem(USER_NAME_KEY);
    }
    return true;
  } catch {
    clearAuthSession();
    return false;
  }
}

export function clearAuthSession() {
  try {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_NAME_KEY);
    localStorage.removeItem(AUTH_PROFILE_KEY);
    return true;
  } catch {
    return false;
  }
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

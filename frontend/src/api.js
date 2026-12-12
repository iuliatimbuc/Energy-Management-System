// Toate cererile merg prin API Gateway (reverse proxy), nu direct la microservicii.
const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080/api';

const SESSION_KEY = 'ems_session';

export function loadSession() {
  try {
    return JSON.parse(localStorage.getItem(SESSION_KEY));
  } catch {
    return null;
  }
}

export function saveSession(session) {
  if (session) localStorage.setItem(SESSION_KEY, JSON.stringify(session));
  else localStorage.removeItem(SESSION_KEY);
}

// Trimite cererea HTTP si ataseaza tokenul JWT in header-ul Authorization.
export async function request(path, { method = 'GET', body } = {}) {
  const session = loadSession();
  const headers = { 'Content-Type': 'application/json' };
  if (session?.token) headers.Authorization = `Bearer ${session.token}`;

  // trimite cererea la gateway
  const res = await fetch(API_URL + path, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });

  // token expirat / invalid -> delogare
  if (res.status === 401 && session?.token) {
    saveSession(null);
    window.location.href = '/login';
    throw new Error('Session expired, please log in again');
  }

  if (!res.ok) {
    let message = `${res.status} ${res.statusText}`;
    if (res.status === 403) message = 'You are not allowed to do this';
    try {
      const data = await res.json();
      if (data?.error) message = data.error;
    } catch {
      /* raspuns fara body */
    }
    throw new Error(message);
  }

  // returneaza datele primite
  if (res.status === 204) return null;
  const text = await res.text();
  return text ? JSON.parse(text) : null;
}

// ---- Auth ----
export const login = (username, password) =>
  request('/auth/login', { method: 'POST', body: { username, password } });
export const register = (data) => request('/auth/register', { method: 'POST', body: data });

// ---- Users (ADMIN) ----
export const getUsers = () => request('/users');
export const getUser = (id) => request(`/users/${id}`);
export const createUser = (data) => request('/users', { method: 'POST', body: data });
export const updateUser = (id, data) => request(`/users/${id}`, { method: 'PUT', body: data });
export const deleteUser = (id) => request(`/users/${id}`, { method: 'DELETE' });

// ---- Devices ----
export const getDevices = () => request('/devices');
export const getDevicesOfUser = (userId) => request(`/devices/user/${userId}`);
export const createDevice = (data) => request('/devices', { method: 'POST', body: data });
export const updateDevice = (id, data) => request(`/devices/${id}`, { method: 'PUT', body: data });
export const deleteDevice = (id) => request(`/devices/${id}`, { method: 'DELETE' });
export const assignDevice = (deviceId, userId) =>
  request(`/devices/${deviceId}/assign/${userId}`, { method: 'PUT' });
export const unassignDevice = (deviceId) =>
  request(`/devices/${deviceId}/unassign`, { method: 'PUT' });

// ---- Monitoring ----
export const getUserConsumption = (userId, date) =>
    request(`/monitoring/user/${userId}?date=${date}`);
export const getDeviceConsumption = (userId, deviceId, date) =>
    request(`/monitoring/user/${userId}/devices/${deviceId}?date=${date}`);


// ---- Chat (Tema 3) ----
export const sendChatMessage = (text, target) =>
    request('/chat/messages', { method: 'POST', body: { text, target } });
export const getChatHistory = () => request('/chat/history');
export const getAdminConversations = () => request('/chat/admin/conversations');
export const replyToClient = (userId, text) =>
    request(`/chat/admin/reply/${userId}`, { method: 'POST', body: { text } });
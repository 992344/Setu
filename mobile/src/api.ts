import Constants from 'expo-constants';
import * as Crypto from 'expo-crypto';
import { Platform } from 'react-native';
import { getItem, getSecret, setItem, setSecret } from './storage';

// ---------------------------------------------------------------- types

export type User = {
  id: number;
  name: string;
  mobile: string;
  role: 'ADMIN' | 'WORKER';
  active: boolean;
  allowedParts: string;
  activated: boolean;
  activationCode: string | null;
  lastActiveAt: string | null;
  createdAt: string | null;
};

export type Voter = {
  id: number;
  partNo: number | null;
  serialNo: number | null;
  epic: string | null;
  name: string | null;
  relationType: string | null;
  relativeName: string | null;
  houseNo: string | null;
  age: number | null;
  gender: string | null;
  surname: string | null;
  section: string | null;
  familyId: string | null;
  relativeVoterId: number | null;
  needsReview: boolean;
  color: string | null;
  voted: boolean;
  important: boolean;
  mobile: string | null;
  notes: string | null;
  work: string | null;
  workStatus: string | null;
  updatedBy: string | null;
  updatedAt: string | null;
  relationToSelected: string | null;
};

export type Page<T> = { content: T[]; totalElements: number; totalPages: number; number: number; last: boolean };

export type Family = { voter: Voter; familyId: string | null; count: number; members: Voter[]; address: string };

export type Stats = Record<
  | 'total' | 'male' | 'female' | 'green' | 'yellow' | 'red' | 'noColor' | 'voted' | 'withMobile'
  | 'pendingWork' | 'doneWork' | 'important' | 'needsReview' | 'families',
  number
>;

export type Group = { value: string; count: number; percent: number };

export type PartInfo = { partNo: number; assembly: string | null; village: string | null; pollingStation: string | null; sections: string | null };

export type PdfImport = {
  id: number; fileName: string; status: 'PROCESSING' | 'DONE' | 'FAILED'; partNo: number | null; village: string | null;
  pagesTotal: number; pagesDone: number; votersFound: number; votersNew: number; votersUpdated: number;
  needsReview: number; message: string | null; uploadedBy: string | null; createdAt: string;
};

export type AuditEntry = { id: number; userName: string; voterId: number; field: string; oldValue: string | null; newValue: string | null; source: string; at: string };

export type ChatResult = { reply: string; history: unknown; changedVoterIds: number[] };

// ---------------------------------------------------------------- config

const SERVER_KEY = 'setu.serverUrl';
const TOKEN_KEY = 'setu.token';
const DEVICE_KEY = 'setu.deviceId';

const defaultUrl: string =
  process.env.EXPO_PUBLIC_API_URL ||
  ((Constants.expoConfig?.extra as { apiUrl?: string } | undefined)?.apiUrl ?? 'http://localhost:8080');

/** Accepts "host", "host/" or a full URL and returns "https://host" style URLs. */
export const normalizeUrl = (u: string) => {
  let x = u.trim().replace(/\/+$/, '');
  if (x && !/^https?:\/\//.test(x)) x = `https://${x}`;
  return x;
};

let serverUrl: string | null = null;
let token: string | null = null;
let onUnauthorized: (() => void) | null = null;

export async function initApi() {
  serverUrl = normalizeUrl((await getItem(SERVER_KEY)) || defaultUrl);
  token = await getSecret(TOKEN_KEY);
  return { serverUrl, hasToken: !!token };
}

export const getServerUrl = () => serverUrl || normalizeUrl(defaultUrl);
export const getDefaultServerUrl = () => normalizeUrl(defaultUrl);

export async function setServerUrl(url: string) {
  serverUrl = normalizeUrl(url) || normalizeUrl(defaultUrl);
  await setItem(SERVER_KEY, serverUrl);
}

export async function setToken(t: string | null) {
  token = t;
  await setSecret(TOKEN_KEY, t);
}

export function setUnauthorizedHandler(fn: () => void) {
  onUnauthorized = fn;
}

export async function deviceId(): Promise<string> {
  let id = await getSecret(DEVICE_KEY);
  if (!id) {
    id = `${Platform.OS}-${Crypto.randomUUID()}`;
    await setSecret(DEVICE_KEY, id);
  }
  return id;
}

// ---------------------------------------------------------------- http

export class ApiError extends Error {
  constructor(message: string, public status: number) {
    super(message);
  }
}

async function request<T>(method: string, path: string, body?: unknown, form?: FormData): Promise<T> {
  const headers: Record<string, string> = { Accept: 'application/json' };
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  let res: Response;
  try {
    res = await fetch(getServerUrl() + path, {
      method,
      headers,
      body: form ?? (body !== undefined ? JSON.stringify(body) : undefined),
    });
  } catch (e: any) {
    const why = e?.message ? ` [${String(e.message).slice(0, 120)}]` : '';
    throw new ApiError('सर्व्हरशी संपर्क झाला नाही. इंटरनेट तपासा. (मोफत सर्व्हर पहिल्यांदा उठायला 1 मिनिट लागू शकतो.)' + why, 0);
  }
  const text = await res.text();
  let data: any = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = null;
  }
  if (!res.ok) {
    if (res.status === 401 && token) onUnauthorized?.();
    throw new ApiError(data?.error || `त्रुटी (${res.status})`, res.status);
  }
  return data as T;
}

const qs = (params: Record<string, unknown>) => {
  const parts = Object.entries(params)
    .filter(([, v]) => v !== undefined && v !== null && v !== '')
    .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(String(v))}`);
  return parts.length ? `?${parts.join('&')}` : '';
};

// ---------------------------------------------------------------- endpoints

export const api = {
  activate: async (mobile: string, code: string, pin: string) =>
    request<{ token: string; user: User }>('POST', '/api/auth/activate', { mobile, code, pin, deviceId: await deviceId() }),
  login: async (mobile: string, pin: string) =>
    request<{ token: string; user: User }>('POST', '/api/auth/login', { mobile, pin, deviceId: await deviceId() }),
  me: () => request<User>('GET', '/api/me'),

  voters: (filter: Record<string, unknown>, page = 0, size = 30) =>
    request<Page<Voter>>('GET', `/api/voters${qs({ ...filter, page, size })}`),
  voter: (id: number) => request<Voter>('GET', `/api/voters/${id}`),
  family: (id: number) => request<Family>('GET', `/api/voters/${id}/family`),
  history: (id: number) => request<AuditEntry[]>('GET', `/api/voters/${id}/history`),
  updateVoter: (id: number, changes: Record<string, unknown>) => request<Voter>('PATCH', `/api/voters/${id}`, changes),
  stats: () => request<Stats>('GET', '/api/stats'),
  groups: (column: string) => request<Group[]>('GET', `/api/groups${qs({ column, limit: 200 })}`),
  parts: () => request<PartInfo[]>('GET', '/api/parts'),

  chat: (message: string, history: unknown) => request<ChatResult>('POST', '/api/chat', { message, history }),

  users: () => request<User[]>('GET', '/api/admin/users'),
  createUser: (u: { name: string; mobile: string; role: string; allowedParts: string }) =>
    request<User>('POST', '/api/admin/users', u),
  updateUser: (id: number, ch: Record<string, unknown>) => request<User>('PATCH', `/api/admin/users/${id}`, ch),
  deleteUser: (id: number) => request<{ deleted: boolean }>('DELETE', `/api/admin/users/${id}`),
  imports: () => request<PdfImport[]>('GET', '/api/admin/imports'),
  importStatus: (id: number) => request<PdfImport>('GET', `/api/admin/imports/${id}`),
  uploadPdf: (form: FormData) => request<PdfImport>('POST', '/api/admin/imports', undefined, form),
  audit: () => request<AuditEntry[]>('GET', '/api/admin/audit'),
};

import { api } from './api/client';

/**
 * A queue for writes made while offline.
 *
 * The service worker deliberately never caches writes: replaying them belongs to
 * the app, which knows what a request meant and can tell the user what is still
 * pending. Entries survive a reload because they live in localStorage, and the
 * queue drains whenever the browser reports a connection again.
 */

const QUEUE_KEY = 'cms_offline_queue';

export interface QueuedRequest {
  id: string;
  method: 'post' | 'put';
  url: string;
  body: unknown;
  description: string;
  queuedAt: string;
}

type Listener = (queue: QueuedRequest[]) => void;

const listeners = new Set<Listener>();

export function readQueue(): QueuedRequest[] {
  try {
    return JSON.parse(localStorage.getItem(QUEUE_KEY) ?? '[]') as QueuedRequest[];
  } catch {
    return [];
  }
}

function writeQueue(queue: QueuedRequest[]) {
  localStorage.setItem(QUEUE_KEY, JSON.stringify(queue));
  listeners.forEach((listener) => listener(queue));
}

export function onQueueChange(listener: Listener): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

/**
 * Sends a write, or queues it when the request cannot get through.
 *
 * @returns true when it reached the server, false when it was queued
 */
export async function sendOrQueue(
  method: 'post' | 'put',
  url: string,
  body: unknown,
  description: string,
): Promise<boolean> {
  if (navigator.onLine) {
    try {
      await api[method](url, body);
      return true;
    } catch (error) {
      // A rejection the server gave us is a real failure, not a connection
      // problem — queuing it would only repeat the same rejection later.
      const status = (error as { response?: { status?: number } })?.response?.status;
      if (status) {
        throw error;
      }
    }
  }

  const entry: QueuedRequest = {
    id: `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
    method,
    url,
    body,
    description,
    queuedAt: new Date().toISOString(),
  };
  writeQueue([...readQueue(), entry]);
  return false;
}

/** Replays queued writes in order, keeping anything that still cannot get through. */
export async function flushQueue(): Promise<number> {
  const queue = readQueue();
  if (queue.length === 0) {
    return 0;
  }

  const remaining: QueuedRequest[] = [];
  let sent = 0;

  for (const entry of queue) {
    try {
      await api[entry.method](entry.url, entry.body);
      sent++;
    } catch (error) {
      const status = (error as { response?: { status?: number } })?.response?.status;
      if (status && status >= 400 && status < 500) {
        // The server rejected it outright; replaying will not help, so drop it
        // rather than retrying forever.
        continue;
      }
      remaining.push(entry);
    }
  }

  writeQueue(remaining);
  return sent;
}

/** Starts draining the queue whenever the browser regains a connection. */
export function startOfflineSync() {
  window.addEventListener('online', () => {
    flushQueue().catch(() => undefined);
  });
  if (navigator.onLine) {
    flushQueue().catch(() => undefined);
  }
}

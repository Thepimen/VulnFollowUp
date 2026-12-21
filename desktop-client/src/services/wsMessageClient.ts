import type { WsMessageFrameDTO } from '../types/api';
import { getWsBaseUrl } from './apiClient';

export type WsConnectionState = 'disconnected' | 'connecting' | 'connected';

type FrameListener = (frame: WsMessageFrameDTO) => void;
type StateListener = (state: WsConnectionState) => void;

const HEARTBEAT_INTERVAL_MS = 25000;
const MAX_RECONNECT_DELAY_MS = 12000;

/**
 * Native TCP WebSocket client (RFC 6455) connecting to Spring Boot `/ws/messages`.
 * Supports JWT auth query parameter, PING/PONG keepalive, graceful reconnect,
 * and real-time broadcast frames (`MESSAGE_CREATED`).
 */
export class WsMessageClient {
  private socket: WebSocket | null = null;
  private token: string | null = null;
  private state: WsConnectionState = 'disconnected';
  private shouldReconnect = false;
  private reconnectAttempts = 0;
  private reconnectTimer: number | null = null;
  private heartbeatTimer: number | null = null;

  private readonly frameListeners = new Set<FrameListener>();
  private readonly stateListeners = new Set<StateListener>();

  getState(): WsConnectionState {
    return this.state;
  }

  onFrame(listener: FrameListener): () => void {
    this.frameListeners.add(listener);
    return () => {
      this.frameListeners.delete(listener);
    };
  }

  onStateChange(listener: StateListener): () => void {
    this.stateListeners.add(listener);
    listener(this.state);
    return () => {
      this.stateListeners.delete(listener);
    };
  }

  connect(token: string): void {
    if (!token) return;
    if (
      this.token === token &&
      this.socket &&
      (this.socket.readyState === WebSocket.OPEN ||
        this.socket.readyState === WebSocket.CONNECTING)
    ) {
      return;
    }

    this.disconnect();
    this.token = token;
    this.shouldReconnect = true;
    this.reconnectAttempts = 0;
    this.openSocket();
  }

  disconnect(): void {
    this.shouldReconnect = false;
    this.token = null;
    this.clearTimers();
    if (this.socket) {
      try {
        this.socket.close();
      } catch {
        // Ignore close errors
      }
      this.socket = null;
    }
    this.setState('disconnected');
  }

  sendMessage(
    vulnerabilityId: number,
    body: string,
    evidenceUrl?: string | null
  ): boolean {
    if (!this.socket || this.socket.readyState !== WebSocket.OPEN) {
      return false;
    }
    const payload = JSON.stringify({
      type: 'SEND_MESSAGE',
      vulnerabilityId,
      body,
      evidenceUrl: evidenceUrl ?? null,
    });
    try {
      this.socket.send(payload);
      return true;
    } catch {
      return false;
    }
  }

  private openSocket(): void {
    if (!this.token) return;
    this.setState('connecting');

    const wsUrl = `${getWsBaseUrl()}?token=${encodeURIComponent(this.token)}`;
    const ws = new WebSocket(wsUrl);
    this.socket = ws;

    ws.onopen = () => {
      if (this.socket !== ws) return;
      this.reconnectAttempts = 0;
      this.setState('connected');
      this.startHeartbeat();
    };

    ws.onmessage = (event: MessageEvent<string>) => {
      if (this.socket !== ws) return;
      try {
        const frame = JSON.parse(event.data) as WsMessageFrameDTO;
        this.frameListeners.forEach((cb) => cb(frame));
      } catch {
        // Ignore malformed non-JSON frame
      }
    };

    ws.onerror = () => {
      // onclose will handle reconnect state transition
    };

    ws.onclose = () => {
      if (this.socket !== ws) return;
      this.socket = null;
      this.clearHeartbeat();
      this.setState('disconnected');
      if (this.shouldReconnect && this.token) {
        this.scheduleReconnect();
      }
    };
  }

  private startHeartbeat(): void {
    this.clearHeartbeat();
    this.heartbeatTimer = window.setInterval(() => {
      if (this.socket && this.socket.readyState === WebSocket.OPEN) {
        try {
          this.socket.send(JSON.stringify({ type: 'PING' }));
        } catch {
          // Ignore send failure
        }
      }
    }, HEARTBEAT_INTERVAL_MS);
  }

  private scheduleReconnect(): void {
    this.clearReconnect();
    const delay = Math.min(
      1500 * Math.pow(1.6, this.reconnectAttempts),
      MAX_RECONNECT_DELAY_MS
    );
    this.reconnectAttempts += 1;
    this.reconnectTimer = window.setTimeout(() => {
      if (this.shouldReconnect && this.token) {
        this.openSocket();
      }
    }, delay);
  }

  private clearHeartbeat(): void {
    if (this.heartbeatTimer !== null) {
      window.clearInterval(this.heartbeatTimer);
      this.heartbeatTimer = null;
    }
  }

  private clearReconnect(): void {
    if (this.reconnectTimer !== null) {
      window.clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
  }

  private clearTimers(): void {
    this.clearHeartbeat();
    this.clearReconnect();
  }

  private setState(next: WsConnectionState): void {
    if (this.state === next) return;
    this.state = next;
    this.stateListeners.forEach((cb) => cb(next));
  }
}

export const wsMessageClient = new WsMessageClient();

import { useEffect, useRef, useState } from 'react';
import { Client } from '@stomp/stompjs';
import { TOKEN_STORAGE_KEY } from '../utils/constants';

function buildWebSocketUrl() {
  const explicitWs = import.meta.env.VITE_WS_BASE_URL;
  if (explicitWs) {
    return `${explicitWs.replace(/\/+$/, '')}/ws/tracking`;
  }
  const base = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080').replace(/\/+$/, '');
  const wsBase = base.replace(/^https:/i, 'wss:').replace(/^http:/i, 'ws:');
  return `${wsBase}/ws/tracking`;
}

export function useTrackingSocket({ taskId, enabled = true, onLocationUpdate, onStatusUpdate }) {
  const [connected, setConnected] = useState(false);
  const [socketError, setSocketError] = useState('');
  const onLocationRef = useRef(onLocationUpdate);
  const onStatusRef = useRef(onStatusUpdate);

  useEffect(() => {
    onLocationRef.current = onLocationUpdate;
  }, [onLocationUpdate]);

  useEffect(() => {
    onStatusRef.current = onStatusUpdate;
  }, [onStatusUpdate]);

  useEffect(() => {
    const token = localStorage.getItem(TOKEN_STORAGE_KEY);
    if (!enabled || !taskId || !token) {
      setConnected(false);
      return undefined;
    }

    const client = new Client({
      brokerURL: buildWebSocketUrl(),
      connectHeaders: {
        Authorization: `Bearer ${token}`
      },
      reconnectDelay: 5000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      onConnect: () => {
        setConnected(true);
        setSocketError('');
        client.subscribe(`/user/queue/tracking/${taskId}`, (frame) => {
          try {
            const payload = JSON.parse(frame.body);
            onLocationRef.current?.(payload);
          } catch {
            // Ignore malformed STOMP frames
          }
        });
        client.subscribe(`/user/queue/tracking-status/${taskId}`, (frame) => {
          try {
            const payload = JSON.parse(frame.body);
            onStatusRef.current?.(payload);
          } catch {
            // Ignore malformed STOMP frames
          }
        });
      },
      onDisconnect: () => {
        setConnected(false);
      },
      onStompError: (frame) => {
        setConnected(false);
        setSocketError(frame?.headers?.message || 'Real-time tracking subscription interrupted.');
      },
      onWebSocketClose: () => {
        setConnected(false);
      },
      onWebSocketError: () => {
        setConnected(false);
      }
    });

    client.activate();

    return () => {
      setConnected(false);
      client.deactivate();
    };
  }, [taskId, enabled]);

  return { connected, socketError };
}

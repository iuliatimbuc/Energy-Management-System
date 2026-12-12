import { useEffect, useRef, useState } from 'react';
import { Client } from '@stomp/stompjs';
import { loadSession } from './api';

// WebSocket-ul trece prin gateway: ws://localhost:8080/ws -> websocket-service
const API_URL = import.meta.env.VITE_API_URL || '';
const WS_URL = import.meta.env.VITE_WS_URL
    || (API_URL.startsWith('/')
        ? `${window.location.protocol === 'https:' ? 'wss' : 'ws'}://${window.location.host}/ws`
        : 'ws://localhost:8080/ws');

// subscriptions: { '/user/queue/chat': (msg) => ... }; intoarce true cand e conectat
export function useStomp(subscriptions) {
    const [connected, setConnected] = useState(false);
    const handlers = useRef(subscriptions);
    handlers.current = subscriptions;
    const destinations = Object.keys(subscriptions).join('|');

    useEffect(() => {
        const session = loadSession();
        if (!session?.token) return undefined;

        const client = new Client({
            brokerURL: WS_URL,
            connectHeaders: { Authorization: `Bearer ${session.token}` },
            reconnectDelay: 5000,
            onConnect: () => {
                setConnected(true);
                Object.keys(handlers.current).forEach((dest) =>
                    client.subscribe(dest, (frame) => handlers.current[dest]?.(JSON.parse(frame.body))),
                );
            },
            onWebSocketClose: () => setConnected(false),
            onStompError: (frame) => console.error('STOMP error:', frame.headers.message),
        });
        client.activate();
        return () => {
            client.deactivate();
        };
    }, [destinations]);

    return connected;
}
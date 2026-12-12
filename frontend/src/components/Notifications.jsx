import { useState } from 'react';
import { useStomp } from '../ws';
import '../chat.css';

const VISIBLE_MS = 5000; // cat timp ramane notificarea pe ecran

// Alerte de supraconsum in timp real (doar pentru proprietarul device-ului)
export default function Notifications() {
    const [items, setItems] = useState([]);

    const dismiss = (key) => setItems((prev) => prev.filter((i) => i.key !== key));

    useStomp({
        '/user/queue/notifications': (n) => {
            const key = `${n.deviceId}-${n.timestamp}-${Math.random()}`;
            setItems((prev) => [{ ...n, key }, ...prev].slice(0, 5));
            setTimeout(() => dismiss(key), VISIBLE_MS); // dispare singura dupa 5 secunde
        },
    });

    if (items.length === 0) return null;
    return (
        <div className="toasts">
            {items.map((n) => (
                <div key={n.key} className="toast">
                    <div className="toast-head">
                        <strong>⚠ Overconsumption: {n.deviceName || `device ${n.deviceId}`}</strong>
                        <button className="toast-close" onClick={() => dismiss(n.key)} aria-label="Dismiss">
                            ×
                        </button>
                    </div>
                    <p>
                        {n.energy} kWh in the hour starting {n.hourStart?.replace('T', ' ').slice(0, 16)} — limit is{' '}
                        {n.maxConsumption} kWh.
                    </p>
                    <div className="toast-progress" style={{ animationDuration: `${VISIBLE_MS}ms` }} />
                </div>
            ))}
        </div>
    );
}
import { useEffect, useState } from 'react';
import { getChatHistory, sendChatMessage } from '../api';
import { useStomp } from '../ws';
import ChatMessages from './ChatMessages';
import '../chat.css';

// Chat-ul clientului: doua conversatii separate - Bot (reguli + AI) si Admin.
export default function ChatBox() {
    const [open, setOpen] = useState(false);
    const [target, setTarget] = useState('BOT');
    const [messages, setMessages] = useState([]);
    const [text, setText] = useState('');
    const [error, setError] = useState('');
    const [unread, setUnread] = useState({ BOT: 0, ADMIN: 0 });

    useEffect(() => {
        getChatHistory()
            .then((h) => setMessages(Array.isArray(h) ? h : []))
            .catch(() => {});
    }, []);

    const connected = useStomp({
        '/user/queue/chat': (m) => {
            setMessages((prev) => [...prev, m]);
            if (m.sender !== 'CLIENT') {
                const ch = m.channel === 'ADMIN' ? 'ADMIN' : 'BOT';
                setUnread((u) => ({ ...u, [ch]: u[ch] + 1 }));
            }
        },
    });

    // tab-ul deschis nu are mesaje necitite
    useEffect(() => {
        if (open) setUnread((u) => (u[target] ? { ...u, [target]: 0 } : u));
    }, [open, target, messages]);

    const send = async (e) => {
        e.preventDefault();
        if (!text.trim()) return;
        setError('');
        try {
            await sendChatMessage(text.trim(), target);
            setText('');
        } catch (err) {
            setError(err.message);
        }
    };

    const visible = messages.filter((m) => (m.channel === 'ADMIN' ? 'ADMIN' : 'BOT') === target);
    const totalUnread = unread.BOT + unread.ADMIN;

    if (!open) {
        return (
            <button className="chat-fab" onClick={() => setOpen(true)}>
                💬 Support{totalUnread > 0 && <span className="chat-badge">{totalUnread}</span>}
            </button>
        );
    }

    return (
        <div className="chat-panel">
            <div className="chat-header">
                <strong>Customer support</strong>
                <span className={`chat-dot ${connected ? 'on' : ''}`} title={connected ? 'Connected' : 'Connecting…'} />
                <button className="toast-close" onClick={() => setOpen(false)} aria-label="Close">
                    ×
                </button>
            </div>
            <div className="chat-target">
                <button className={target === 'BOT' ? 'active' : ''} onClick={() => setTarget('BOT')}>
                    Bot{unread.BOT > 0 && target !== 'BOT' && <span className="chat-badge">{unread.BOT}</span>}
                </button>
                <button className={target === 'ADMIN' ? 'active' : ''} onClick={() => setTarget('ADMIN')}>
                    Admin{unread.ADMIN > 0 && target !== 'ADMIN' && <span className="chat-badge">{unread.ADMIN}</span>}
                </button>
            </div>
            <ChatMessages messages={visible} mine="CLIENT" />
            {error && <p className="error chat-error">{error}</p>}
            <form className="chat-input" onSubmit={send}>
                <input
                    value={text}
                    onChange={(e) => setText(e.target.value)}
                    placeholder={target === 'BOT' ? 'Ask the support bot…' : 'Message the administrator…'}
                />
                <button className="btn" type="submit" disabled={!text.trim()}>
                    Send
                </button>
            </form>
        </div>
    );
}
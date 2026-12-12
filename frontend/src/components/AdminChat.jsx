import { useEffect, useState } from 'react';
import { getAdminConversations, replyToClient } from '../api';
import { useStomp } from '../ws';
import ChatMessages from './ChatMessages';
import '../chat.css';

// Tab-ul Chat al adminului: toate conversatiile, in timp real
export default function AdminChat() {
    const [conversations, setConversations] = useState({});
    const [selected, setSelected] = useState(null);
    const [unread, setUnread] = useState({});
    const [text, setText] = useState('');
    const [error, setError] = useState('');

    useEffect(() => {
        getAdminConversations()
            .then((c) => {
                setConversations(c || {});
                const first = Object.keys(c || {})[0];
                if (first) setSelected(first);
            })
            .catch((e) => setError(e.message));
    }, []);

    const connected = useStomp({
        '/topic/admin/chat': (m) => {
            const id = String(m.userId);
            setConversations((prev) => ({ ...prev, [id]: [...(prev[id] || []), m] }));
            setSelected((cur) => cur ?? id);
            if (m.sender === 'CLIENT') setUnread((u) => ({ ...u, [id]: (u[id] || 0) + 1 }));
        },
    });

    const select = (id) => {
        setSelected(id);
        setUnread((u) => ({ ...u, [id]: 0 }));
    };

    const send = async (e) => {
        e.preventDefault();
        if (!text.trim() || !selected) return;
        setError('');
        try {
            await replyToClient(selected, text.trim());
            setText('');
        } catch (err) {
            setError(err.message);
        }
    };

    const ids = Object.keys(conversations);
    const name = (id) => conversations[id]?.find((m) => m.username)?.username || `user ${id}`;

    return (
        <div className="card admin-chat">
            <aside className="admin-chat-list">
                <div className="admin-chat-title">
                    Conversations <span className={`chat-dot ${connected ? 'on' : ''}`} />
                </div>
                {ids.length === 0 && <p className="muted">No conversations yet.</p>}
                {ids.map((id) => (
                    <button key={id} className={id === selected ? 'active' : ''} onClick={() => select(id)}>
                        {name(id)}
                        {unread[id] > 0 && id !== selected && <span className="chat-badge">{unread[id]}</span>}
                    </button>
                ))}
            </aside>
            <section className="admin-chat-main">
                {selected ? (
                    <>
                        <div className="admin-chat-title">Chat with {name(selected)}</div>
                        <ChatMessages messages={conversations[selected] || []} mine="ADMIN" showNames />
                        {error && <p className="error chat-error">{error}</p>}
                        <form className="chat-input" onSubmit={send}>
                            <input value={text} onChange={(e) => setText(e.target.value)} placeholder="Reply to the client…" />
                            <button className="btn" type="submit" disabled={!text.trim()}>
                                Send
                            </button>
                        </form>
                    </>
                ) : (
                    <p className="muted">Select a conversation.</p>
                )}
            </section>
        </div>
    );
}
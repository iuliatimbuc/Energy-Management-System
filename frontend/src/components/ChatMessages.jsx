import { useEffect, useRef } from 'react';

const LABEL = { CLIENT: 'You', BOT: 'Support bot', AI: 'AI assistant', ADMIN: 'Admin' };

export default function ChatMessages({ messages, mine, showNames }) {
    const end = useRef(null);
    useEffect(() => {
        end.current?.scrollIntoView({ behavior: 'smooth' });
    }, [messages]);
    return (
        <div className="chat-messages">
            {messages.length === 0 && <p className="muted chat-empty">No messages yet.</p>}
            {messages.map((m, i) => (
                <div key={`${m.timestamp}-${i}`} className={`chat-msg ${m.sender === mine ? 'mine' : ''} ${m.sender.toLowerCase()}`}>
                    <span className="chat-sender">{showNames ? m.senderName : LABEL[m.sender]}</span>
                    <span className="chat-text">{m.text}</span>
                    <span className="chat-time">{new Date(m.timestamp).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}</span>
                </div>
            ))}
            <div ref={end} />
        </div>
    );
}
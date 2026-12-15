"use client";

import { useMemo, useState } from "react";

const initialChats = [
  { id: 1, name: "Priya Sharma", initials: "PS", message: "Can you share the price details?", time: "09:42", unread: 2, online: true, color: "peach", messages: [{ from: "them", text: "Hi! I’m interested in your product." }, { from: "me", text: "Hello Priya! Happy to help. What would you like to know?" }, { from: "them", text: "Can you share the price details?" }] },
  { id: 2, name: "Arun Kumar", initials: "AK", message: "Thank you, got it!", time: "09:18", unread: 0, online: false, color: "blue", messages: [{ from: "them", text: "Is delivery available in Chennai?" }, { from: "me", text: "Yes, we deliver across Chennai." }, { from: "them", text: "Thank you, got it!" }] },
  { id: 3, name: "Meena Stores", initials: "MS", message: "We need 20 units this week", time: "Yesterday", unread: 0, online: false, color: "green", messages: [{ from: "them", text: "We need 20 units this week." }] },
  { id: 4, name: "Vikram R", initials: "VR", message: "Okay, will confirm tomorrow", time: "Yesterday", unread: 0, online: true, color: "violet", messages: [{ from: "them", text: "Please send the catalogue." }, { from: "me", text: "I’ll send it shortly." }, { from: "them", text: "Okay, will confirm tomorrow." }] },
];

const navItems = [
  ["◫", "Overview"], ["▤", "Inbox"], ["♙", "Contacts"], ["✧", "AI Assistant"],
  ["▧", "Knowledge base"], ["⌁", "Integrations"], ["◷", "Activity"],
];

export default function Home() {
  const [active, setActive] = useState("Inbox");
  const [chats, setChats] = useState(initialChats);
  const [selected, setSelected] = useState(1);
  const [message, setMessage] = useState("");
  const [search, setSearch] = useState("");
  const [aiEnabled, setAiEnabled] = useState(false);
  const [notice, setNotice] = useState("");
  const chat = chats.find((item) => item.id === selected) || chats[0];
  const filtered = useMemo(() => chats.filter((item) => item.name.toLowerCase().includes(search.toLowerCase())), [chats, search]);

  function sendMessage() {
    if (!message.trim()) return;
    setChats((items) => items.map((item) => item.id === selected ? { ...item, message, time: "Now", messages: [...item.messages, { from: "me", text: message }] } : item));
    setMessage("");
    setNotice("Message added to this preview conversation. Connect WhatsApp Cloud API to send real messages.");
  }

  const sectionTitle = active === "Inbox" ? "Inbox" : active;
  return (
    <main className="shell">
      <aside className="sidebar">
        <div className="brand"><div className="brand-mark">R</div><div><b>relay<span>desk</span></b><small>BUSINESS WORKSPACE</small></div></div>
        <div className="workspace"><div className="workspace-icon">W</div><div><b>Workspace</b><small>Free workspace</small></div><span className="chevron">⌄</span></div>
        <div className="nav-label">WORKSPACE</div>
        <nav>{navItems.map(([icon, label]) => <button key={label} className={active === label ? "nav-item active" : "nav-item"} onClick={() => setActive(label)}><span className="nav-icon">{icon}</span>{label}{label === "Inbox" && <em>4</em>}</button>)}</nav>
        <div className="sidebar-bottom"><div className="help-card"><div className="help-icon">?</div><b>Need a hand?</b><p>Explore the help centre to get started.</p><button onClick={() => setNotice("Help centre will be available soon.")}>Visit help centre ↗</button></div><div className="profile"><div className="avatar avatar-blue">G</div><div><b>Workspace admin</b><small>Administrator</small></div><span>•••</span></div></div>
      </aside>

      <section className="main-area">
        <header className="topbar"><div className="breadcrumb">Workspace <span>/</span> <b>{sectionTitle}</b></div><div className="top-actions"><span className="status-dot"></span><span className="connected-label">Workspace ready</span><button className="icon-button" aria-label="Notifications">♧</button><div className="avatar avatar-blue small-avatar">G</div></div></header>
        {active === "Inbox" ? (
          <div className="inbox-layout">
            <section className="chat-list">
              <div className="page-heading"><div><p className="eyebrow">CUSTOMER SUPPORT</p><h1>Inbox <span className="count-pill">{chats.length}</span></h1><p className="muted">Manage all your customer conversations.</p></div><button className="filter-button" onClick={() => setNotice("All conversations are shown.")}>☷ <span>Filter</span></button></div>
              <div className="search-box"><span>⌕</span><input value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Search conversations..." /></div>
              <div className="tabs"><button className="tab active-tab">All messages</button><button className="tab" onClick={() => setNotice("Unread filter selected in this preview.")}>Unread <i>2</i></button><button className="tab" onClick={() => setNotice("Assigned filter selected in this preview.")}>Assigned</button></div>
              <div className="conversation-list">{filtered.map((item) => <button key={item.id} className={selected === item.id ? "conversation selected" : "conversation"} onClick={() => { setSelected(item.id); setNotice(""); }}><div className={"avatar " + "avatar-" + item.color}>{item.initials}</div><div className="conversation-copy"><div className="conversation-top"><b>{item.name}</b><time>{item.time}</time></div><p>{item.message}</p></div>{item.unread > 0 && <span className="unread">{item.unread}</span>}</button>)}</div>
              <div className="list-footer">Showing {filtered.length} conversations</div>
            </section>
            <section className="chat-panel">
              <div className="chat-header"><div className={"avatar avatar-" + chat.color}>{chat.initials}</div><div className="chat-person"><b>{chat.name}</b><small><span className="status-dot"></span> {chat.online ? "Online" : "Last seen recently"}</small></div><div className="chat-tools"><button title="Search">⌕</button><button title="More options">•••</button></div></div>
              <div className="chat-context"><span>WHATSAPP CONVERSATION</span><span className="channel-badge">◉ WhatsApp</span></div>
              <div className="messages"><div className="date-chip">Today</div>{chat.messages.map((item, index) => <div key={index} className={"message-row " + (item.from === "me" ? "mine" : "")}><div className="bubble">{item.text}<small>{item.from === "me" ? "09:44 ✓✓" : "09:42"}</small></div></div>)}</div>
              {notice && <div className="notice">{notice}<button onClick={() => setNotice("")}>×</button></div>}
              <div className="composer"><button className="composer-tool" title="Attach">＋</button><input value={message} onChange={(e) => setMessage(e.target.value)} onKeyDown={(e) => e.key === "Enter" && sendMessage()} placeholder="Write a message..." /><button className="emoji-tool" title="Emoji">☺</button><button className="send-button" onClick={sendMessage} disabled={!message.trim()}>Send <span>↗</span></button></div>
              <div className="composer-foot"><span>↵ Enter to send</span><span>Preview mode · Not connected to WhatsApp</span></div>
            </section>
            <aside className="details-panel"><div className="details-title">Contact details <button>•••</button></div><div className="contact-summary"><div className={"avatar avatar-" + chat.color + " profile-avatar"}>{chat.initials}</div><h3>{chat.name}</h3><p>WhatsApp contact</p><span className="contact-tag">Customer</span></div><div className="detail-block"><label>PHONE NUMBER</label><p>Not available in preview</p></div><div className="detail-block"><label>EMAIL ADDRESS</label><p>Not provided</p></div><div className="detail-block"><label>CONVERSATION</label><p>Started today</p></div><div className="detail-block"><label>ASSIGNED TO</label><p><span className="avatar avatar-blue mini-avatar">G</span> Workspace admin</p></div><button className="outline-wide" onClick={() => setNotice("Contact editing will be enabled after database setup.")}>Edit contact details</button></aside>
          </div>
        ) : (
          <div className="content-page"><p className="eyebrow">RELAY DESK WORKSPACE</p><h1>{sectionTitle}</h1><p className="muted">{active === "Overview" ? "Your customer support workspace at a glance." : "Manage your " + active.toLowerCase() + " from one place."}</p>
            {active === "Overview" && <div className="stats-grid"><div className="stat-card"><span>Total conversations</span><b>04</b><small>Preview data</small></div><div className="stat-card"><span>Unread messages</span><b>02</b><small>Needs attention</small></div><div className="stat-card"><span>AI auto-replies</span><b>{aiEnabled ? "On" : "Off"}</b><small>Disabled by default</small></div></div>}
            {active === "AI Assistant" && <div className="feature-card"><div className="feature-icon">✧</div><h2>AI reply assistant</h2><p>Prepare helpful replies in English, Tamil or Tanglish using your business knowledge.</p><div className="toggle-row"><div><b>Enable AI auto-replies</b><small>Keep disabled until Gemini and WhatsApp are configured.</small></div><button className={aiEnabled ? "toggle on" : "toggle"} onClick={() => { setAiEnabled(!aiEnabled); setNotice("This preview toggle does not activate live auto-replies."); }}>{aiEnabled ? "ON" : "OFF"}</button></div><div className="notice">{notice || "Live AI replies are not connected yet."}</div></div>}
            {active === "Integrations" && <div className="integration-grid"><div className="integration-card"><div className="integration-logo whatsapp">◉</div><h3>WhatsApp Cloud API</h3><p>Connect your Meta WhatsApp Business number to manage customer conversations.</p><span className="integration-state">Not connected</span><button onClick={() => setNotice("Add your Meta Phone Number ID, WhatsApp Business Account ID and access token in secure Vercel environment variables before enabling this integration.")}>Setup integration</button></div><div className="integration-card"><div className="integration-logo gemini">✦</div><h3>Google Gemini</h3><p>Power suggested replies with your Gemini API key and business knowledge.</p><span className="integration-state">Not connected</span><button onClick={() => setNotice("Add GEMINI_API_KEY in Vercel environment variables; never paste it into frontend code.")}>Setup integration</button></div></div>}
            {active === "Contacts" && <div className="simple-table"><div className="table-head">CONTACT <span>LAST MESSAGE</span><span>CHANNEL</span></div>{chats.map((c) => <div className="table-row" key={c.id}><div className={"avatar avatar-" + c.color}>{c.initials}</div><b>{c.name}</b><span>{c.message}</span><span>WhatsApp</span></div>)}</div>}
            {active === "Knowledge base" && <div className="feature-card"><h2>Business knowledge</h2><p>Add FAQs, product information, pricing and policies to help AI draft accurate replies.</p><textarea placeholder="Paste your business FAQs or product information here..." /><button className="primary-action" onClick={() => setNotice("Knowledge base saving requires Firebase configuration.")}>Save knowledge</button>{notice && <div className="notice">{notice}</div>}</div>}
            {active === "Activity" && <div className="feature-card"><h2>Recent activity</h2><p>No live activity yet. Events will appear here after connecting your services.</p></div>}
          </div>
        )}
      </section>
    </main>
  );
}

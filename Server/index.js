const fs = require('fs');
const path = require('path');
const https = require('https');
const { WebSocketServer } = require('ws');

const PORT = Number(process.env.PORT || 25590);
const DATA_DIR = path.join(__dirname, 'data');
const DB_PATH = path.join(DATA_DIR, 'db.json');
const MAX_CHAT_HISTORY = 50;

const onlineUsers = new Map(); // lowerUsername -> { ws, username, uuid }

function ensureDataStore() {
  if (!fs.existsSync(DATA_DIR)) {
    fs.mkdirSync(DATA_DIR, { recursive: true });
  }
  if (!fs.existsSync(DB_PATH)) {
    const initial = { users: {} };
    fs.writeFileSync(DB_PATH, JSON.stringify(initial, null, 2));
  }
}

function loadDb() {
  ensureDataStore();
  try {
    const raw = fs.readFileSync(DB_PATH, 'utf8');
    const data = JSON.parse(raw);
    if (!data || typeof data !== 'object') return { users: {} };
    if (!data.users || typeof data.users !== 'object') data.users = {};
    return data;
  } catch (err) {
    console.error('[db] Failed to load db.json, resetting:', err.message);
    return { users: {} };
  }
}

function saveDb(db) {
  fs.writeFileSync(DB_PATH, JSON.stringify(db, null, 2));
}

function lower(name) {
  return String(name || '').trim().toLowerCase();
}

function now() {
  return Date.now();
}

function getOrCreateUser(db, username, uuid) {
  const key = lower(username);
  if (!key) return null;
  if (!db.users[key]) {
    db.users[key] = {
      username: String(username).trim(),
      uuid: uuid || '',
      friends: [],
      pending: [],
      chats: {}
    };
  } else {
    db.users[key].username = String(username).trim();
    if (uuid) db.users[key].uuid = uuid;
    if (!Array.isArray(db.users[key].friends)) db.users[key].friends = [];
    if (!Array.isArray(db.users[key].pending)) db.users[key].pending = [];
    if (!db.users[key].chats || typeof db.users[key].chats !== 'object') db.users[key].chats = {};
  }
  return db.users[key];
}

function getUser(db, username) {
  return db.users[lower(username)] || null;
}

function send(ws, payload) {
  if (ws && ws.readyState === ws.OPEN) {
    ws.send(JSON.stringify(payload));
  }
}

function sendError(ws, message, extra = {}) {
  send(ws, { type: 'error', message, ...extra });
}

function isOnline(username) {
  return onlineUsers.has(lower(username));
}

function validateElyByToken(accessToken) {
  const body = JSON.stringify({ accessToken: String(accessToken || '') });
  const options = {
    method: 'POST',
    hostname: 'authserver.ely.by',
    path: '/auth/validate',
    headers: {
      'Content-Type': 'application/json',
      'Content-Length': Buffer.byteLength(body)
    },
    timeout: 10000
  };

  return new Promise((resolve) => {
    const req = https.request(options, (res) => {
      res.on('data', () => {});
      res.on('end', () => {
        resolve(res.statusCode === 200 || res.statusCode === 204);
      });
    });
    req.on('timeout', () => {
      req.destroy();
      resolve(false);
    });
    req.on('error', () => resolve(false));
    req.write(body);
    req.end();
  });
}

function makeFriendList(db, username) {
  const user = getUser(db, username);
  if (!user) return [];
  return (user.friends || []).map((friendKey) => {
    const friend = db.users[friendKey];
    const displayName = friend ? friend.username : friendKey;
    return {
      username: displayName,
      online: isOnline(friendKey)
    };
  }).sort((a, b) => {
    if (a.online !== b.online) return a.online ? -1 : 1;
    return a.username.localeCompare(b.username);
  });
}

function makePendingList(db, username) {
  const user = getUser(db, username);
  if (!user) return [];
  return (user.pending || []).map((pendingKey) => {
    const pendingUser = db.users[pendingKey];
    return {
      username: pendingUser ? pendingUser.username : pendingKey
    };
  });
}

function sendSync(ws, db, username) {
  send(ws, {
    type: 'sync',
    username: getUser(db, username)?.username || username,
    friends: makeFriendList(db, username),
    pending: makePendingList(db, username)
  });
}

function broadcastSyncToFriends(db, username) {
  const user = getUser(db, username);
  if (!user) return;
  for (const friendKey of user.friends || []) {
    const session = onlineUsers.get(friendKey);
    if (session) {
      sendSync(session.ws, db, session.username);
    }
  }
}

function pushChatHistory(db, fromUsername, toUsername, message) {
  const fromKey = lower(fromUsername);
  const toKey = lower(toUsername);
  const fromUser = db.users[fromKey];
  const toUser = db.users[toKey];
  if (!fromUser || !toUser) return;

  if (!fromUser.chats[toKey]) fromUser.chats[toKey] = [];
  if (!toUser.chats[fromKey]) toUser.chats[fromKey] = [];

  const entry = { from: fromUser.username, to: toUser.username, text: message, ts: now() };
  fromUser.chats[toKey].push(entry);
  toUser.chats[fromKey].push(entry);
  if (fromUser.chats[toKey].length > MAX_CHAT_HISTORY) {
    fromUser.chats[toKey] = fromUser.chats[toKey].slice(-MAX_CHAT_HISTORY);
  }
  if (toUser.chats[fromKey].length > MAX_CHAT_HISTORY) {
    toUser.chats[fromKey] = toUser.chats[fromKey].slice(-MAX_CHAT_HISTORY);
  }
}

function handleAuth(ws, db, msg) {
  const username = String(msg.username || '').trim();
  const uuid = String(msg.uuid || '').trim();
  const accessToken = String(msg.accessToken || '').trim();

  if (!username || !accessToken) {
    sendError(ws, 'Ely.by verification failed', { reason: 'missing_credentials' });
    ws.close();
    return;
  }

  validateElyByToken(accessToken).then((valid) => {
    if (!valid) {
      sendError(ws, 'Ely.by verification failed');
      ws.close();
      return;
    }

    const latestDb = loadDb();
    const user = getOrCreateUser(latestDb, username, uuid);
    if (!user) {
      sendError(ws, 'Invalid username');
      ws.close();
      return;
    }

    const key = lower(username);
    const existing = onlineUsers.get(key);
    if (existing && existing.ws !== ws && existing.ws.readyState === existing.ws.OPEN) {
      send(existing.ws, { type: 'error', message: 'Session replaced by a new login' });
      existing.ws.close();
    }

    ws._zyconnect = { username: user.username, key };
    onlineUsers.set(key, { ws, username: user.username, uuid });

    saveDb(latestDb);

    send(ws, {
      type: 'auth_ok',
      username: user.username,
      uuid: user.uuid
    });
    sendSync(ws, latestDb, user.username);
    broadcastSyncToFriends(latestDb, user.username);

    console.log(`[auth] ${user.username} online`);
  }).catch((err) => {
    console.error('[auth] validation error:', err.message);
    sendError(ws, 'Ely.by verification failed');
    ws.close();
  });
}

function handleRefresh(ws, db, session) {
  sendSync(ws, db, session.username);
}

function handleAddFriend(ws, db, session, msg) {
  const targetName = String(msg.targetUsername || '').trim();
  const targetKey = lower(targetName);
  const fromKey = session.key;

  if (!targetKey) {
    sendError(ws, 'Username tidak boleh kosong');
    return;
  }
  if (targetKey === fromKey) {
    sendError(ws, 'Tidak bisa menambahkan diri sendiri');
    return;
  }

  const targetUser = getUser(db, targetName);
  if (!targetUser) {
    sendError(ws, 'Username tidak ditemukan');
    return;
  }

  const fromUser = getUser(db, session.username);
  if (!fromUser) {
    sendError(ws, 'Sesi tidak valid');
    return;
  }

  if (fromUser.friends.includes(targetKey)) {
    sendError(ws, 'Sudah berteman');
    return;
  }
  if (targetUser.pending.includes(fromKey)) {
    sendError(ws, 'Permintaan pertemanan sudah dikirim');
    return;
  }
  if (fromUser.pending.includes(targetKey)) {
    // Auto-accept if they already requested us
    fromUser.pending = fromUser.pending.filter((k) => k !== targetKey);
    if (!fromUser.friends.includes(targetKey)) fromUser.friends.push(targetKey);
    if (!targetUser.friends.includes(fromKey)) targetUser.friends.push(fromKey);
    saveDb(db);
    sendSync(ws, db, session.username);
    const targetSession = onlineUsers.get(targetKey);
    if (targetSession) sendSync(targetSession.ws, db, targetSession.username);
    send(ws, { type: 'info', message: `Kamu sekarang berteman dengan ${targetUser.username}` });
    return;
  }

  targetUser.pending.push(fromKey);
  saveDb(db);

  send(ws, { type: 'info', message: `Permintaan pertemanan dikirim ke ${targetUser.username}` });
  sendSync(ws, db, session.username);

  const targetSession = onlineUsers.get(targetKey);
  if (targetSession) {
    sendSync(targetSession.ws, db, targetSession.username);
    send(targetSession.ws, {
      type: 'friend_request',
      fromUsername: fromUser.username
    });
  }
}

function handleRespondFriend(ws, db, session, msg) {
  const fromUsername = String(msg.fromUsername || '').trim();
  const fromKey = lower(fromUsername);
  const accept = Boolean(msg.accept);
  const me = getUser(db, session.username);

  if (!me) {
    sendError(ws, 'Sesi tidak valid');
    return;
  }
  if (!fromKey || !me.pending.includes(fromKey)) {
    sendError(ws, 'Permintaan pertemanan tidak ditemukan');
    return;
  }

  me.pending = me.pending.filter((k) => k !== fromKey);
  const requester = getUser(db, fromUsername);

  if (accept) {
    if (!requester) {
      saveDb(db);
      sendSync(ws, db, session.username);
      sendError(ws, 'User peminta tidak ditemukan');
      return;
    }
    if (!me.friends.includes(fromKey)) me.friends.push(fromKey);
    if (!requester.friends.includes(session.key)) requester.friends.push(session.key);
    saveDb(db);

    sendSync(ws, db, session.username);
    const requesterSession = onlineUsers.get(fromKey);
    if (requesterSession) {
      sendSync(requesterSession.ws, db, requesterSession.username);
      send(requesterSession.ws, { type: 'info', message: `${me.username} menerima permintaan pertemananmu` });
    }
    send(ws, { type: 'info', message: `Kamu sekarang berteman dengan ${requester.username}` });
  } else {
    saveDb(db);
    sendSync(ws, db, session.username);
    const requesterSession = onlineUsers.get(fromKey);
    if (requesterSession) {
      send(requesterSession.ws, { type: 'info', message: `${me.username} menolak permintaan pertemananmu` });
    }
    send(ws, { type: 'info', message: `Permintaan dari ${fromUsername} ditolak` });
  }
}

function handleChat(ws, db, session, msg) {
  const toUsername = String(msg.toUsername || '').trim();
  const message = String(msg.message || '').trim();
  const toKey = lower(toUsername);

  if (!toKey || !message) {
    sendError(ws, 'Pesan tidak valid');
    return;
  }
  if (message.length > 500) {
    sendError(ws, 'Pesan terlalu panjang');
    return;
  }

  const me = getUser(db, session.username);
  const toUser = getUser(db, toUsername);
  if (!me || !toUser) {
    sendError(ws, 'User tujuan tidak ditemukan');
    return;
  }
  if (!me.friends.includes(toKey)) {
    sendError(ws, 'Kamu hanya bisa chat dengan teman');
    return;
  }

  pushChatHistory(db, session.username, toUsername, message);
  saveDb(db);

  const payload = {
    type: 'chat',
    fromUsername: me.username,
    toUsername: toUser.username,
    message,
    ts: now()
  };

  send(ws, payload);
  const targetSession = onlineUsers.get(toKey);
  if (targetSession) {
    send(targetSession.ws, payload);
  }
}

function handleInvite(ws, db, session, msg) {
  const toUsername = String(msg.toUsername || '').trim();
  const serverAddress = String(msg.serverAddress || '').trim();
  const toKey = lower(toUsername);

  if (!toKey) {
    sendError(ws, 'Username tujuan tidak valid');
    return;
  }
  if (!serverAddress) {
    sendError(ws, 'Alamat server/world tidak tersedia');
    return;
  }

  const me = getUser(db, session.username);
  const toUser = getUser(db, toUsername);
  if (!me || !toUser) {
    sendError(ws, 'User tujuan tidak ditemukan');
    return;
  }
  if (!me.friends.includes(toKey)) {
    sendError(ws, 'Kamu hanya bisa invite teman');
    return;
  }

  const targetSession = onlineUsers.get(toKey);
  if (!targetSession) {
    sendError(ws, `${toUser.username} sedang offline`);
    return;
  }

  send(targetSession.ws, {
    type: 'invite',
    fromUsername: me.username,
    serverAddress,
    ts: now()
  });
  send(ws, { type: 'info', message: `Undangan dikirim ke ${toUser.username}` });
}

function handleMessage(ws, raw) {
  let msg;
  try {
    msg = JSON.parse(String(raw));
  } catch {
    sendError(ws, 'Format JSON tidak valid');
    return;
  }

  const type = String(msg.type || '').trim();
  if (!type) {
    sendError(ws, 'Tipe pesan tidak ada');
    return;
  }

  if (type === 'auth') {
    handleAuth(ws, loadDb(), msg);
    return;
  }

  const session = ws._zyconnect;
  if (!session) {
    sendError(ws, 'Belum autentikasi. Kirim pesan auth terlebih dahulu.');
    ws.close();
    return;
  }

  const db = loadDb();
  // keep username casing fresh
  const me = getUser(db, session.username);
  if (!me) {
    sendError(ws, 'Sesi tidak valid');
    ws.close();
    return;
  }
  session.username = me.username;
  session.key = lower(me.username);

  switch (type) {
    case 'refresh':
      handleRefresh(ws, db, session);
      break;
    case 'add_friend':
      handleAddFriend(ws, db, session, msg);
      break;
    case 'respond_friend':
      handleRespondFriend(ws, db, session, msg);
      break;
    case 'chat':
      handleChat(ws, db, session, msg);
      break;
    case 'invite':
      handleInvite(ws, db, session, msg);
      break;
    case 'ping':
      send(ws, { type: 'pong', ts: now() });
      break;
    default:
      sendError(ws, `Tipe pesan tidak dikenal: ${type}`);
  }
}

function handleDisconnect(ws) {
  const session = ws._zyconnect;
  if (!session) return;

  const current = onlineUsers.get(session.key);
  if (current && current.ws === ws) {
    onlineUsers.delete(session.key);
    console.log(`[auth] ${session.username} offline`);
    const db = loadDb();
    broadcastSyncToFriends(db, session.username);
  }
}

ensureDataStore();
const wss = new WebSocketServer({ port: PORT });

wss.on('connection', (ws) => {
  ws._zyconnect = null;

  ws.on('message', (raw) => handleMessage(ws, raw));

  ws.on('close', () => handleDisconnect(ws));
  ws.on('error', () => handleDisconnect(ws));
});

wss.on('listening', () => {
  console.log(`[zyconnect-server] WebSocket listening on ws://0.0.0.0:${PORT}`);
  console.log(`[zyconnect-server] Data file: ${DB_PATH}`);
});

wss.on('error', (err) => {
  console.error('[zyconnect-server] Server error:', err.message);
});

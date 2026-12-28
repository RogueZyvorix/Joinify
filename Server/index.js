const path = require('path');
require('dotenv').config({ path: path.join(__dirname, '.env') });

const fs = require('fs');
const https = require('https');
const net = require('net');
const { MongoClient } = require('mongodb');
const { WebSocketServer } = require('ws');

const PORT = Number(process.env.PORT || 25590);
const MONGODB_URI = String(process.env.MONGODB_URI || '').trim();
const PUBLIC_HOST = String(process.env.PUBLIC_HOST || 'localhost').trim();
const RELAY_PORTS = String(process.env.RELAY_PORTS || '')
  .split(',')
  .map((p) => Number(String(p).trim()))
  .filter((p) => Number.isInteger(p) && p > 0 && p <= 65535);

const DATA_DIR = path.join(__dirname, 'data');
const DB_PATH = path.join(DATA_DIR, 'db.json');
const MONGO_DB_NAME = 'zyconnect';
const MAX_CHAT_HISTORY = 50;

const onlineUsers = new Map(); // lowerUsername -> { ws, username, uuid }

// ---------------------------------------------------------------------------
// Storage layer: MongoDB Atlas (default when MONGODB_URI is set) with automatic
// fallback to Server/data/db.json when MONGODB_URI is empty or connection fails.
// ---------------------------------------------------------------------------

function lower(name) {
  return String(name || '').trim().toLowerCase();
}

function now() {
  return Date.now();
}

function ensureDataStore() {
  if (!fs.existsSync(DATA_DIR)) {
    fs.mkdirSync(DATA_DIR, { recursive: true });
  }
  if (!fs.existsSync(DB_PATH)) {
    const initial = { users: {} };
    fs.writeFileSync(DB_PATH, JSON.stringify(initial, null, 2));
  }
}

function loadJsonDb() {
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

const store = {
  mode: 'json', // 'mongo' | 'json'
  mongoClient: null,
  usersCollection: null,
  messagesCollection: null,
  users: new Map(), // lowerUsername -> { username, uuid, friends[], pending[], chats{} }

  normalizeUser(raw, keyHint) {
    const username = String(raw.username || keyHint || '').trim();
    const key = lower(username) || keyHint;
    if (!key) return null;
    return {
      username,
      uuid: String(raw.uuid || ''),
      friends: Array.isArray(raw.friends) ? raw.friends.map((f) => lower(f)).filter(Boolean) : [],
      pending: Array.isArray(raw.pending) ? raw.pending.map((f) => lower(f)).filter(Boolean) : [],
      chats: raw.chats && typeof raw.chats === 'object' ? raw.chats : {}
    };
  },

  async init() {
    if (MONGODB_URI) {
      try {
        const client = new MongoClient(MONGODB_URI, {
          serverSelectionTimeoutMS: 10000
        });
        await client.connect();
        const db = client.db(MONGO_DB_NAME);
        this.mongoClient = client;
        this.usersCollection = db.collection('users');
        this.messagesCollection = db.collection('messages');
        await this.usersCollection.createIndex({ username: 1 });
        await this.messagesCollection.createIndex({ fromKey: 1, toKey: 1, timestamp: 1 });

        const docs = await this.usersCollection.find({}).toArray();
        for (const doc of docs) {
          const user = this.normalizeUser(doc, doc._id);
          if (user) this.users.set(lower(user.username), user);
        }
        this.mode = 'mongo';
        console.log(`[db] Connected to MongoDB Atlas (db: ${MONGO_DB_NAME}, users: ${this.users.size})`);
        return;
      } catch (err) {
        console.error('[db] MongoDB connection failed, falling back to local db.json:', err.message);
        if (this.mongoClient) {
          try {
            await this.mongoClient.close();
          } catch {}
        }
        this.mongoClient = null;
        this.usersCollection = null;
        this.messagesCollection = null;
        this.users.clear();
      }
    }

    const db = loadJsonDb();
    for (const [key, raw] of Object.entries(db.users || {})) {
      const user = this.normalizeUser(raw, key);
      if (user) this.users.set(lower(user.username), user);
    }
    this.mode = 'json';
    console.log(`[db] Using local JSON fallback: ${DB_PATH}`);
  },

  getUser(username) {
    return this.users.get(lower(username)) || null;
  },

  async getOrCreateUser(username, uuid) {
    const key = lower(username);
    if (!key) return null;
    let user = this.users.get(key);
    let changed = false;
    if (!user) {
      user = {
        username: String(username).trim(),
        uuid: uuid || '',
        friends: [],
        pending: [],
        chats: {}
      };
      this.users.set(key, user);
      changed = true;
    } else {
      const cleanName = String(username).trim();
      if (user.username !== cleanName) {
        user.username = cleanName;
        changed = true;
      }
      if (uuid && user.uuid !== uuid) {
        user.uuid = uuid;
        changed = true;
      }
    }
    if (changed) await this.persistUsers(user);
    return user;
  },

  async persistUsers(...users) {
    const unique = new Map();
    for (const user of users) {
      if (user) unique.set(lower(user.username), user);
    }
    if (!unique.size) return;

    if (this.mode === 'mongo') {
      const ops = [];
      for (const user of unique.values()) {
        ops.push({
          updateOne: {
            filter: { _id: lower(user.username) },
            update: {
              $set: {
                username: user.username,
                uuid: user.uuid || '',
                friends: user.friends || [],
                pending: user.pending || [],
                updatedAt: new Date()
              }
            },
            upsert: true
          }
        });
      }
      try {
        await this.usersCollection.bulkWrite(ops, { ordered: false });
      } catch (err) {
        console.error('[db] Failed to persist users to MongoDB:', err.message);
      }
      return;
    }

    ensureDataStore();
    const jsonUsers = {};
    for (const [key, user] of this.users.entries()) {
      jsonUsers[key] = {
        username: user.username,
        uuid: user.uuid || '',
        friends: user.friends || [],
        pending: user.pending || [],
        chats: user.chats || {}
      };
    }
    try {
      fs.writeFileSync(DB_PATH, JSON.stringify({ users: jsonUsers }, null, 2));
    } catch (err) {
      console.error('[db] Failed to save db.json:', err.message);
    }
  },

  async appendChatMessage(fromUser, toUser, message, timestamp) {
    if (this.mode === 'mongo') {
      try {
        await this.messagesCollection.insertOne({
          from: fromUser.username,
          to: toUser.username,
          fromKey: lower(fromUser.username),
          toKey: lower(toUser.username),
          message,
          timestamp
        });
      } catch (err) {
        console.error('[db] Failed to save chat message to MongoDB:', err.message);
      }
      return;
    }

    const fromKey = lower(fromUser.username);
    const toKey = lower(toUser.username);
    if (!fromUser.chats || typeof fromUser.chats !== 'object') fromUser.chats = {};
    if (!toUser.chats || typeof toUser.chats !== 'object') toUser.chats = {};
    if (!fromUser.chats[toKey]) fromUser.chats[toKey] = [];
    if (!toUser.chats[fromKey]) toUser.chats[fromKey] = [];

    const entry = { from: fromUser.username, to: toUser.username, text: message, ts: timestamp };
    fromUser.chats[toKey].push(entry);
    toUser.chats[fromKey].push(entry);
    if (fromUser.chats[toKey].length > MAX_CHAT_HISTORY) {
      fromUser.chats[toKey] = fromUser.chats[toKey].slice(-MAX_CHAT_HISTORY);
    }
    if (toUser.chats[fromKey].length > MAX_CHAT_HISTORY) {
      toUser.chats[fromKey] = toUser.chats[fromKey].slice(-MAX_CHAT_HISTORY);
    }
    await this.persistUsers(fromUser, toUser);
  },

  async close() {
    if (this.mongoClient) {
      try {
        await this.mongoClient.close();
      } catch {}
    }
  }
};

// ---------------------------------------------------------------------------
// Protocol helpers
// ---------------------------------------------------------------------------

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

function makeFriendList(username) {
  const user = store.getUser(username);
  if (!user) return [];
  return (user.friends || []).map((friendKey) => {
    const friend = store.getUser(friendKey);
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

function makePendingList(username) {
  const user = store.getUser(username);
  if (!user) return [];
  return (user.pending || []).map((pendingKey) => {
    const pendingUser = store.getUser(pendingKey);
    return {
      username: pendingUser ? pendingUser.username : pendingKey
    };
  });
}

function sendSync(ws, username) {
  send(ws, {
    type: 'sync',
    username: store.getUser(username)?.username || username,
    friends: makeFriendList(username),
    pending: makePendingList(username)
  });
}

function broadcastSyncToFriends(username) {
  const user = store.getUser(username);
  if (!user) return;
  for (const friendKey of user.friends || []) {
    const session = onlineUsers.get(friendKey);
    if (session) {
      sendSync(session.ws, session.username);
    }
  }
}

// ---------------------------------------------------------------------------
// Protocol handlers (existing JSON formats kept 100% compatible)
// ---------------------------------------------------------------------------

async function handleAuth(ws, msg) {
  const username = String(msg.username || '').trim();
  const uuid = String(msg.uuid || '').trim();
  const accessToken = String(msg.accessToken || '').trim();

  if (!username || !accessToken) {
    sendError(ws, 'Ely.by verification failed', { reason: 'missing_credentials' });
    ws.close();
    return;
  }

  try {
    const valid = await validateElyByToken(accessToken);
    if (!valid) {
      sendError(ws, 'Ely.by verification failed');
      ws.close();
      return;
    }

    const user = await store.getOrCreateUser(username, uuid);
    if (!user) {
      sendError(ws, 'Invalid username');
      ws.close();
      return;
    }

    const key = lower(username);
    const existing = onlineUsers.get(key);
    if (existing && existing.ws !== ws && existing.ws.readyState === existing.ws.OPEN) {
      send(existing.ws, { type: 'error', message: 'Session replaced by a new login' });
      releaseHost(key);
      existing.ws.close();
    }

    ws._zyconnect = { username: user.username, key };
    onlineUsers.set(key, { ws, username: user.username, uuid: user.uuid });

    send(ws, {
      type: 'auth_ok',
      username: user.username,
      uuid: user.uuid
    });
    sendSync(ws, user.username);
    broadcastSyncToFriends(user.username);

    console.log(`[auth] ${user.username} online`);
  } catch (err) {
    console.error('[auth] validation error:', err.message);
    sendError(ws, 'Ely.by verification failed');
    ws.close();
  }
}

function handleRefresh(ws, session) {
  sendSync(ws, session.username);
}

async function handleAddFriend(ws, session, msg) {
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

  const targetUser = store.getUser(targetName);
  if (!targetUser) {
    sendError(ws, 'Username tidak ditemukan');
    return;
  }

  const fromUser = store.getUser(session.username);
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
    await store.persistUsers(fromUser, targetUser);
    sendSync(ws, session.username);
    const targetSession = onlineUsers.get(targetKey);
    if (targetSession) sendSync(targetSession.ws, targetSession.username);
    send(ws, { type: 'info', message: `Kamu sekarang berteman dengan ${targetUser.username}` });
    return;
  }

  targetUser.pending.push(fromKey);
  await store.persistUsers(targetUser);

  send(ws, { type: 'info', message: `Permintaan pertemanan dikirim ke ${targetUser.username}` });
  sendSync(ws, session.username);

  const targetSession = onlineUsers.get(targetKey);
  if (targetSession) {
    sendSync(targetSession.ws, targetSession.username);
    send(targetSession.ws, {
      type: 'friend_request',
      fromUsername: fromUser.username
    });
  }
}

async function handleRespondFriend(ws, session, msg) {
  const fromUsername = String(msg.fromUsername || '').trim();
  const fromKey = lower(fromUsername);
  const accept = Boolean(msg.accept);
  const me = store.getUser(session.username);

  if (!me) {
    sendError(ws, 'Sesi tidak valid');
    return;
  }
  if (!fromKey || !me.pending.includes(fromKey)) {
    sendError(ws, 'Permintaan pertemanan tidak ditemukan');
    return;
  }

  me.pending = me.pending.filter((k) => k !== fromKey);
  const requester = store.getUser(fromUsername);

  if (accept) {
    if (!requester) {
      await store.persistUsers(me);
      sendSync(ws, session.username);
      sendError(ws, 'User peminta tidak ditemukan');
      return;
    }
    if (!me.friends.includes(fromKey)) me.friends.push(fromKey);
    if (!requester.friends.includes(session.key)) requester.friends.push(session.key);
    await store.persistUsers(me, requester);

    sendSync(ws, session.username);
    const requesterSession = onlineUsers.get(fromKey);
    if (requesterSession) {
      sendSync(requesterSession.ws, requesterSession.username);
      send(requesterSession.ws, { type: 'info', message: `${me.username} menerima permintaan pertemananmu` });
    }
    send(ws, { type: 'info', message: `Kamu sekarang berteman dengan ${requester.username}` });
  } else {
    await store.persistUsers(me);
    sendSync(ws, session.username);
    const requesterSession = onlineUsers.get(fromKey);
    if (requesterSession) {
      send(requesterSession.ws, { type: 'info', message: `${me.username} menolak permintaan pertemananmu` });
    }
    send(ws, { type: 'info', message: `Permintaan dari ${fromUsername} ditolak` });
  }
}

async function handleChat(ws, session, msg) {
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

  const me = store.getUser(session.username);
  const toUser = store.getUser(toUsername);
  if (!me || !toUser) {
    sendError(ws, 'User tujuan tidak ditemukan');
    return;
  }
  if (!me.friends.includes(toKey)) {
    sendError(ws, 'Kamu hanya bisa chat dengan teman');
    return;
  }

  const ts = now();
  await store.appendChatMessage(me, toUser, message, ts);

  const payload = {
    type: 'chat',
    fromUsername: me.username,
    toUsername: toUser.username,
    message,
    ts
  };

  send(ws, payload);
  const targetSession = onlineUsers.get(toKey);
  if (targetSession) {
    send(targetSession.ws, payload);
  }
}

function handleInvite(ws, session, msg) {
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

  const me = store.getUser(session.username);
  const toUser = store.getUser(toUsername);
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

// ---------------------------------------------------------------------------
// Multi-port TCP relay (RELAY_PORTS -> WebSocket tunnel to active Host)
// ---------------------------------------------------------------------------

const relaySlots = new Map(); // port -> { port, publicAddress, server, hostKey, tunnels: Set<tunnelId> }
const tunnels = new Map(); // tunnelId -> { slot, socket }
let tunnelSeq = 1;

function getRelaySlotForHost(port, hostKey) {
  if (!relaySlots.size) return { error: 'Tidak ada port relay yang tersedia (RELAY_PORTS kosong)' };

  if (port !== undefined && port !== null && String(port).trim() !== '') {
    const p = Number(port);
    const slot = relaySlots.get(p);
    if (!slot) return { error: `Port relay ${port} tidak tersedia` };
    if (slot.hostKey && slot.hostKey !== hostKey) return { error: `Port relay ${p} sedang dipakai host lain` };
    return { slot };
  }

  const freeSlot = [...relaySlots.values()].find((s) => !s.hostKey || s.hostKey === hostKey);
  if (!freeSlot) return { error: 'Semua port relay sedang dipakai host lain' };
  return { slot: freeSlot };
}

function closeTunnel(tunnelId, notifyHost = true) {
  const entry = tunnels.get(tunnelId);
  if (!entry) return;
  tunnels.delete(tunnelId);
  const { slot, socket } = entry;
  slot.tunnels.delete(tunnelId);

  if (notifyHost) {
    const host = slot.hostKey ? onlineUsers.get(slot.hostKey) : null;
    if (host) {
      send(host.ws, { type: 'tunnel_close', tunnelId });
    }
  }
  try {
    socket.destroy();
  } catch {}
}

function releaseHost(hostKey) {
  for (const slot of relaySlots.values()) {
    if (slot.hostKey !== hostKey) continue;
    slot.hostKey = null;
    for (const tunnelId of [...slot.tunnels]) {
      closeTunnel(tunnelId, false);
    }
  }
}

function handleRelayConnection(slot, socket) {
  const host = slot.hostKey ? onlineUsers.get(slot.hostKey) : null;
  if (!host || !host.ws || host.ws.readyState !== host.ws.OPEN) {
    socket.destroy();
    return;
  }

  const tunnelId = String(tunnelSeq++);
  tunnels.set(tunnelId, { slot, socket });
  slot.tunnels.add(tunnelId);

  send(host.ws, {
    type: 'tunnel_open',
    tunnelId,
    port: slot.port,
    remoteAddress: `${socket.remoteAddress || 'unknown'}:${socket.remotePort || 0}`
  });

  socket.on('data', (chunk) => {
    send(host.ws, {
      type: 'tunnel_data',
      tunnelId,
      data: chunk.toString('base64')
    });
  });

  const onClose = () => closeTunnel(tunnelId, true);
  socket.on('close', onClose);
  socket.on('error', onClose);
}

function startRelaySlots() {
  if (!RELAY_PORTS.length) {
    console.log('[relay] RELAY_PORTS kosong, multi-port TCP relay nonaktif');
    return;
  }

  for (const port of RELAY_PORTS) {
    if (relaySlots.has(port)) continue;
    const slot = {
      port,
      publicAddress: `${PUBLIC_HOST}:${port}`,
      server: null,
      hostKey: null,
      tunnels: new Set()
    };
    const server = net.createServer((socket) => handleRelayConnection(slot, socket));
    server.on('error', (err) => {
      console.error(`[relay] Port ${port} error: ${err.message}`);
    });
    server.listen(port, '0.0.0.0', () => {
      console.log(`[relay] TCP relay listening on 0.0.0.0:${port} (public: ${slot.publicAddress})`);
    });
    slot.server = server;
    relaySlots.set(port, slot);
  }
}

function handleHostAndInvite(ws, session, msg) {
  const me = store.getUser(session.username);
  if (!me) {
    sendError(ws, 'Sesi tidak valid');
    return;
  }

  const toUsername = String(msg.toUsername || '').trim();
  const toKey = lower(toUsername);
  let toUser = null;

  if (toKey) {
    toUser = store.getUser(toUsername);
    if (!toUser) {
      sendError(ws, 'User tujuan tidak ditemukan');
      return;
    }
    if (!me.friends.includes(toKey)) {
      sendError(ws, 'Kamu hanya bisa invite teman');
      return;
    }
  }

  const { slot, error } = getRelaySlotForHost(msg.port, session.key);
  if (error) {
    sendError(ws, error);
    return;
  }

  // If this host already owns another relay slot, release it first.
  for (const s of relaySlots.values()) {
    if (s !== slot && s.hostKey === session.key) {
      s.hostKey = null;
      for (const tunnelId of [...s.tunnels]) closeTunnel(tunnelId, false);
    }
  }

  slot.hostKey = session.key;
  const serverAddress = slot.publicAddress;

  send(ws, {
    type: 'host_and_invite',
    ok: true,
    port: slot.port,
    serverAddress,
    publicAddress: serverAddress
  });

  if (toUser) {
    const targetSession = onlineUsers.get(toKey);
    if (!targetSession) {
      send(ws, { type: 'error', message: `${toUser.username} sedang offline` });
      return;
    }
    send(targetSession.ws, {
      type: 'invite',
      fromUsername: me.username,
      serverAddress,
      ts: now()
    });
    send(ws, { type: 'info', message: `Undangan dikirim ke ${toUser.username} (${serverAddress})` });
  }
}

function handleTunnelFromHost(ws, session, type, msg) {
  if (type === 'tunnel_data') {
    const tunnelId = String(msg.tunnelId || '');
    const entry = tunnels.get(tunnelId);
    if (!entry) return;
    const slot = entry.slot;
    if (slot.hostKey !== session.key) return;
    if (!msg.data) return;
    try {
      entry.socket.write(Buffer.from(String(msg.data), 'base64'));
    } catch {
      closeTunnel(tunnelId, true);
    }
    return;
  }

  if (type === 'tunnel_close') {
    const tunnelId = String(msg.tunnelId || '');
    const entry = tunnels.get(tunnelId);
    if (!entry) return;
    if (entry.slot.hostKey !== session.key) return;
    closeTunnel(tunnelId, false);
  }
}

async function handleMessage(ws, raw) {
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
    await handleAuth(ws, msg);
    return;
  }

  const session = ws._zyconnect;
  if (!session) {
    sendError(ws, 'Belum autentikasi. Kirim pesan auth terlebih dahulu.');
    ws.close();
    return;
  }

  // keep username casing fresh
  const me = store.getUser(session.username);
  if (!me) {
    sendError(ws, 'Sesi tidak valid');
    ws.close();
    return;
  }
  session.username = me.username;
  session.key = lower(me.username);

  switch (type) {
    case 'refresh':
      handleRefresh(ws, session);
      break;
    case 'add_friend':
      await handleAddFriend(ws, session, msg);
      break;
    case 'respond_friend':
      await handleRespondFriend(ws, session, msg);
      break;
    case 'chat':
      await handleChat(ws, session, msg);
      break;
    case 'invite':
      handleInvite(ws, session, msg);
      break;
    case 'host_and_invite':
      handleHostAndInvite(ws, session, msg);
      break;
    case 'tunnel_data':
    case 'tunnel_close':
      handleTunnelFromHost(ws, session, type, msg);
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
    releaseHost(session.key);
    console.log(`[auth] ${session.username} offline`);
    broadcastSyncToFriends(session.username);
  }
}

async function main() {
  await store.init();
  startRelaySlots();

  const wss = new WebSocketServer({ port: PORT });

  wss.on('connection', (ws) => {
    ws._zyconnect = null;

    ws.on('message', (raw) => {
      handleMessage(ws, raw).catch((err) => {
        console.error('[protocol] Unhandled error:', err.message);
        sendError(ws, 'Terjadi kesalahan server');
      });
    });

    ws.on('close', () => handleDisconnect(ws));
    ws.on('error', () => handleDisconnect(ws));
  });

  wss.on('listening', () => {
    console.log(`[zyconnect-server] WebSocket listening on ws://0.0.0.0:${PORT}`);
    console.log(`[zyconnect-server] Storage mode: ${store.mode === 'mongo' ? 'MongoDB Atlas' : 'local db.json'}`);
    console.log(`[zyconnect-server] Public host: ${PUBLIC_HOST}`);
  });

  wss.on('error', (err) => {
    console.error('[zyconnect-server] Server error:', err.message);
  });

  const shutdown = async () => {
    for (const slot of relaySlots.values()) {
      for (const tunnelId of [...slot.tunnels]) closeTunnel(tunnelId, false);
      try {
        slot.server.close();
      } catch {}
    }
    try {
      wss.close();
    } catch {}
    await store.close();
    process.exit(0);
  };
  process.on('SIGINT', shutdown);
  process.on('SIGTERM', shutdown);
}

main().catch((err) => {
  console.error('[zyconnect-server] Fatal startup error:', err);
  process.exit(1);
});

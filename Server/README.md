# Zyconnect Server

Backend WebSocket ringan untuk Zyconnect (Node.js + `ws`) dengan penyimpanan MongoDB Atlas (fallback otomatis ke JSON lokal) dan dukungan multi-port TCP relay untuk deployment di **plugged.host**.

## Struktur

- `index.js` — WebSocket server, auth Ely.by, friend/chat/invite, MongoDB/JSON storage, TCP relay.
- `.env.example` — contoh konfigurasi environment.
- `.env` — konfigurasi aktual (JANGAN di-commit; sudah masuk `.gitignore`).
- `data/db.json` — penyimpanan fallback lokal saat `MONGODB_URI` kosong.

## Konfigurasi `.env`

Salin contoh lalu isi:

```bash
cd Server
cp .env.example .env
nano .env
```

| Variabel | Wajib | Default | Keterangan |
| --- | --- | --- | --- |
| `PORT` | Tidak | `25590` | Port utama WebSocket server. |
| `MONGODB_URI` | Tidak* | kosong | Connection string MongoDB Atlas. Jika kosong (atau koneksi gagal), server otomatis fallback ke `Server/data/db.json`. |
| `PUBLIC_HOST` | Ya (untuk relay/invite) | `localhost` | IP atau subdomain publik server, misalnya `node1.plugged.host`. Dipakai untuk alamat publik relay `<PUBLIC_HOST>:<port>`. |
| `RELAY_PORTS` | Tidak | kosong | Daftar port TCP relay tambahan dipisah koma, misalnya `25102,25103,25104`. Jika kosong, TCP relay nonaktif. |

Contoh `.env`:

```env
PORT=25590
MONGODB_URI=mongodb+srv://zyconnect:passwordKamu@cluster0.xxxxx.mongodb.net/?retryWrites=true&w=majority
PUBLIC_HOST=node1.plugged.host
RELAY_PORTS=25102,25103,25104
```

\* Jika `MONGODB_URI` diisi namun Atlas tidak bisa dihubungi (salah password/IP whitelist), server mencatat error lalu tetap berjalan dengan fallback JSON lokal.

### Menyiapkan MongoDB Atlas

1. Buat cluster gratis di [MongoDB Atlas](https://www.mongodb.com/atlas).
2. Buat database user (Database Access) dengan password kuat.
3. Buka **Network Access** → tambahkan IP server plugged.host, atau `0.0.0.0/0` jika IP hosting dinamis.
4. Klik **Connect → Drivers → Node.js**, salin connection string `mongodb+srv://...` ke `MONGODB_URI`. URL-encode karakter spesial di password (`@` → `%40`, `#` → `%23`, dll).
5. Database yang dipakai otomatis bernama `zyconnect` dengan collection:
   - `users`: `username`, `uuid`, `friends[]`, `pending[]`, `updatedAt`
   - `messages`: `from`, `to`, `message`, `timestamp`

Tidak perlu membuat collection secara manual; server membuatnya saat pertama kali dipakai.

## Menjalankan lokal

```bash
cd Server
npm install
npm start
```

Atau langsung dengan environment variable:

```bash
PORT=25590 PUBLIC_HOST=localhost RELAY_PORTS=25102,25103 npm start
```

Saat start, log akan menampilkan mode storage:

```text
[zyconnect-server] WebSocket listening on ws://0.0.0.0:25590
[zyconnect-server] Storage mode: MongoDB Atlas   # atau: local db.json
[zyconnect-server] Public host: localhost
[relay] TCP relay listening on 0.0.0.0:25102 (public: localhost:25102)
```

## Deployment ke plugged.host

1. Upload folder `Server/` (tanpa `node_modules/`) ke panel hosting, atau clone repository lalu masuk ke folder `Server`.
2. Di panel/file manager, salin `.env.example` menjadi `.env` lalu isi `PORT`, `MONGODB_URI`, `PUBLIC_HOST`, dan `RELAY_PORTS` sesuai alokasi hosting. Alternatif: isi variabel yang sama lewat menu **Environment Variables** di panel (nilai dari panel akan dibaca sebagai `process.env`).
3. Jalankan `npm install` (atau menu **Install Dependencies** di panel).
4. Atur startup command: `node index.js` (atau `npm start`).
5. Buka/forward port berikut di panel plugged.host agar bisa diakses publik:
   - `PORT` utama (default `25590`) untuk WebSocket.
   - Setiap port di `RELAY_PORTS` (`25102`, `25103`, `25104`, dst.) untuk TCP relay.
6. Server URL pada client mod di-hardcode di `ZyconnectConfig.java` ke `ws://sg1.plugged.host:20077` (tanpa membaca/membuat file `config/zyconnect.json`). Jika memakai host/port lain, ubah konstanta `SERVER_URL` di file tersebut lalu build ulang mod.
7. Pastikan `PUBLIC_HOST` sama dengan domain/IP publik yang meneruskan port relay, karena alamat invite yang dikirim ke teman berbentuk `<PUBLIC_HOST>:<relayPort>`.

## Protokol WebSocket (JSON)

Semua pesan memakai JSON object dengan field `type`.

### 1) Auth (wajib pertama)

Client -> Server:

```json
{
  "type": "auth",
  "username": "NamaPlayer",
  "uuid": "uuid-player",
  "accessToken": "ely_access_token"
}
```

Server -> Client (sukses):

```json
{
  "type": "auth_ok",
  "username": "NamaPlayer",
  "uuid": "uuid-player"
}
```

Server -> Client (gagal):

```json
{
  "type": "error",
  "message": "Ely.by verification failed"
}
```

Catatan: server memvalidasi token ke `POST https://authserver.ely.by/auth/validate`. Jika valid (HTTP 200/204), user ditandai online.

### 2) Sync daftar teman & pending

Server mengirim otomatis saat login berhasil, saat refresh diminta, saat status online/offline berubah, dan saat ada perubahan pertemanan.

Server -> Client:

```json
{
  "type": "sync",
  "username": "NamaPlayer",
  "friends": [
    { "username": "Alex", "online": true },
    { "username": "Bima", "online": false }
  ],
  "pending": [
    { "username": "Deni" }
  ]
}
```

Client -> Server (minta refresh manual):

```json
{ "type": "refresh" }
```

### 3) Tambah teman

Client -> Server:

```json
{ "type": "add_friend", "targetUsername": "Deni" }
```

Server -> Client (info/error):

```json
{ "type": "info", "message": "Permintaan pertemanan dikirim ke Deni" }
```

Jika target online, target juga menerima:

```json
{ "type": "friend_request", "fromUsername": "NamaPlayer" }
```

### 4) Terima / tolak permintaan teman

Client -> Server:

```json
{ "type": "respond_friend", "fromUsername": "Deni", "accept": true }
```

`accept: false` untuk menolak. Jika diterima, server memperbarui relasi teman dua arah dan mengirim `sync` ke kedua user (jika online).

### 5) Chat real-time

Client -> Server:

```json
{ "type": "chat", "toUsername": "Alex", "message": "Halo!" }
```

Server -> pengirim & penerima (jika online):

```json
{
  "type": "chat",
  "fromUsername": "NamaPlayer",
  "toUsername": "Alex",
  "message": "Halo!",
  "ts": 1730000000000
}
```

Catatan: chat hanya untuk teman. Di MongoDB pesan disimpan di collection `messages`; di mode fallback JSON disimpan sebagai riwayat singkat (maks 50 pesan per pasangan).

### 6) Invite game

Client -> Server:

```json
{ "type": "invite", "toUsername": "Alex", "serverAddress": "play.example.net:25565" }
```

Server -> target (jika online):

```json
{
  "type": "invite",
  "fromUsername": "NamaPlayer",
  "serverAddress": "play.example.net:25565",
  "ts": 1730000000000
}
```

Server -> pengirim:

```json
{ "type": "info", "message": "Undangan dikirim ke Alex" }
```

### 7) Multi-port TCP Relay (host & tunnel)

Aktif hanya jika `RELAY_PORTS` diisi. Setiap port menjadi slot tunnel TCP yang meneruskan koneksi masuk dari pemain lain ke Host aktif melalui WebSocket.

#### Registrasi Host + kirim invite (`host_and_invite`)

Client (Host) -> Server:

```json
{
  "type": "host_and_invite",
  "port": 25102,
  "toUsername": "Alex"
}
```

- `port` opsional; jika dihilangkan server memilih port relay yang masih kosong.
- `toUsername` opsional; jika diisi server mengirim event `invite` ke teman tersebut dengan alamat `<PUBLIC_HOST>:<port>`.

Server -> Host (konfirmasi):

```json
{
  "type": "host_and_invite",
  "ok": true,
  "port": 25102,
  "serverAddress": "node1.plugged.host:25102",
  "publicAddress": "node1.plugged.host:25102"
}
```

Jika `toUsername` diisi dan target online, server juga mengirim `invite` ke target dan `info` ke Host.

#### Koneksi masuk dari pemain lain (Server -> Host)

Saat ada koneksi TCP masuk ke `<PUBLIC_HOST>:<relayPort>`:

```json
{
  "type": "tunnel_open",
  "connId": "1",
  "port": 25102,
  "remoteAddress": "203.0.113.5:51234"
}
```

Data biner dari TCP dikirim sebagai base64:

```json
{ "type": "tunnel_data", "connId": "1", "data": "AQIDBA==" }
```

Saat koneksi TCP ditutup:

```json
{ "type": "tunnel_close", "connId": "1" }
```

#### Balasan Host (Host -> Server)

```json
{ "type": "tunnel_data", "connId": "1", "data": "AQIDBA==" }
```

```json
{ "type": "tunnel_close", "connId": "1" }
```

Server men-decode base64 dan menuliskannya kembali ke socket TCP pemain tujuan. Jika Host disconnect, seluruh tunnel dan slot miliknya otomatis dilepas.

### 8) Error / Info umum

```json
{ "type": "error", "message": "..." }
```

```json
{ "type": "info", "message": "..." }
```

```json
{ "type": "pong", "ts": 1730000000000 }
```

## Catatan implementasi

- Autentikasi Ely.by diverifikasi server-side (`/auth/validate`).
- Status online ditentukan dari koneksi WebSocket aktif (in-memory, tidak disimpan ke database).
- Seluruh format event lama (`auth`, `refresh`, `add_friend`, `respond_friend`, `chat`, `invite`, `sync`, `ping`/`pong`) tetap 100% kompatibel dengan client mod Zyconnect.
- `MONGODB_URI` kosong → fallback otomatis ke `Server/data/db.json`.
- `RELAY_PORTS` kosong → TCP relay tidak dijalankan.

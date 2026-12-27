# Zyconnect Server (Tahap 2)

Backend WebSocket ringan untuk Zyconnect (Node.js + `ws`).

## Menjalankan server

```bash
cd Server
npm install
npm start
```

- Default port: `25590`
- Custom port: `PORT=3000 npm start`
- Data disimpan di: `Server/data/db.json` (otomatis dibuat saat server jalan)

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

Catatan: chat hanya untuk teman; riwayat singkat disimpan di `db.json` (maks 50 pesan per pasangan).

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

### 7) Error / Info umum

```json
{ "type": "error", "message": "..." }
```

```json
{ "type": "info", "message": "..." }
```

## Catatan implementasi

- Autentikasi Ely.by diverifikasi server-side (`/auth/validate`).
- Status online ditentukan dari koneksi WebSocket aktif.
- Penyimpanan memakai file JSON sederhana (tanpa database eksternal) untuk tahap awal.

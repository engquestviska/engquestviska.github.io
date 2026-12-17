// Test copy of EngQuest on this laptop: the new site plus the real server code, on a made-up class
// that lives in memory. It cannot reach the real database. Closing it forgets everything.
// Run:  node scripts/dev-revamp.mjs            then open http://localhost:5180/student/
// Server code: ENGQUEST_SERVER, or the `revamp` copy of the Engquest-turso-lab repo.
import fs from 'node:fs';
import http from 'node:http';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const ROOT = path.dirname(path.dirname(fileURLToPath(import.meta.url)));
const PORT = Number(process.env.PORT) || 5180;
const SERVER = process.env.ENGQUEST_SERVER || findServer();
const load = (file) => import(pathToFileURL(path.join(SERVER, 'pilot', file)));

// Walks up from here to the folder that holds both repos.
function findServer() {
  for (let d = ROOT; d !== path.dirname(d); d = path.dirname(d)) {
    const at = path.join(d, 'Engquest-turso-lab', '.claude', 'worktrees', 'revamp');
    if (fs.existsSync(at)) return at;
  }
  throw new Error('Server code not found. Set ENGQUEST_SERVER to the Engquest-turso-lab folder.');
}

const { handleApi } = await load('router.mjs');
const { makeTestDb, seedTeacher } = await load('test/sqlite-db.mjs');
const { createClassAccounts, studentChangePassword } = await load('student-accounts.mjs');
const { seed } = await import('./dev-seed.mjs');

const db = makeTestDb();
const files = new Map();
const storage = { put: async (k, b) => { files.set(k, b); }, get: async (k) => files.get(k) || null, delete: async (k) => { files.delete(k); } };
const act = async (action, p) => {
  const r = await handleApi(db, { method: 'POST', pathname: '/exec', params: new URLSearchParams(), body: { action, ...p }, storage });
  if (r.data.error) throw new Error(action + ': ' + r.data.error);
  return r.data;
};
const { students, teacher } = await seed({ db, act, storage, seedTeacher, createClassAccounts, studentChangePassword });

const TYPES = { '.html': 'text/html', '.js': 'text/javascript', '.mjs': 'text/javascript', '.css': 'text/css', '.json': 'application/json', '.webmanifest': 'application/manifest+json', '.svg': 'image/svg+xml', '.jpg': 'image/jpeg', '.png': 'image/png' };

http.createServer(async (req, res) => {
  const url = new URL(req.url, 'http://localhost');
  const send = (status, type, body) => { res.writeHead(status, { 'Content-Type': type + '; charset=utf-8', 'Cache-Control': 'no-store' }); res.end(body); };
  try {
    if (url.pathname === '/test-students.json') return send(200, 'application/json', JSON.stringify(students));
    if (url.pathname === '/test-teacher.json') return send(200, 'application/json', JSON.stringify(teacher));
    if (url.pathname === '/exec') {
      let text = '';
      for await (const part of req) text += part;
      const r = await handleApi(db, { method: req.method, pathname: '/exec', params: url.searchParams, body: JSON.parse(text || '{}'), storage });
      return r.text !== undefined ? send(r.status, r.contentType, r.text) : send(r.status, 'application/json', JSON.stringify(r.data));
    }
    let file = path.join(ROOT, decodeURIComponent(url.pathname));
    if (file !== ROOT + path.sep && !file.startsWith(ROOT + path.sep)) return send(403, 'text/plain', 'No');
    if (fs.existsSync(file) && fs.statSync(file).isDirectory()) file = path.join(file, 'index.html');
    if (!fs.existsSync(file)) return send(404, 'text/plain', 'Not found');
    send(200, TYPES[path.extname(file)] || 'application/octet-stream', fs.readFileSync(file));
  } catch (e) { console.error(e); if (!res.headersSent) send(500, 'text/plain', 'Error'); }
// Only this laptop can open it.
}).listen(PORT, '127.0.0.1', () => console.log(`EngQuest test copy: http://localhost:${PORT}/student/`));

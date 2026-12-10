import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {randomBytes} from 'node:crypto';
import {initializeApp} from 'firebase-admin/app';
import {getAuth} from 'firebase-admin/auth';
import {FieldPath, Firestore, Timestamp} from '@google-cloud/firestore';
import {createCommunityTimelineStore, createCommunityTimelineHandler}
  from '../../firebase/qa-general/feed-community-timeline.mjs';

const projectId = 'demo-atrio-v11';
assert.equal(process.env.FIRESTORE_EMULATOR_HOST, '127.0.0.1:8089');
assert.equal(process.env.FIREBASE_AUTH_EMULATOR_HOST, '127.0.0.1:9099');
assert.ok(!process.env.GOOGLE_APPLICATION_CREDENTIALS && !process.env.FIREBASE_SERVICE_ACCOUNT_JSON);
const db = new Firestore({projectId});
const auth = getAuth(initializeApp({projectId}, 'qa-community-timeline'));
const handle = createCommunityTimelineHandler({
  enabled:true, verifyIdToken:auth.verifyIdToken.bind(auth),
  authorizedPage:createCommunityTimelineStore(db,{FieldPath,Timestamp}), cursorKey:randomBytes(32),
});
const http = createServer(async (req,res) => {
  try {
    if (req.method === 'GET' && req.url === '/ready') return res.writeHead(204).end();
    const out = await handle(new Request(new URL(req.url, 'http://127.0.0.1:8098'), {
      method:req.method, headers:req.headers,
    }));
    res.writeHead(out.status, Object.fromEntries(out.headers.entries())).end(await out.text());
  } catch { res.writeHead(503, {'Cache-Control':'no-store'}).end(); }
});
http.listen(8098, '127.0.0.1');

import { initializeApp, cert, applicationDefault } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { getStorage } from 'firebase-admin/storage';
import fs from 'fs';
import path from 'path';
import { fileURLToPath } from 'url';
import crypto from 'crypto';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

// Initialize Firebase Admin SDK
const serviceAccountPath = process.env.SERVICE_ACCOUNT;
let appOptions = {};

if (serviceAccountPath) {
  console.log(`Using service account file: ${serviceAccountPath}`);
  const serviceAccount = JSON.parse(fs.readFileSync(serviceAccountPath, 'utf8'));
  appOptions = {
    credential: cert(serviceAccount)
  };
} else {
  console.log('SERVICE_ACCOUNT not set. Falling back to applicationDefault() with projectId: logit-mp-1109');
  appOptions = {
    credential: applicationDefault(),
    projectId: 'logit-mp-1109'
  };
}

initializeApp(appOptions);
const db = getFirestore();
const storage = getStorage();
const bucket = storage.bucket('logit-mp-1109.firebasestorage.app');

// Read input data files relative to seed script directory
const usersPath = path.join(__dirname, 'users.json');
const followsPath = path.join(__dirname, 'follows.json');
const logsPath = path.join(__dirname, 'logs.json');

const users = JSON.parse(fs.readFileSync(usersPath, 'utf8'));
const follows = JSON.parse(fs.readFileSync(followsPath, 'utf8'));
const logs = JSON.parse(fs.readFileSync(logsPath, 'utf8'));

async function seed() {
  let batch = db.batch();
  let count = 0;

  async function commitIfNeeded() {
    count++;
    if (count % 400 === 0) {
      await batch.commit();
      batch = db.batch();
    }
  }

  // 1. Write users/{id}
  console.log(`Seeding ${users.length} users...`);
  for (const user of users) {
    const userRef = db.collection('users').doc(user.id);
    batch.set(userRef, {
      id: user.id,
      username: user.username,
      displayName: user.displayName,
      bio: user.bio || ''
    });
    await commitIfNeeded();
  }

  // 2. Write follows/{followerId}_{followeeId}
  console.log(`Seeding ${follows.length} follows...`);
  for (const follow of follows) {
    const docId = `${follow.followerId}_${follow.followeeId}`;
    const followRef = db.collection('follows').doc(docId);
    batch.set(followRef, {
      followerId: follow.followerId,
      followeeId: follow.followeeId
    });
    await commitIfNeeded();
  }

  // 3. Write logs/{id}
  console.log(`Seeding ${logs.length} logs and uploading photos...`);
  for (const log of logs) {
    const logRef = db.collection('logs').doc(log.id);
    const spots = [];

    for (const spot of (log.spots || [])) {
      let photoUrl = spot.photoUrl && spot.photoUrl.trim() !== '' ? spot.photoUrl : null;
      const localPhotoPath = path.join(__dirname, 'photos', log.id, `${spot.id}.jpg`);

      if (fs.existsSync(localPhotoPath)) {
        const destination = `photos/seed/${log.id}/${spot.id}.jpg`;
        const token = crypto.randomUUID();
        console.log(`Uploading photo: ${destination}`);
        await bucket.upload(localPhotoPath, {
          destination: destination,
          metadata: {
            contentType: 'image/jpeg',
            metadata: {
              firebaseStorageDownloadTokens: token
            }
          }
        });
        const encodedPath = encodeURIComponent(destination);
        photoUrl = `https://firebasestorage.googleapis.com/v0/b/logit-mp-1109.firebasestorage.app/o/${encodedPath}?alt=media&token=${token}`;
      }

      spots.push({
        id: spot.id,
        title: spot.title,
        location: {
          lat: spot.location.lat,
          lng: spot.location.lng
        },
        time: spot.time,
        photoUrl: photoUrl,
        type: spot.type || null,
        note: spot.note || null
      });
    }

    const logData = {
      id: log.id,
      authorId: log.authorId,
      authorName: log.authorName,
      title: log.title,
      caption: log.caption || '',
      tags: log.tags || [],
      countryCode: log.countryCode || '',
      area: log.area || '',
      route: (log.route || []).map(r => ({ lat: r.lat, lng: r.lng })),
      segments: (log.segments || []).map(s => ({ from: s.from, to: s.to, mode: s.mode })),
      spots: spots,
      startedAt: log.startedAt,
      endedAt: log.endedAt,
      distanceMeters: log.distanceMeters,
      visibility: log.visibility,
      saveCount: log.saveCount,
      createdAt: log.createdAt
    };

    batch.set(logRef, logData);
    await commitIfNeeded();
  }

  if (count % 400 !== 0) {
    await batch.commit();
  }
  console.log(`Successfully seeded ${count} documents into Firestore!`);
}

seed().catch(err => {
  console.error('Error seeding Firestore:', err);
  process.exit(1);
});

# Firestore Seed Tool

This tool seeds `users.json`, `follows.json`, and `logs.json` into Firestore.

## Setup

Navigate to the `tools/seed` directory and install dependencies:

```bash
cd tools/seed
npm install
```

## Fetching Spot Photos

To fetch Wikimedia Commons photos for seed spots and generate attribution credits (`photos/credits.json` and `PHOTO_CREDITS.md`):

```bash
python3 fetch_photos.py [--only log_02,log_33]
```

This downloads suitable CC0, Public domain, CC BY, or CC BY-SA JPEG images (at least 800px wide) into `photos/{log id}/{spot id}.jpg`.

## Running the Seed Script

### Option 1: Using a Service Account JSON File

Set the `SERVICE_ACCOUNT` environment variable to the path of your service account key file:

```bash
SERVICE_ACCOUNT=/path/to/service-account.json node seed.mjs
```

### Option 2: Using Application Default Credentials

Authenticate using `gcloud` and run the script (defaults to project `logit-mp-1109`):

```bash
gcloud auth application-default login
node seed.mjs
```

> **Note:** During seeding, `seed.mjs` automatically uploads each local photo in `photos/` to Firebase Storage under `photos/seed/{log id}/{spot id}.jpg` in the default bucket (`logit-mp-1109.firebasestorage.app`), attaches a `firebaseStorageDownloadTokens` metadata token, and sets the spot's `photoUrl`. The script uses `.set()` with explicit document IDs, making it idempotent (safe to run multiple times without creating duplicates).

## Fixing Log Routes

To reorder log spots using nearest-neighbor and fetch walking routes from OSRM, run:

```bash
python3 fix_routes.py [--only log_02,log_33]
```

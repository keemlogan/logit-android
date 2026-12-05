# Firestore Seed Tool

This tool seeds `users.json`, `follows.json`, and `logs.json` into Firestore.

## Setup

Navigate to the `tools/seed` directory and install dependencies:

```bash
cd tools/seed
npm install
```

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

> **Note:** The script uses `.set()` with explicit document IDs, making it idempotent (safe to run multiple times without creating duplicates).

## Fixing Log Routes

To reorder log spots using nearest-neighbor and fetch walking routes from OSRM, run:

```bash
python3 fix_routes.py
```

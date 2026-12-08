# PLAYHUB Backend Server

Production-ready Node.js Express backend for **PLAYHUB**. Handles all privileged server-side security, APK verification, ImageKit upload signatures, signed downloads, and Firebase Admin RBAC operations.

## API Endpoints

- `GET /` & `GET /health`: Service status & Firestore/ImageKit/Storage readiness probe.
- `GET /api/apps`: Public storefront listing of `APPROVED` & `published` apps (`?type=APP|GAME`, `?categoryId=...`).
- `GET|POST /api/imagekit/auth`: Issues short-lived `{ token, expire, signature }` using `IMAGEKIT_PRIVATE_KEY` for authenticated developers, admins, or new developer avatars.
- `POST /api/developers/register`: Server-validated developer studio registration (enforces `PENDING_REVIEW`).
- `POST /api/apk/upload`: Multipart APK upload (`apk` field), verifies ZIP signature + `AndroidManifest.xml` presence + SHA-256 checksum + packageName + versionCode, persists to Firebase Storage/local disk, writes audit log.
- `GET /api/apk/download/:appId/:versionId`: Verifies app & version are approved/published, increments download counter, issues 5-minute HMAC-SHA256 signed URL.
- `GET /api/apk/file?token=...`: Verifies signed download token and streams verified APK with `X-Checksum-Sha256`.
- `POST /api/admin/roles`: Admin-only custom claims + `/users/{uid}` + `/admins/{uid}` provisioning.
- `POST /api/admin/developers/:developerUid/review`: Admin-only approve/reject developer with user notification + audit log.
- `POST /api/admin/apps/:appId/review`: Admin-only approve/publish/reject/unpublish app + version + developer notification + audit log.
- `GET /api/admin/audit-logs`: Admin-only immutable security audit log query.

## Local Run & Test

```bash
cd backend
npm install
npm test
```

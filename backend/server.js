const crypto = require("node:crypto");
const fs = require("node:fs");
const path = require("node:path");
const express = require("express");
const multer = require("multer");
const admin = require("firebase-admin");
const { getFirestore } = require("firebase-admin/firestore");
const {
  isSafeId,
  isValidPackageName,
  resolveConfinedApkPath,
  verifyApkBufferSignature,
  generateImageKitAuthParams,
  createSignedDownloadToken,
  verifySignedDownloadToken,
  parseServiceAccountFromEnv,
} = require("./security");

const PORT = parseInt(process.env.PORT || "8080", 10);
const FIRESTORE_DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-playhub-2f42bd26-8cc3-47d5-bac4-cf113cef862e";
const PRIMARY_ADMIN_EMAIL =
  process.env.PRIMARY_ADMIN_EMAIL || "dominuz83@gmail.com";
const FIREBASE_STORAGE_BUCKET =
  process.env.FIREBASE_STORAGE_BUCKET ||
  "gen-lang-client-0285210761.firebasestorage.app";
const USE_FIREBASE_STORAGE = process.env.USE_FIREBASE_STORAGE === "true";
const APK_STORAGE_ROOT = path.resolve(
  process.env.APK_STORAGE_DIR || path.join(__dirname, "storage", "apks")
);
const ALLOWED_ORIGINS = new Set(
  (process.env.ALLOWED_ORIGINS || "")
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean)
);
const DOWNLOAD_SIGNING_SECRET =
  (process.env.DOWNLOAD_SIGNING_SECRET || "").trim() ||
  crypto.randomBytes(32).toString("hex");

function createRateLimiter({ windowMs = 60_000, maxRequests = 60 } = {}) {
  const buckets = new Map();
  return (req, res, next) => {
    const key = (req.user && req.user.uid) || req.ip || "anon";
    const now = Date.now();
    const entry = buckets.get(key) || { count: 0, resetAt: now + windowMs };
    if (now > entry.resetAt) {
      entry.count = 0;
      entry.resetAt = now + windowMs;
    }
    entry.count += 1;
    buckets.set(key, entry);
    if (entry.count > maxRequests) {
      return res.status(429).json({ error: "Rate limit exceeded" });
    }
    return next();
  };
}

function initializeFirebaseAdminIfNeeded() {
  if (admin.apps.length > 0) return;
  const serviceAccount = parseServiceAccountFromEnv(
    process.env.FIREBASE_SERVICE_ACCOUNT_JSON
  );
  const options = {
    storageBucket: FIREBASE_STORAGE_BUCKET,
  };
  if (serviceAccount) {
    options.credential = admin.credential.cert(serviceAccount);
  }
  admin.initializeApp(options);
}

function createApp({
  dbOverride = null,
  authOverride = null,
  bucketOverride = null,
  downloadSecret = DOWNLOAD_SIGNING_SECRET,
} = {}) {
  const app = express();
  app.set("trust proxy", 1);
  app.use(express.json({ limit: "1mb" }));

  // Baseline security & cache headers
  app.use((req, res, next) => {
    res.setHeader("X-Content-Type-Options", "nosniff");
    res.setHeader("X-Frame-Options", "DENY");
    res.setHeader("Referrer-Policy", "no-referrer");

    const origin = req.headers.origin;
    if (origin && ALLOWED_ORIGINS.has(origin)) {
      res.setHeader("Access-Control-Allow-Origin", origin);
      res.setHeader("Vary", "Origin");
      res.setHeader("Access-Control-Allow-Headers", "Authorization, Content-Type");
      res.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
    }
    if (req.method === "OPTIONS") {
      return res.status(204).end();
    }
    return next();
  });

  if (!dbOverride || !authOverride) {
    initializeFirebaseAdminIfNeeded();
  }
  const db = dbOverride || getFirestore(FIRESTORE_DATABASE_ID);
  const auth = authOverride || admin.auth();
  const storageBucket =
    bucketOverride ||
    (USE_FIREBASE_STORAGE && admin.apps.length > 0
      ? admin.storage().bucket(FIREBASE_STORAGE_BUCKET)
      : null);

  async function requireFirebaseAuth(req, res, next) {
    try {
      const header = req.headers.authorization || "";
      if (!header.startsWith("Bearer ")) {
        return res.status(401).json({ error: "Missing Bearer token" });
      }
      const idToken = header.slice(7).trim();
      const decoded = await auth.verifyIdToken(idToken);
      const userSnap = await db.collection("users").doc(decoded.uid).get();
      if (userSnap.exists && userSnap.data()?.suspended === true) {
        return res.status(403).json({ error: "Account suspended" });
      }
      req.user = decoded;
      return next();
    } catch {
      return res.status(401).json({ error: "Invalid Firebase ID token" });
    }
  }

  async function isCallerAdmin(user) {
    if (!user) return false;
    if (
      user.email &&
      user.email_verified === true &&
      user.email.toLowerCase() === PRIMARY_ADMIN_EMAIL.toLowerCase()
    ) {
      return true;
    }
    if (user.admin === true) return true;
    const snap = await db.collection("admins").doc(user.uid).get();
    return snap.exists;
  }

  async function writeAuditLog({
    actorUid,
    actorRole,
    action,
    targetCollection,
    targetId,
    details,
  }) {
    const logRef = db.collection("auditLogs").doc();
    await logRef.set({
      actorUid,
      actorRole,
      action,
      targetCollection,
      targetId,
      details: String(details).slice(0, 1000),
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  }

  async function sendUserNotification(targetUid, titleEn, bodyEn, appId = null) {
    const ref = db
      .collection("users")
      .doc(targetUid)
      .collection("notifications")
      .doc();
    await ref.set({
      titleEn,
      titleBn: titleEn,
      titleHi: titleEn,
      bodyEn,
      bodyBn: bodyEn,
      bodyHi: bodyEn,
      appId,
      timeLabel: "Just now",
      unread: true,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  }

  const upload = multer({
    storage: multer.memoryStorage(),
    limits: { fileSize: 150 * 1024 * 1024 },
  });

  const apiLimiter = createRateLimiter({ windowMs: 60_000, maxRequests: 90 });
  const uploadLimiter = createRateLimiter({ windowMs: 60_000, maxRequests: 15 });

  app.get("/", (_req, res) => {
    res.json({
      service: "playhub-backend",
      status: "running",
      health: "/health",
    });
  });

  app.get("/health", async (_req, res) => {
    let firestoreOk = false;
    try {
      await db.collection("categories").limit(1).get();
      firestoreOk = true;
    } catch {
      firestoreOk = false;
    }
    res.json({
      ok: true,
      service: "playhub-backend",
      firestoreConnected: firestoreOk,
      firestoreDatabaseId: FIRESTORE_DATABASE_ID,
      imageKitConfigured: Boolean(process.env.IMAGEKIT_PRIVATE_KEY),
      storageMode: storageBucket ? "firebase_storage+local_cache" : "local_disk",
      timestamp: new Date().toISOString(),
    });
  });

  // Public Storefront Read: only approved and published apps
  app.get("/api/apps", apiLimiter, async (req, res) => {
    try {
      const limitCount = Math.min(Math.max(parseInt(req.query.limit || "50", 10) || 50, 1), 100);
      let query = db
        .collection("apps")
        .where("published", "==", true)
        .where("approvalStatus", "==", "APPROVED");

      if (req.query.type === "APP" || req.query.type === "GAME") {
        query = query.where("appType", "==", req.query.type);
      }
      if (typeof req.query.categoryId === "string" && isSafeId(req.query.categoryId)) {
        query = query.where("categoryId", "==", req.query.categoryId);
      }

      const snap = await query.limit(limitCount).get();
      const apps = snap.docs.map((doc) => ({ id: doc.id, ...doc.data() }));
      return res.json({ count: apps.length, apps });
    } catch (err) {
      return res.status(500).json({ error: err.message || "Failed to fetch catalog" });
    }
  });

  // PHASE F: Secure ImageKit authentication signature endpoint (POST & GET)
  async function handleImageKitAuth(req, res) {
    try {
      res.setHeader("Cache-Control", "no-store");
      const uid = req.user.uid;
      const folder = String(
        req.body?.folder || req.query?.folder || ""
      ).trim();
      const adminCaller = await isCallerAdmin(req.user);
      const devDoc = await db.collection("developers").doc(uid).get();
      const isRegisteredDev =
        devDoc.exists &&
        ["PENDING_REVIEW", "APPROVED"].includes(devDoc.data()?.approvalStatus);
      const isInitialAvatarUpload = folder === "/playhub/developers";

      if (!adminCaller && !isRegisteredDev && !isInitialAvatarUpload) {
        return res.status(403).json({
          error: "Developer registration or admin role required for app media uploads",
        });
      }

      const authParams = generateImageKitAuthParams(
        process.env.IMAGEKIT_PRIVATE_KEY
      );
      return res.json({
        ...authParams,
        publicKey: process.env.IMAGEKIT_PUBLIC_KEY || undefined,
        urlEndpoint: process.env.IMAGEKIT_URL_ENDPOINT || undefined,
      });
    } catch (err) {
      return res.status(500).json({ error: err.message || "Auth generation failed" });
    }
  }

  app.post("/api/imagekit/auth", requireFirebaseAuth, apiLimiter, handleImageKitAuth);
  app.get("/api/imagekit/auth", requireFirebaseAuth, apiLimiter, handleImageKitAuth);

  // PHASE B: Server-validated Developer Registration
  app.post(
    "/api/developers/register",
    requireFirebaseAuth,
    apiLimiter,
    async (req, res) => {
      try {
        const uid = req.user.uid;
        const { fullName, developerName, email, contactInfo, profileImageUrl } =
          req.body || {};
        if (
          typeof fullName !== "string" ||
          fullName.trim().length < 2 ||
          typeof developerName !== "string" ||
          developerName.trim().length < 2 ||
          typeof contactInfo !== "string" ||
          contactInfo.trim().length < 3
        ) {
          return res.status(400).json({
            error: "fullName, developerName, and contactInfo are required",
          });
        }

        const devRef = db.collection("developers").doc(uid);
        const existing = await devRef.get();
        const existingStatus = existing.exists ? existing.data()?.approvalStatus : null;
        const preserveApproved = existingStatus === "APPROVED";

        await devRef.set(
          {
            uid,
            fullName: fullName.trim().slice(0, 120),
            developerName: developerName.trim().slice(0, 120),
            email: String(email || req.user.email || "").trim().slice(0, 160),
            profileImageUrl: String(profileImageUrl || "").trim().slice(0, 500),
            contactInfo: contactInfo.trim().slice(0, 200),
            accountStatus: preserveApproved ? "ACTIVE" : "PENDING",
            approvalStatus: preserveApproved ? "APPROVED" : "PENDING_REVIEW",
            rejectionReason: "",
            updatedAt: admin.firestore.FieldValue.serverTimestamp(),
            ...(existing.exists
              ? {}
              : { createdAt: admin.firestore.FieldValue.serverTimestamp(), totalViews: 0 }),
          },
          { merge: true }
        );

        await writeAuditLog({
          actorUid: uid,
          actorRole: preserveApproved ? "developer" : "user",
          action: "REGISTER_DEVELOPER",
          targetCollection: "developers",
          targetId: uid,
          details: `Developer studio '${developerName.trim()}' submitted`,
        });

        return res.json({
          ok: true,
          uid,
          approvalStatus: preserveApproved ? "APPROVED" : "PENDING_REVIEW",
        });
      } catch (err) {
        return res.status(500).json({ error: err.message || "Registration failed" });
      }
    }
  );

  // PHASE B & E: Secure APK upload, ZIP/AndroidManifest check, SHA-256 verification, version validation
  app.post(
    "/api/apk/upload",
    requireFirebaseAuth,
    uploadLimiter,
    upload.single("apk"),
    async (req, res) => {
      try {
        const uid = req.user.uid;
        const {
          appId,
          versionId,
          packageName,
          versionName,
          versionCode,
          expectedSha256,
        } = req.body || {};

        if (!isSafeId(appId) || !isSafeId(versionId)) {
          return res.status(400).json({ error: "Invalid appId or versionId" });
        }
        if (!isValidPackageName(packageName)) {
          return res.status(400).json({ error: "Invalid Android packageName" });
        }
        const parsedCode = parseInt(versionCode, 10);
        if (!Number.isInteger(parsedCode) || parsedCode < 1) {
          return res.status(400).json({ error: "Invalid versionCode" });
        }
        if (!req.file || !req.file.buffer) {
          return res.status(400).json({ error: "Missing APK binary file" });
        }

        const adminCaller = await isCallerAdmin(req.user);
        const devDoc = await db.collection("developers").doc(uid).get();
        const isApprovedDev =
          devDoc.exists &&
          devDoc.data()?.approvalStatus === "APPROVED" &&
          devDoc.data()?.accountStatus === "ACTIVE";
        if (!adminCaller && !isApprovedDev) {
          return res.status(403).json({ error: "Approved developer account required" });
        }

        const appRef = db.collection("apps").doc(appId);
        const appSnap = await appRef.get();
        if (appSnap.exists) {
          const existingApp = appSnap.data();
          if (!adminCaller && existingApp.developerUid !== uid) {
            return res.status(403).json({ error: "App owned by another developer" });
          }
          if (existingApp.packageName !== packageName) {
            return res.status(400).json({
              error: `Package mismatch: expected ${existingApp.packageName}`,
            });
          }
          if (
            parsedCode <= (existingApp.currentVersionCode || 0) &&
            existingApp.published
          ) {
            return res.status(400).json({
              error: "New versionCode must be greater than published versionCode",
            });
          }
        }

        const sigCheck = verifyApkBufferSignature(req.file.buffer, expectedSha256, {
          requireAndroidManifest: true,
        });
        if (!sigCheck.valid) {
          return res.status(400).json({ error: sigCheck.reason });
        }

        const storageRelPath = `apks/${appId}/${versionId}.apk`;
        const targetPath = resolveConfinedApkPath(APK_STORAGE_ROOT, appId, versionId);
        await fs.promises.mkdir(path.dirname(targetPath), { recursive: true });
        await fs.promises.writeFile(targetPath, req.file.buffer);

        if (storageBucket) {
          await storageBucket.file(storageRelPath).save(req.file.buffer, {
            contentType: "application/vnd.android.package-archive",
            metadata: {
              metadata: {
                appId,
                versionId,
                packageName,
                sha256: sigCheck.computedSha256,
              },
            },
          });
        }

        const downloadPath = `/api/apk/download/${appId}/${versionId}`;
        await writeAuditLog({
          actorUid: uid,
          actorRole: adminCaller ? "admin" : "developer",
          action: "UPLOAD_APK_BINARY",
          targetCollection: "apps",
          targetId: appId,
          details: `Uploaded ${packageName} v${versionName || parsedCode} (${req.file.size} bytes, sha256=${sigCheck.computedSha256.slice(0, 16)})`,
        });

        return res.json({
          ok: true,
          appId,
          versionId,
          packageName,
          versionCode: parsedCode,
          fileSizeBytes: req.file.size,
          sha256Checksum: sigCheck.computedSha256,
          apkStoragePath: storageRelPath,
          downloadEndpoint: downloadPath,
        });
      } catch (err) {
        return res.status(500).json({ error: err.message || "APK upload failed" });
      }
    }
  );

  // PHASE D & E: Authorize download of approved & published APK and issue short-lived signed URL
  app.get(
    "/api/apk/download/:appId/:versionId",
    requireFirebaseAuth,
    apiLimiter,
    async (req, res) => {
      try {
        const { appId, versionId } = req.params;
        if (!isSafeId(appId) || !isSafeId(versionId)) {
          return res.status(400).json({ error: "Invalid appId or versionId" });
        }
        const appSnap = await db.collection("apps").doc(appId).get();
        if (!appSnap.exists) {
          return res.status(404).json({ error: "App not found" });
        }
        const appData = appSnap.data();
        const adminCaller = await isCallerAdmin(req.user);
        const isOwner = appData.developerUid === req.user.uid;
        if (
          !adminCaller &&
          !isOwner &&
          !(appData.published === true && appData.approvalStatus === "APPROVED")
        ) {
          return res.status(403).json({ error: "App is not approved for download" });
        }

        const versionSnap = await db
          .collection("apps")
          .doc(appId)
          .collection("versions")
          .doc(versionId)
          .get();
        if (!versionSnap.exists) {
          return res.status(404).json({ error: "Version not found" });
        }
        const versionData = versionSnap.data();
        if (!adminCaller && !isOwner && versionData.approvedAndPublished !== true) {
          return res
            .status(403)
            .json({ error: "Version is not approved for public download" });
        }

        const token = createSignedDownloadToken(
          {
            uid: req.user.uid,
            appId,
            versionId,
            sha256: versionData.sha256Checksum || "",
            exp: Date.now() + 5 * 60_000,
          },
          downloadSecret
        );

        await db
          .collection("apps")
          .doc(appId)
          .update({
            downloadCountNumeric: admin.firestore.FieldValue.increment(1),
            updatedAt: admin.firestore.FieldValue.serverTimestamp(),
          });

        return res.json({
          signedUrl: `/api/apk/file?token=${encodeURIComponent(token)}`,
          sha256Checksum: versionData.sha256Checksum,
          fileSizeBytes: versionData.fileSizeBytes,
          expiresInSeconds: 300,
        });
      } catch (err) {
        return res
          .status(500)
          .json({ error: err.message || "Download authorization failed" });
      }
    }
  );

  app.get("/api/apk/file", apiLimiter, async (req, res) => {
    try {
      const payload = verifySignedDownloadToken(
        String(req.query.token || ""),
        downloadSecret
      );
      if (!payload) {
        return res.status(403).json({ error: "Invalid or expired download token" });
      }
      const targetPath = resolveConfinedApkPath(
        APK_STORAGE_ROOT,
        payload.appId,
        payload.versionId
      );

      res.setHeader("Content-Type", "application/vnd.android.package-archive");
      if (payload.sha256) {
        res.setHeader("X-Checksum-Sha256", payload.sha256);
      }
      res.setHeader(
        "Content-Disposition",
        `attachment; filename="${payload.appId}-${payload.versionId}.apk"`
      );

      if (fs.existsSync(targetPath)) {
        return fs.createReadStream(targetPath).pipe(res);
      }

      if (storageBucket) {
        const storageRelPath = `apks/${payload.appId}/${payload.versionId}.apk`;
        const file = storageBucket.file(storageRelPath);
        const [exists] = await file.exists();
        if (exists) {
          return file.createReadStream().pipe(res);
        }
      }

      return res.status(404).json({ error: "APK binary not present in storage" });
    } catch (err) {
      return res.status(500).json({ error: err.message || "File stream error" });
    }
  });

  // PHASE A, C & E: Admin Role Provisioning
  app.post(
    "/api/admin/roles",
    requireFirebaseAuth,
    apiLimiter,
    async (req, res) => {
      try {
        if (!(await isCallerAdmin(req.user))) {
          return res.status(403).json({ error: "Admin privilege required" });
        }
        const { targetUid, role } = req.body || {};
        if (!isSafeId(targetUid) || !["user", "developer", "admin"].includes(role)) {
          return res.status(400).json({ error: "Invalid targetUid or role" });
        }
        await auth.setCustomUserClaims(targetUid, {
          role,
          admin: role === "admin",
        });
        await db.collection("users").doc(targetUid).set(
          {
            role,
            updatedAt: admin.firestore.FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
        if (role === "admin") {
          await db.collection("admins").doc(targetUid).set({ active: true });
        } else {
          await db.collection("admins").doc(targetUid).delete();
        }
        await writeAuditLog({
          actorUid: req.user.uid,
          actorRole: "admin",
          action: "SET_USER_ROLE",
          targetCollection: "users",
          targetId: targetUid,
          details: `Role updated to ${role}`,
        });
        return res.json({ ok: true, targetUid, role });
      } catch (err) {
        return res.status(500).json({ error: err.message || "Role provisioning failed" });
      }
    }
  );

  // PHASE C: Admin Developer Approval / Rejection
  app.post(
    "/api/admin/developers/:developerUid/review",
    requireFirebaseAuth,
    apiLimiter,
    async (req, res) => {
      try {
        if (!(await isCallerAdmin(req.user))) {
          return res.status(403).json({ error: "Admin privilege required" });
        }
        const { developerUid } = req.params;
        if (!isSafeId(developerUid)) {
          return res.status(400).json({ error: "Invalid developerUid" });
        }
        const { decision, reason } = req.body || {};
        if (!["APPROVE", "REJECT"].includes(decision)) {
          return res.status(400).json({ error: "decision must be APPROVE or REJECT" });
        }
        if (decision === "REJECT" && (!reason || String(reason).trim().length < 4)) {
          return res.status(400).json({ error: "Rejection reason is required" });
        }

        const devRef = db.collection("developers").doc(developerUid);
        const devSnap = await devRef.get();
        if (!devSnap.exists) {
          return res.status(404).json({ error: "Developer profile not found" });
        }
        const approved = decision === "APPROVE";
        await devRef.update({
          approvalStatus: approved ? "APPROVED" : "REJECTED",
          accountStatus: approved ? "ACTIVE" : "SUSPENDED",
          rejectionReason: approved ? "" : String(reason).trim(),
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        });

        if (approved) {
          await auth.setCustomUserClaims(developerUid, {
            role: "developer",
            admin: false,
          });
          await db.collection("users").doc(developerUid).set(
            {
              role: "developer",
              updatedAt: admin.firestore.FieldValue.serverTimestamp(),
            },
            { merge: true }
          );
        }

        await sendUserNotification(
          developerUid,
          approved ? "Developer Account Approved" : "Developer Application Rejected",
          approved
            ? "Your PLAYHUB Developer Console is now active. You can upload APKs and publish apps."
            : `Reason: ${String(reason).trim()}`
        );

        await writeAuditLog({
          actorUid: req.user.uid,
          actorRole: "admin",
          action: approved ? "APPROVE_DEVELOPER" : "REJECT_DEVELOPER",
          targetCollection: "developers",
          targetId: developerUid,
          details: approved ? "Developer approved" : `Rejected: ${String(reason).trim()}`,
        });

        return res.json({ ok: true, developerUid, decision });
      } catch (err) {
        return res.status(500).json({ error: err.message || "Developer review failed" });
      }
    }
  );

  // PHASE C: Admin App Approval / Publishing / Rejection
  app.post(
    "/api/admin/apps/:appId/review",
    requireFirebaseAuth,
    apiLimiter,
    async (req, res) => {
      try {
        if (!(await isCallerAdmin(req.user))) {
          return res.status(403).json({ error: "Admin privilege required" });
        }
        const { appId } = req.params;
        if (!isSafeId(appId)) {
          return res.status(400).json({ error: "Invalid appId" });
        }
        const { decision, reason, versionId } = req.body || {};
        if (!["APPROVE_PUBLISH", "REJECT", "UNPUBLISH"].includes(decision)) {
          return res.status(400).json({
            error: "decision must be APPROVE_PUBLISH, REJECT, or UNPUBLISH",
          });
        }
        if (decision === "REJECT" && (!reason || String(reason).trim().length < 4)) {
          return res.status(400).json({ error: "Rejection reason is required" });
        }

        const appRef = db.collection("apps").doc(appId);
        const appSnap = await appRef.get();
        if (!appSnap.exists) {
          return res.status(404).json({ error: "App not found" });
        }
        const appData = appSnap.data();

        const updates = {
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        };
        if (decision === "APPROVE_PUBLISH") {
          updates.approvalStatus = "APPROVED";
          updates.published = true;
          updates.rejectionReason = "";
        } else if (decision === "REJECT") {
          updates.approvalStatus = "REJECTED";
          updates.published = false;
          updates.rejectionReason = String(reason).trim();
        } else {
          updates.published = false;
        }
        await appRef.update(updates);

        if (versionId && isSafeId(versionId)) {
          await appRef
            .collection("versions")
            .doc(versionId)
            .update({
              approvedAndPublished: decision === "APPROVE_PUBLISH",
              securityStatus: decision === "REJECT" ? "FAILED" : "PASSED",
              ...(decision === "REJECT" ? { rejectionReason: String(reason).trim() } : {}),
            });
        }

        if (appData.developerUid) {
          await sendUserNotification(
            appData.developerUid,
            decision === "APPROVE_PUBLISH"
              ? `${appData.name || "App"} Published!`
              : `Update for ${appData.name || "App"}`,
            decision === "APPROVE_PUBLISH"
              ? "Your application has passed security verification and is live on PLAYHUB."
              : decision === "REJECT"
                ? `Rejected: ${String(reason).trim()}`
                : "Your application was unpublished by an administrator.",
            appId
          );
        }

        await writeAuditLog({
          actorUid: req.user.uid,
          actorRole: "admin",
          action: decision,
          targetCollection: "apps",
          targetId: appId,
          details:
            decision === "REJECT"
              ? `Rejected: ${String(reason).trim()}`
              : `App status changed (${decision})`,
        });

        return res.json({ ok: true, appId, decision });
      } catch (err) {
        return res.status(500).json({ error: err.message || "App review failed" });
      }
    }
  );

  // PHASE C & E: Admin Audit Logs Read
  app.get(
    "/api/admin/audit-logs",
    requireFirebaseAuth,
    apiLimiter,
    async (req, res) => {
      try {
        if (!(await isCallerAdmin(req.user))) {
          return res.status(403).json({ error: "Admin privilege required" });
        }
        const limitCount = Math.min(Math.max(parseInt(req.query.limit || "50", 10) || 50, 1), 200);
        const snap = await db
          .collection("auditLogs")
          .orderBy("createdAt", "desc")
          .limit(limitCount)
          .get();
        return res.json({
          logs: snap.docs.map((doc) => ({ id: doc.id, ...doc.data() })),
        });
      } catch (err) {
        return res.status(500).json({ error: err.message || "Failed to read audit logs" });
      }
    }
  );

  // Clean JSON error handler (prevents Multer size errors returning HTML)
  app.use((err, _req, res, _next) => {
    const status = err?.code === "LIMIT_FILE_SIZE" ? 413 : 500;
    return res.status(status).json({ error: err?.message || "Internal server error" });
  });

  return app;
}

if (require.main === module) {
  const app = createApp();
  app.listen(PORT, () => {
    console.log(`PLAYHUB backend listening on port ${PORT}`);
  });
}

module.exports = {
  createApp,
  isSafeId,
  isValidPackageName,
  resolveConfinedApkPath,
  verifyApkBufferSignature,
  generateImageKitAuthParams,
  createSignedDownloadToken,
  verifySignedDownloadToken,
};

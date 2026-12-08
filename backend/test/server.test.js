const { test } = require("node:test");
const assert = require("node:assert/strict");
const crypto = require("node:crypto");
const fs = require("node:fs");
const http = require("node:http");
const os = require("node:os");
const path = require("node:path");
const {
  isSafeId,
  isValidPackageName,
  resolveConfinedApkPath,
  verifyApkBufferSignature,
  generateImageKitAuthParams,
  createSignedDownloadToken,
  verifySignedDownloadToken,
} = require("../security");
const { createApp } = require("../server");

function createInMemoryFirestore(seed = {}) {
  const store = new Map();
  for (const [k, v] of Object.entries(seed)) {
    store.set(k, structuredClone(v));
  }
  const makeDocRef = (docPath) => ({
    id: docPath.split("/").pop(),
    collection: (sub) => makeCollectionRef(`${docPath}/${sub}`),
    async get() {
      const data = store.get(docPath);
      return {
        exists: data !== undefined,
        id: docPath.split("/").pop(),
        data: () => (data === undefined ? undefined : structuredClone(data)),
      };
    },
    async set(data, opts = {}) {
      const prev = opts.merge ? store.get(docPath) || {} : {};
      store.set(docPath, { ...prev, ...data });
    },
    async update(data) {
      const prev = store.get(docPath);
      if (!prev) throw new Error(`Missing doc ${docPath}`);
      const next = { ...prev };
      for (const [k, v] of Object.entries(data)) {
        if (v && typeof v === "object" && v.constructor?.name === "NumericTransform") {
          next[k] = (prev[k] || 0) + (v.operand || 1);
        } else {
          next[k] = v;
        }
      }
      store.set(docPath, next);
    },
    async delete() {
      store.delete(docPath);
    },
  });
  const makeCollectionRef = (colPath) => ({
    doc: (id) => makeDocRef(`${colPath}/${id || crypto.randomUUID()}`),
    limit() {
      return this;
    },
    where() {
      return this;
    },
    orderBy() {
      return this;
    },
    async get() {
      const prefix = `${colPath}/`;
      const docs = [];
      for (const [k, v] of store.entries()) {
        if (k.startsWith(prefix) && !k.slice(prefix.length).includes("/")) {
          docs.push({
            id: k.slice(prefix.length),
            data: () => structuredClone(v),
          });
        }
      }
      return { docs };
    },
  });
  return {
    collection: (name) => makeCollectionRef(name),
    _store: store,
  };
}

function buildValidMockApkBuffer(tag = "mock-apk-dex") {
  return Buffer.concat([
    Buffer.from([0x50, 0x4b, 0x03, 0x04]),
    Buffer.from("AndroidManifest.xml"),
    Buffer.from(tag),
    Buffer.alloc(1024, 0x41),
  ]);
}

test("APK ZIP magic, AndroidManifest check & SHA-256 verification catches invalid files", () => {
  const validApk = buildValidMockApkBuffer();
  const expectedSha = crypto.createHash("sha256").update(validApk).digest("hex");

  const ok = verifyApkBufferSignature(validApk, expectedSha);
  assert.equal(ok.valid, true);
  assert.equal(ok.computedSha256, expectedSha);

  const wrongHash = verifyApkBufferSignature(validApk, "0".repeat(64));
  assert.equal(wrongHash.valid, false);
  assert.match(wrongHash.reason, /mismatch/i);

  const zipWithoutManifest = Buffer.concat([
    Buffer.from([0x50, 0x4b, 0x03, 0x04]),
    Buffer.from("just-a-zip"),
  ]);
  const noManifest = verifyApkBufferSignature(zipWithoutManifest, null);
  assert.equal(noManifest.valid, false);
  assert.match(noManifest.reason, /AndroidManifest\.xml/i);

  const nonZip = verifyApkBufferSignature(Buffer.from("<html>not apk</html>"), null);
  assert.equal(nonZip.valid, false);
});

test("Path confinement rejects traversal payloads", () => {
  const base = path.resolve("/tmp/playhub-apks");
  const safe = resolveConfinedApkPath(base, "app_1", "v_100");
  assert.ok(safe.startsWith(base + path.sep));
  assert.throws(() => resolveConfinedApkPath(base, "../etc", "v_100"));
  assert.equal(isSafeId("valid_id-1"), true);
  assert.equal(isSafeId("../bad"), false);
  assert.equal(isValidPackageName("com.example.app"), true);
  assert.equal(isValidPackageName("invalid"), false);
});

test("ImageKit auth signature uses HMAC-SHA1 over token + expire", () => {
  const privateKey = "test_private_key_only";
  const auth = generateImageKitAuthParams(privateKey);
  const expected = crypto
    .createHmac("sha1", privateKey)
    .update(auth.token + String(auth.expire))
    .digest("hex");
  assert.equal(auth.signature, expected);
  assert.ok(auth.expire > Math.floor(Date.now() / 1000));
});

test("Signed download token validates authenticity and rejects expired or tampered tokens", () => {
  const secret = "unit_test_secret";
  const token = createSignedDownloadToken(
    { uid: "u1", appId: "app_1", versionId: "v_1", exp: Date.now() + 60_000 },
    secret
  );
  const verified = verifySignedDownloadToken(token, secret);
  assert.equal(verified.appId, "app_1");

  const tampered = token.slice(0, -2) + "xx";
  assert.equal(verifySignedDownloadToken(tampered, secret), null);

  const expired = createSignedDownloadToken(
    { uid: "u1", appId: "app_1", versionId: "v_1", exp: Date.now() - 1000 },
    secret
  );
  assert.equal(verifySignedDownloadToken(expired, secret), null);
});

test("Full HTTP API flow: health, ImageKit auth, APK upload, signed download, and admin moderation", async () => {
  const tmpRoot = fs.mkdtempSync(path.join(os.tmpdir(), "playhub-test-"));
  process.env.APK_STORAGE_DIR = tmpRoot;
  process.env.IMAGEKIT_PRIVATE_KEY = "test_private_key_for_http";
  process.env.IMAGEKIT_PUBLIC_KEY = "test_public_key";
  process.env.IMAGEKIT_URL_ENDPOINT = "https://ik.imagekit.io/demo";

  const mockApk = buildValidMockApkBuffer("playhub-e2e");
  const mockSha = crypto.createHash("sha256").update(mockApk).digest("hex");

  const fakeDb = createInMemoryFirestore({
    "admins/admin_1": { active: true },
    "users/user_1": { role: "user", suspended: false },
    "users/dev_1": { role: "developer", suspended: false },
    "developers/dev_1": {
      uid: "dev_1",
      developerName: "PlayStudio",
      approvalStatus: "APPROVED",
      accountStatus: "ACTIVE",
    },
    "apps/app_demo": {
      name: "Demo Utility",
      packageName: "com.playhub.demo",
      developerUid: "dev_1",
      approvalStatus: "PENDING_REVIEW",
      published: false,
      currentVersionCode: 1,
      downloadCountNumeric: 0,
    },
    "apps/app_demo/versions/v_2": {
      versionName: "1.2.0",
      versionCode: 2,
      sha256Checksum: mockSha,
      fileSizeBytes: mockApk.length,
      approvedAndPublished: false,
    },
  });

  const claimsLog = [];
  const fakeAuth = {
    async verifyIdToken(token) {
      if (token === "token_admin") {
        return { uid: "admin_1", email: "dominuz83@gmail.com", email_verified: true };
      }
      if (token === "token_dev") {
        return { uid: "dev_1", email: "dev@example.com", email_verified: true };
      }
      if (token === "token_user") {
        return { uid: "user_1", email: "user@example.com", email_verified: true };
      }
      throw new Error("Bad token");
    },
    async setCustomUserClaims(uid, claims) {
      claimsLog.push({ uid, claims });
    },
  };

  const app = createApp({
    dbOverride: fakeDb,
    authOverride: fakeAuth,
    downloadSecret: "http_test_download_secret_1234",
  });
  const server = http.createServer(app);
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;

  try {
    // 1. Health check
    const healthRes = await fetch(`${baseUrl}/health`);
    assert.equal(healthRes.status, 200);
    const healthJson = await healthRes.json();
    assert.equal(healthJson.ok, true);
    assert.equal(healthJson.imageKitConfigured, true);

    // 2. Unauthenticated ImageKit auth rejected
    const unauthIk = await fetch(`${baseUrl}/api/imagekit/auth`, { method: "POST" });
    assert.equal(unauthIk.status, 401);

    // 3. Regular user cannot get app icon signature, but dev can
    const userIconDenied = await fetch(`${baseUrl}/api/imagekit/auth`, {
      method: "POST",
      headers: { Authorization: "Bearer token_user", "Content-Type": "application/json" },
      body: JSON.stringify({ folder: "/playhub/icons" }),
    });
    assert.equal(userIconDenied.status, 403);

    const devIk = await fetch(`${baseUrl}/api/imagekit/auth`, {
      method: "POST",
      headers: { Authorization: "Bearer token_dev", "Content-Type": "application/json" },
      body: JSON.stringify({ folder: "/playhub/icons" }),
    });
    assert.equal(devIk.status, 200);
    const devIkJson = await devIk.json();
    assert.ok(devIkJson.signature && devIkJson.token);

    // 4. Dev uploads APK binary
    const form = new FormData();
    form.set("appId", "app_demo");
    form.set("versionId", "v_2");
    form.set("packageName", "com.playhub.demo");
    form.set("versionName", "1.2.0");
    form.set("versionCode", "2");
    form.set("expectedSha256", mockSha);
    form.set("apk", new Blob([mockApk], { type: "application/vnd.android.package-archive" }), "demo.apk");

    const uploadRes = await fetch(`${baseUrl}/api/apk/upload`, {
      method: "POST",
      headers: { Authorization: "Bearer token_dev" },
      body: form,
    });
    assert.equal(uploadRes.status, 200);
    const uploadJson = await uploadRes.json();
    assert.equal(uploadJson.sha256Checksum, mockSha);

    // 5. Public user cannot download unapproved app yet
    const blockedDl = await fetch(`${baseUrl}/api/apk/download/app_demo/v_2`, {
      headers: { Authorization: "Bearer token_user" },
    });
    assert.equal(blockedDl.status, 403);

    // 6. Admin approves & publishes app + version
    const approveRes = await fetch(`${baseUrl}/api/admin/apps/app_demo/review`, {
      method: "POST",
      headers: { Authorization: "Bearer token_admin", "Content-Type": "application/json" },
      body: JSON.stringify({ decision: "APPROVE_PUBLISH", versionId: "v_2" }),
    });
    assert.equal(approveRes.status, 200);

    // 7. User authorizes download -> gets signed URL -> downloads verified APK bytes!
    const dlAuthRes = await fetch(`${baseUrl}/api/apk/download/app_demo/v_2`, {
      headers: { Authorization: "Bearer token_user" },
    });
    assert.equal(dlAuthRes.status, 200);
    const dlAuthJson = await dlAuthRes.json();
    assert.ok(dlAuthJson.signedUrl.startsWith("/api/apk/file?token="));

    const fileRes = await fetch(`${baseUrl}${dlAuthJson.signedUrl}`);
    assert.equal(fileRes.status, 200);
    const downloadedBuf = Buffer.from(await fileRes.arrayBuffer());
    assert.equal(Buffer.compare(downloadedBuf, mockApk), 0);

    // 8. Admin role provisioning updates claims
    const roleRes = await fetch(`${baseUrl}/api/admin/roles`, {
      method: "POST",
      headers: { Authorization: "Bearer token_admin", "Content-Type": "application/json" },
      body: JSON.stringify({ targetUid: "user_1", role: "developer" }),
    });
    assert.equal(roleRes.status, 200);
    assert.equal(claimsLog[0].uid, "user_1");
    assert.equal(claimsLog[0].claims.role, "developer");
  } finally {
    await new Promise((resolve) => server.close(resolve));
    fs.rmSync(tmpRoot, { recursive: true, force: true });
  }
});

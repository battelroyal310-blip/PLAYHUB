const crypto = require("node:crypto");
const path = require("node:path");

function isSafeId(id) {
  return typeof id === "string" && /^[a-zA-Z0-9_\-]{1,128}$/.test(id);
}

function isValidPackageName(pkg) {
  return (
    typeof pkg === "string" &&
    pkg.length >= 3 &&
    pkg.length <= 140 &&
    /^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z][a-zA-Z0-9_]*)+$/.test(pkg)
  );
}

function resolveConfinedApkPath(baseDir, appId, versionId) {
  if (!isSafeId(appId) || !isSafeId(versionId)) {
    throw new Error("Invalid appId or versionId");
  }
  const normalizedBase = path.resolve(baseDir);
  const candidate = path.resolve(normalizedBase, appId, `${versionId}.apk`);
  if (!candidate.startsWith(normalizedBase + path.sep)) {
    throw new Error("Path traversal detected");
  }
  return candidate;
}

function hasAndroidManifestEntry(buffer) {
  if (!Buffer.isBuffer(buffer) || buffer.length < 24) return false;
  return buffer.includes(Buffer.from("AndroidManifest.xml", "utf8"));
}

function verifyApkBufferSignature(
  buffer,
  expectedSha256,
  { requireAndroidManifest = true } = {}
) {
  if (!Buffer.isBuffer(buffer) || buffer.length < 4) {
    return { valid: false, reason: "Empty or truncated binary" };
  }
  const isZipMagic =
    buffer[0] === 0x50 &&
    buffer[1] === 0x4b &&
    buffer[2] === 0x03 &&
    buffer[3] === 0x04;
  if (!isZipMagic) {
    return { valid: false, reason: "File does not match Android APK/ZIP signature" };
  }
  if (requireAndroidManifest && !hasAndroidManifestEntry(buffer)) {
    return { valid: false, reason: "APK archive missing AndroidManifest.xml entry" };
  }
  const computedSha256 = crypto.createHash("sha256").update(buffer).digest("hex");
  if (
    expectedSha256 &&
    computedSha256.toLowerCase() !== String(expectedSha256).trim().toLowerCase()
  ) {
    return {
      valid: false,
      reason: "SHA-256 checksum mismatch",
      computedSha256,
    };
  }
  return { valid: true, computedSha256 };
}

function generateImageKitAuthParams(privateKey) {
  if (!privateKey) {
    throw new Error("IMAGEKIT_PRIVATE_KEY is not configured on backend server");
  }
  const token = crypto.randomUUID();
  const expire = Math.floor(Date.now() / 1000) + 60 * 15;
  const signature = crypto
    .createHmac("sha1", privateKey)
    .update(token + String(expire))
    .digest("hex");
  return { token, expire, signature };
}

function createSignedDownloadToken(payload, secret) {
  if (!secret || typeof secret !== "string") {
    throw new Error("Download signing secret is required");
  }
  const dataB64 = Buffer.from(JSON.stringify(payload), "utf8").toString("base64url");
  const sig = crypto.createHmac("sha256", secret).update(dataB64).digest("base64url");
  return `${dataB64}.${sig}`;
}

function verifySignedDownloadToken(token, secret) {
  if (!secret || typeof token !== "string" || !token.includes(".")) return null;
  const [dataB64, sig] = token.split(".");
  if (!dataB64 || !sig) return null;
  try {
    const expectedSig = crypto
      .createHmac("sha256", secret)
      .update(dataB64)
      .digest("base64url");
    const sigBuf = Buffer.from(sig);
    const expBuf = Buffer.from(expectedSig);
    if (sigBuf.length !== expBuf.length || !crypto.timingSafeEqual(sigBuf, expBuf)) {
      return null;
    }
    const parsed = JSON.parse(Buffer.from(dataB64, "base64url").toString("utf8"));
    if (!parsed.exp || Date.now() > parsed.exp) {
      return null;
    }
    return parsed;
  } catch {
    return null;
  }
}

function parseServiceAccountFromEnv(rawJson) {
  if (!rawJson || typeof rawJson !== "string") return null;
  const trimmed = rawJson.trim();
  if (!trimmed) return null;
  const parsed = JSON.parse(trimmed);
  if (typeof parsed.private_key === "string") {
    parsed.private_key = parsed.private_key.replace(/\\n/g, "\n");
  }
  return parsed;
}

module.exports = {
  isSafeId,
  isValidPackageName,
  resolveConfinedApkPath,
  hasAndroidManifestEntry,
  verifyApkBufferSignature,
  generateImageKitAuthParams,
  createSignedDownloadToken,
  verifySignedDownloadToken,
  parseServiceAccountFromEnv,
};

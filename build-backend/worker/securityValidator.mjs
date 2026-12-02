import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import AdmZip from 'adm-zip';

const PACKAGE_REGEX = /^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$/;
const HEX_COLOR_REGEX = /^#[0-9A-Fa-f]{6}$/;
const BUILD_ID_REGEX = /^[a-f0-9]{12}$/;

const RESERVED_PACKAGE_SEGMENTS = new Set([
  'abstract', 'assert', 'boolean', 'break', 'byte', 'case', 'catch', 'char',
  'class', 'const', 'continue', 'default', 'do', 'double', 'else', 'enum',
  'extends', 'false', 'final', 'finally', 'float', 'for', 'fun', 'goto',
  'if', 'implements', 'import', 'in', 'instanceof', 'int', 'interface',
  'internal', 'is', 'long', 'native', 'new', 'null', 'object', 'package',
  'private', 'protected', 'public', 'return', 'short', 'static', 'strictfp',
  'super', 'switch', 'synchronized', 'this', 'throw', 'throws', 'transient',
  'true', 'try', 'val', 'var', 'void', 'volatile', 'when', 'while',
]);

const DANGEROUS_EXTENSIONS = new Set([
  '.gradle', '.kts', '.jar', '.dex', '.so', '.class',
  '.sh', '.bat', '.cmd', '.exe', '.dll', '.apk', '.aab',
]);

const DANGEROUS_BASENAMES = new Set([
  'gradlew', 'gradlew.bat', 'settings.gradle', 'settings.gradle.kts',
  'build.gradle', 'build.gradle.kts', 'gradle.properties', 'local.properties',
]);

export const MAX_ZIP_UPLOAD_BYTES = 50 * 1024 * 1024;
export const MAX_EXTRACTED_BYTES = 80 * 1024 * 1024;
export const MAX_EXTRACTED_FILES = 1500;

export function verifyBearerToken(authHeader, expectedToken) {
  if (!expectedToken || !authHeader || !authHeader.startsWith('Bearer ')) {
    return false;
  }
  const provided = Buffer.from(authHeader.slice('Bearer '.length).trim(), 'utf8');
  const expected = Buffer.from(expectedToken.trim(), 'utf8');
  if (provided.length === 0 || provided.length !== expected.length) {
    return false;
  }
  return crypto.timingSafeEqual(provided, expected);
}

export function isValidBuildId(buildId) {
  return typeof buildId === 'string' && BUILD_ID_REGEX.test(buildId);
}

export function isDangerousEntryPath(entryName) {
  const normalized = String(entryName || '').replace(/\\/g, '/').trim();
  if (!normalized || normalized.startsWith('/') || normalized.includes('..') || normalized.includes('\0')) {
    return true;
  }
  const lower = normalized.toLowerCase();
  const base = path.posix.basename(lower);
  if (DANGEROUS_BASENAMES.has(base)) {
    return true;
  }
  const ext = path.posix.extname(base);
  return DANGEROUS_EXTENSIONS.has(ext);
}

export function detectImageExtension(buffer) {
  if (!Buffer.isBuffer(buffer) || buffer.length < 12) {
    return null;
  }
  // PNG: 89 50 4E 47 0D 0A 1A 0A
  if (
    buffer[0] === 0x89 &&
    buffer[1] === 0x50 &&
    buffer[2] === 0x4e &&
    buffer[3] === 0x47 &&
    buffer[4] === 0x0d &&
    buffer[5] === 0x0a &&
    buffer[6] === 0x1a &&
    buffer[7] === 0x0a
  ) {
    return 'png';
  }
  // JPEG: FF D8 FF
  if (buffer[0] === 0xff && buffer[1] === 0xd8 && buffer[2] === 0xff) {
    return 'jpg';
  }
  // WEBP: RIFF....WEBP
  if (
    buffer.subarray(0, 4).toString('ascii') === 'RIFF' &&
    buffer.subarray(8, 12).toString('ascii') === 'WEBP'
  ) {
    return 'webp';
  }
  return null;
}

export function validateBuildConfigPayload(rawConfig) {
  if (!rawConfig || typeof rawConfig !== 'object' || Array.isArray(rawConfig)) {
    throw new Error('Missing JSON build configuration.');
  }

  // Explicitly reject any client-supplied keystore secrets or custom Gradle overrides.
  if ('keystorePassword' in rawConfig || 'keyPassword' in rawConfig || 'gradleScript' in rawConfig) {
    throw new Error('Forbidden security fields in build request.');
  }

  const appName = String(rawConfig.appName || '').trim();
  if (!appName || appName.length > 30 || /[\r\n\0]/.test(appName)) {
    throw new Error('appName must be 1 to 30 printable characters.');
  }

  const packageName = String(rawConfig.packageName || '').trim();
  if (
    !PACKAGE_REGEX.test(packageName) ||
    packageName.length > 128 ||
    packageName.startsWith('android.') ||
    packageName.startsWith('com.android.') ||
    packageName.startsWith('java.')
  ) {
    throw new Error('Invalid Android packageName.');
  }
  const segments = packageName.split('.');
  if (segments.some((seg) => RESERVED_PACKAGE_SEGMENTS.has(seg))) {
    throw new Error('packageName contains a reserved Java/Kotlin keyword.');
  }

  const versionName = String(rawConfig.versionName || '1.0.0').trim();
  if (!versionName || versionName.length > 32 || /[\r\n\0]/.test(versionName)) {
    throw new Error('Invalid versionName.');
  }

  const versionCode = Number.parseInt(rawConfig.versionCode ?? 1, 10);
  if (!Number.isInteger(versionCode) || versionCode < 1 || versionCode > 2147483647) {
    throw new Error('Invalid versionCode.');
  }

  const themeColorHex = HEX_COLOR_REGEX.test(String(rawConfig.themeColorHex || ''))
    ? String(rawConfig.themeColorHex).trim()
    : '#155EEF';
  const statusBarColorHex = HEX_COLOR_REGEX.test(String(rawConfig.statusBarColorHex || ''))
    ? String(rawConfig.statusBarColorHex).trim()
    : '#0F46B5';
  const splashBackgroundHex = HEX_COLOR_REGEX.test(String(rawConfig.splashBackgroundHex || ''))
    ? String(rawConfig.splashBackgroundHex).trim()
    : '#155EEF';

  const homepage = String(rawConfig.homepage || 'index.html')
    .replace(/\\/g, '/')
    .replace(/^\/+/, '');
  if (!homepage || homepage.includes('..') || /[\r\n\0]/.test(homepage) || isDangerousEntryPath(homepage)) {
    throw new Error('Invalid homepage path.');
  }

  const targetOutputs = ['apk', 'aab', 'both'].includes(rawConfig.targetOutputs)
    ? rawConfig.targetOutputs
    : 'apk';
  const buildVariant = ['debug', 'release', 'signed_release'].includes(rawConfig.buildVariant)
    ? rawConfig.buildVariant
    : 'debug';
  const screenOrientation = ['auto', 'portrait', 'landscape'].includes(rawConfig.screenOrientation)
    ? rawConfig.screenOrientation
    : 'auto';
  const sourceMode = ['local_html', 'online_url', 'offline_html_url'].includes(rawConfig.sourceMode)
    ? rawConfig.sourceMode
    : 'local_html';

  const websiteUrl = String(rawConfig.websiteUrl || '').trim();
  if (websiteUrl && !/^https?:\/\/[^\s"'<>]+$/i.test(websiteUrl)) {
    throw new Error('websiteUrl must be a valid http:// or https:// URL.');
  }

  const wv = rawConfig.webViewSettings || {};
  return {
    appName,
    packageName,
    versionName,
    versionCode,
    websiteUrl,
    sourceMode,
    homepage,
    themeColorHex,
    statusBarColorHex,
    splashEnabled: Boolean(rawConfig.splashEnabled),
    splashDurationMs: Math.min(5000, Math.max(300, Number(rawConfig.splashDurationMs) || 1200)),
    splashBackgroundHex,
    screenOrientation,
    targetOutputs,
    buildVariant,
    webViewSettings: {
      javaScriptEnabled: wv.javaScriptEnabled !== false,
      domStorageEnabled: wv.domStorageEnabled !== false,
      fullscreenMode: Boolean(wv.fullscreenMode),
      hideTitleBar: wv.hideTitleBar !== false,
      zoomSupport: wv.zoomSupport !== false,
      mediaAutoplay: Boolean(wv.mediaAutoplay),
      swipeRefresh: wv.swipeRefresh !== false,
      externalLinksPolicy: ['open_browser', 'in_app', 'block'].includes(wv.externalLinksPolicy)
        ? wv.externalLinksPolicy
        : 'open_browser',
      internetPermission: wv.internetPermission !== false,
      safeBrowsingEnabled: wv.safeBrowsingEnabled !== false,
      navigationRestriction: ['unrestricted', 'same_host', 'local_only'].includes(wv.navigationRestriction)
        ? wv.navigationRestriction
        : 'unrestricted',
      fileAccessRestriction: ['app_assets_only', 'allow_local_files', 'block_all_files'].includes(wv.fileAccessRestriction)
        ? wv.fileAccessRestriction
        : 'app_assets_only',
    },
  };
}

export function extractWorkspaceZipSafely(zipBuffer, destAssetsDir) {
  const zip = new AdmZip(zipBuffer);
  const entries = zip.getEntries();
  let totalBytes = 0;
  let extractedCount = 0;
  let skippedUnsafeCount = 0;
  const resolvedRoot = path.resolve(destAssetsDir);
  fs.mkdirSync(resolvedRoot, { recursive: true });

  for (const entry of entries) {
    if (entry.isDirectory) continue;
    const rawName = entry.entryName.replace(/\\/g, '/').replace(/^\/+/, '');
    if (isDangerousEntryPath(rawName)) {
      skippedUnsafeCount += 1;
      continue;
    }

    // Pre-check declared uncompressed header size against zip bomb limit
    const headerSize = Number(entry.header?.size || 0);
    if (headerSize > MAX_EXTRACTED_BYTES || totalBytes + headerSize > MAX_EXTRACTED_BYTES) {
      throw new Error('Archive exceeds maximum extracted size limit (80 MB).');
    }

    const data = entry.getData();
    if (extractedCount + 1 > MAX_EXTRACTED_FILES) {
      throw new Error(`Archive exceeds maximum ${MAX_EXTRACTED_FILES} files.`);
    }
    if (totalBytes + data.length > MAX_EXTRACTED_BYTES) {
      throw new Error('Archive exceeds maximum extracted size limit (80 MB).');
    }

    const targetPath = path.resolve(resolvedRoot, rawName);
    if (!targetPath.startsWith(resolvedRoot + path.sep)) {
      skippedUnsafeCount += 1;
      continue;
    }

    extractedCount += 1;
    totalBytes += data.length;
    fs.mkdirSync(path.dirname(targetPath), { recursive: true });
    fs.writeFileSync(targetPath, data);
  }

  return { extractedCount, skippedUnsafeCount, totalBytes };
}

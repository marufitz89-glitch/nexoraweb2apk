import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import test from 'node:test';
import AdmZip from 'adm-zip';
import { createBuildServerApp } from '../server.mjs';
import {
  detectImageExtension,
  extractWorkspaceZipSafely,
  isDangerousEntryPath,
  isValidBuildId,
  validateBuildConfigPayload,
  verifyBearerToken,
} from '../worker/securityValidator.mjs';
import { generateAndroidProject } from '../worker/templateGenerator.mjs';

test('verifyBearerToken checks Bearer prefix and constant-time equality', () => {
  assert.equal(verifyBearerToken('Bearer super-secret-token', 'super-secret-token'), true);
  assert.equal(verifyBearerToken('Bearer wrong-token', 'super-secret-token'), false);
  assert.equal(verifyBearerToken('Basic super-secret-token', 'super-secret-token'), false);
  assert.equal(verifyBearerToken('Bearer super-secret-token', ''), false);
});

test('isValidBuildId enforces 12 lowercase hex characters', () => {
  assert.equal(isValidBuildId('a1b2c3d4e5f6'), true);
  assert.equal(isValidBuildId('../etc/passwd'), false);
  assert.equal(isValidBuildId('A1B2C3D4E5F6'), false);
  assert.equal(isValidBuildId('short'), false);
});

test('isDangerousEntryPath blocks traversal and executable/Gradle files', () => {
  assert.equal(isDangerousEntryPath('../secret.txt'), true);
  assert.equal(isDangerousEntryPath('/etc/passwd'), true);
  assert.equal(isDangerousEntryPath('app/build.gradle.kts'), true);
  assert.equal(isDangerousEntryPath('payload.dex'), true);
  assert.equal(isDangerousEntryPath('native.so'), true);
  assert.equal(isDangerousEntryPath('index.html'), false);
  assert.equal(isDangerousEntryPath('assets/css/style.css'), false);
});

test('detectImageExtension validates PNG, JPEG, and WEBP magic headers', () => {
  const pngHeader = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0]);
  const jpgHeader = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0, 0, 0, 0, 0, 0, 0, 0]);
  const webpHeader = Buffer.from('RIFF\x00\x00\x00\x00WEBP', 'latin1');
  assert.equal(detectImageExtension(pngHeader), 'png');
  assert.equal(detectImageExtension(jpgHeader), 'jpg');
  assert.equal(detectImageExtension(webpHeader), 'webp');
  assert.equal(detectImageExtension(Buffer.from('not-an-image-at-all')), null);
});

test('validateBuildConfigPayload validates package names, reserved words, and forbidden fields', () => {
  const valid = validateBuildConfigPayload({
    appName: 'My Web App',
    packageName: 'com.example.webapp',
    versionName: '1.2.0',
    versionCode: 4,
    websiteUrl: 'https://example.com',
    sourceMode: 'online_url',
    targetOutputs: 'both',
    buildVariant: 'debug',
    webViewSettings: {
      navigationRestriction: 'same_host',
      externalLinksPolicy: 'open_browser',
    },
  });
  assert.equal(valid.packageName, 'com.example.webapp');
  assert.equal(valid.targetOutputs, 'both');
  assert.equal(valid.webViewSettings.navigationRestriction, 'same_host');

  assert.throws(
    () =>
      validateBuildConfigPayload({
        appName: 'Bad Keyword',
        packageName: 'com.example.class.app',
      }),
    /reserved/i
  );

  assert.throws(
    () =>
      validateBuildConfigPayload({
        appName: 'Injected',
        packageName: 'com.example.ok',
        keystorePassword: 'leak',
      }),
    /Forbidden security fields/i
  );
});

test('extractWorkspaceZipSafely extracts web assets and strips unsafe entries', () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'web2apk-zip-test-'));
  try {
    const zip = new AdmZip();
    zip.addFile('index.html', Buffer.from('<h1>Hello</h1>'));
    zip.addFile('assets/app.js', Buffer.from('console.log(1);'));
    zip.addFile('placeholder.txt', Buffer.from('evil'));
    const evilEntry = zip.getEntry('placeholder.txt');
    evilEntry.entryName = '../escape.txt';
    zip.addFile('build.gradle.kts', Buffer.from('evil'));

    const stats = extractWorkspaceZipSafely(zip.toBuffer(), tmpDir);
    assert.equal(stats.extractedCount, 2);
    assert.equal(stats.skippedUnsafeCount, 2);
    assert.equal(fs.existsSync(path.join(tmpDir, 'index.html')), true);
    assert.equal(fs.existsSync(path.join(tmpDir, 'assets', 'app.js')), true);
    assert.equal(fs.existsSync(path.join(tmpDir, 'build.gradle.kts')), false);
    assert.equal(fs.existsSync(path.join(path.dirname(tmpDir), 'escape.txt')), false);
  } finally {
    fs.rmSync(tmpDir, { recursive: true, force: true });
  }
});

test('generateAndroidProject creates complete Gradle + Kotlin WebView project with icon fallback', () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'web2apk-gen-test-'));
  try {
    const cfg = validateBuildConfigPayload({
      appName: 'Sample Site',
      packageName: 'com.example.samplesite',
      sourceMode: 'local_html',
      homepage: 'index.html',
      splashEnabled: true,
    });
    generateAndroidProject(tmpDir, cfg, null);

    assert.equal(fs.existsSync(path.join(tmpDir, 'settings.gradle.kts')), true);
    assert.equal(fs.existsSync(path.join(tmpDir, 'build.gradle.kts')), true);
    assert.equal(fs.existsSync(path.join(tmpDir, 'app', 'build.gradle.kts')), true);
    assert.equal(fs.existsSync(path.join(tmpDir, 'app', 'proguard-rules.pro')), true);
    assert.equal(
      fs.existsSync(path.join(tmpDir, 'app', 'src', 'main', 'res', 'drawable', 'ic_launcher_default.xml')),
      true
    );

    const manifest = fs.readFileSync(
      path.join(tmpDir, 'app', 'src', 'main', 'AndroidManifest.xml'),
      'utf8'
    );
    assert.match(manifest, /android:icon="@drawable\/ic_launcher_default"/);
    assert.match(manifest, /android:usesCleartextTraffic="false"/);

    const mainKt = fs.readFileSync(
      path.join(tmpDir, 'app', 'src', 'main', 'java', 'com', 'example', 'samplesite', 'MainActivity.kt'),
      'utf8'
    );
    assert.match(mainKt, /package com\.example\.samplesite/);
    assert.match(mainKt, /file:\/\/\/android_asset\/index\.html/);
  } finally {
    fs.rmSync(tmpDir, { recursive: true, force: true });
  }
});

test('HTTP API enforces Bearer auth, health checks, validation, and job lookup', async () => {
  const jobsRoot = fs.mkdtempSync(path.join(os.tmpdir(), 'web2apk-http-test-'));
  const token = 'test-worker-token-12345';
  const { app, jobs } = createBuildServerApp({ apiToken: token, jobsRoot });

  const server = await new Promise((resolve) => {
    const s = app.listen(0, '127.0.0.1', () => resolve(s));
  });

  try {
    const { port } = server.address();
    const baseUrl = `http://127.0.0.1:${port}`;

    // 1. Unauthenticated /healthz
    const healthzRes = await fetch(`${baseUrl}/healthz`);
    assert.equal(healthzRes.status, 200);
    const healthzJson = await healthzRes.json();
    assert.equal(healthzJson.ok, true);

    // 2. /api/health auth enforcement
    const unauthHealth = await fetch(`${baseUrl}/api/health`);
    assert.equal(unauthHealth.status, 401);

    const wrongAuthHealth = await fetch(`${baseUrl}/api/health`, {
      headers: { Authorization: 'Bearer wrong' },
    });
    assert.equal(wrongAuthHealth.status, 401);

    const validHealth = await fetch(`${baseUrl}/api/health`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    assert.equal(validHealth.status, 200);
    const validHealthJson = await validHealth.json();
    assert.equal(validHealthJson.ok, true);
    assert.equal(typeof validHealthJson.tools?.gradle, 'boolean');

    // 3. Reject missing workspace_zip
    const emptyForm = new FormData();
    emptyForm.set(
      'config',
      JSON.stringify({ appName: 'Test App', packageName: 'com.example.testapp' })
    );
    const missingZipRes = await fetch(`${baseUrl}/api/builds`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${token}` },
      body: emptyForm,
    });
    assert.equal(missingZipRes.status, 400);

    // 4. Reject signed_release when server keystore is not configured
    const zip = new AdmZip();
    zip.addFile('index.html', Buffer.from('<h1>Ok</h1>'));
    const signedForm = new FormData();
    signedForm.set(
      'config',
      JSON.stringify({
        appName: 'Signed App',
        packageName: 'com.example.signedapp',
        buildVariant: 'signed_release',
      })
    );
    signedForm.set(
      'workspace_zip',
      new Blob([zip.toBuffer()], { type: 'application/zip' }),
      'workspace.zip'
    );
    const missingKsRes = await fetch(`${baseUrl}/api/builds`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${token}` },
      body: signedForm,
    });
    assert.equal(missingKsRes.status, 400);

    // 5. Invalid build ID format returns 400, unknown valid hex ID returns 404
    const badIdRes = await fetch(`${baseUrl}/api/builds/not-valid-id`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    assert.equal(badIdRes.status, 400);

    const notFoundRes = await fetch(`${baseUrl}/api/builds/abcdef123456`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    assert.equal(notFoundRes.status, 404);

    // 6. Pre-populated job artifact download enforces sandbox & streams binary
    const jobId = '112233445566';
    const artifactDir = path.join(jobsRoot, jobId, 'artifacts');
    fs.mkdirSync(artifactDir, { recursive: true });
    const dummyApk = path.join(artifactDir, 'app-debug.apk');
    fs.writeFileSync(dummyApk, Buffer.from('PK\x03\x04dummy-apk-bytes'));
    jobs.set(jobId, {
      id: jobId,
      status: 'succeeded',
      progress: 100,
      logs: 'done',
      error: null,
      createdAt: Date.now(),
      updatedAt: Date.now(),
      apkPath: dummyApk,
      aabPath: null,
      apkSizeBytes: 19,
      aabSizeBytes: 0,
      apkSha256: 'abc',
      aabSha256: null,
    });

    const dlRes = await fetch(`${baseUrl}/api/builds/${jobId}/artifact?type=apk`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    assert.equal(dlRes.status, 200);
    const dlBytes = Buffer.from(await dlRes.arrayBuffer());
    assert.equal(dlBytes.toString(), 'PK\x03\x04dummy-apk-bytes');
  } finally {
    await new Promise((resolve) => server.close(resolve));
    fs.rmSync(jobsRoot, { recursive: true, force: true });
  }
});

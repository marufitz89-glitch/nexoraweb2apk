import crypto from 'node:crypto';
import { execFile } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { pathToFileURL } from 'node:url';
import { promisify } from 'node:util';
import express from 'express';
import multer from 'multer';
import {
  MAX_ZIP_UPLOAD_BYTES,
  extractWorkspaceZipSafely,
  isValidBuildId,
  validateBuildConfigPayload,
  verifyBearerToken,
} from './worker/securityValidator.mjs';
import { generateAndroidProject } from './worker/templateGenerator.mjs';

const execFileAsync = promisify(execFile);

const DEFAULT_PORT = Number.parseInt(process.env.PORT || '8787', 10);
const DEFAULT_TIMEOUT_MS = Number.parseInt(process.env.BUILD_TIMEOUT_MS || '300000', 10);
const DEFAULT_TTL_MS = Number.parseInt(process.env.JOB_TTL_MS || String(24 * 60 * 60 * 1000), 10);
const MAX_CONCURRENT_BUILDS = Math.max(
  1,
  Number.parseInt(process.env.MAX_CONCURRENT_BUILDS || '1', 10)
);

function findSdkRoot() {
  return process.env.ANDROID_HOME || process.env.ANDROID_SDK_ROOT || '';
}

function findBuildToolsBinary(binaryName) {
  const sdkRoot = findSdkRoot();
  if (!sdkRoot) return binaryName;
  const buildToolsDir = path.join(sdkRoot, 'build-tools');
  if (!fs.existsSync(buildToolsDir)) return binaryName;
  const versions = fs
    .readdirSync(buildToolsDir)
    .filter((v) => fs.statSync(path.join(buildToolsDir, v)).isDirectory())
    .sort()
    .reverse();
  for (const ver of versions) {
    const candidate = path.join(buildToolsDir, ver, binaryName);
    if (fs.existsSync(candidate)) {
      return candidate;
    }
  }
  return binaryName;
}

function commandExistsSync(bin) {
  if (path.isAbsolute(bin)) {
    return fs.existsSync(bin);
  }
  const pathDirs = (process.env.PATH || '').split(path.delimiter).filter(Boolean);
  return pathDirs.some((dir) => fs.existsSync(path.join(dir, bin)));
}

function appendLog(job, line) {
  const stamped = `[${new Date().toISOString()}] ${line}\n`;
  job.logs = (job.logs + stamped).slice(-48000);
}

function sha256File(filePath) {
  const hash = crypto.createHash('sha256');
  hash.update(fs.readFileSync(filePath));
  return hash.digest('hex');
}

function serializeJob(job) {
  return {
    id: job.id,
    status: job.status,
    progress: job.progress,
    logs: job.logs,
    error: job.error || null,
    createdAt: job.createdAt,
    updatedAt: job.updatedAt,
    artifacts: {
      apk: {
        available: Boolean(job.apkPath && fs.existsSync(job.apkPath)),
        sizeBytes: job.apkSizeBytes || 0,
        sha256: job.apkSha256 || null,
      },
      aab: {
        available: Boolean(job.aabPath && fs.existsSync(job.aabPath)),
        sizeBytes: job.aabSizeBytes || 0,
        sha256: job.aabSha256 || null,
      },
    },
  };
}

function persistJobMetadata(jobsRoot, job) {
  try {
    const jobDir = path.join(jobsRoot, job.id);
    fs.mkdirSync(jobDir, { recursive: true });
    job.updatedAt = Date.now();
    fs.writeFileSync(path.join(jobDir, 'job.json'), JSON.stringify(job, null, 2));
  } catch {
    // Non-fatal if disk metadata update races with cleanup
  }
}

function hydrateJobsFromDisk(jobsRoot) {
  const map = new Map();
  if (!fs.existsSync(jobsRoot)) return map;
  for (const entry of fs.readdirSync(jobsRoot)) {
    if (!isValidBuildId(entry)) continue;
    const metaPath = path.join(jobsRoot, entry, 'job.json');
    if (!fs.existsSync(metaPath)) continue;
    try {
      const parsed = JSON.parse(fs.readFileSync(metaPath, 'utf8'));
      if (parsed && parsed.id === entry) {
        if (!['succeeded', 'failed'].includes(parsed.status)) {
          parsed.status = 'failed';
          parsed.error = 'Worker restarted before build completed.';
        }
        map.set(entry, parsed);
      }
    } catch {
      // Ignore corrupt job metadata
    }
  }
  return map;
}

export function createBuildServerApp(options = {}) {
  const apiToken = options.apiToken ?? (process.env.BUILD_BACKEND_TOKEN || '');
  const jobsRoot = path.resolve(
    options.jobsRoot ?? (process.env.JOBS_ROOT || path.join(os.tmpdir(), 'web2apk-jobs'))
  );
  const buildTimeoutMs = options.buildTimeoutMs ?? DEFAULT_TIMEOUT_MS;
  const jobTtlMs = options.jobTtlMs ?? DEFAULT_TTL_MS;
  const gradleBin = process.env.GRADLE_BIN || 'gradle';
  const apksignerBin = process.env.APKSIGNER_BIN || findBuildToolsBinary('apksigner');
  const zipalignBin = process.env.ZIPALIGN_BIN || findBuildToolsBinary('zipalign');
  const jarsignerBin = process.env.JARSIGNER_BIN || 'jarsigner';
  const bundletoolBin = process.env.BUNDLETOOL_BIN || 'bundletool';

  fs.mkdirSync(jobsRoot, { recursive: true });

  const jobs = hydrateJobsFromDisk(jobsRoot);
  const pendingQueue = [];
  let activeCount = 0;

  const app = express();
  const upload = multer({
    storage: multer.memoryStorage(),
    limits: {
      fileSize: MAX_ZIP_UPLOAD_BYTES,
      files: 4,
    },
  });

  function requireAuth(req, res, next) {
    if (!apiToken) {
      return res.status(503).json({ error: 'Build worker BUILD_BACKEND_TOKEN is not configured.' });
    }
    if (!verifyBearerToken(req.headers.authorization, apiToken)) {
      return res.status(401).json({ error: 'Unauthorized' });
    }
    next();
  }

  async function runCommand(cmd, args, cwd, job, extraEnv = {}) {
    appendLog(job, `$ ${cmd} ${args.join(' ')}`);
    const { stdout, stderr } = await execFileAsync(cmd, args, {
      cwd,
      shell: false,
      timeout: buildTimeoutMs,
      maxBuffer: 10 * 1024 * 1024,
      env: {
        ...process.env,
        ...extraEnv,
      },
    });
    if (stdout) appendLog(job, stdout.trim());
    if (stderr) appendLog(job, stderr.trim());
  }

  function locatePrimaryArtifact(dirPath, extension) {
    if (!fs.existsSync(dirPath)) return null;
    const files = fs
      .readdirSync(dirPath)
      .filter((f) => f.endsWith(extension) && !f.includes('androidTest'))
      .sort();
    if (files.length === 0) return null;
    return path.join(dirPath, files[0]);
  }

  async function executeBuildJob(task) {
    const { job, config, workspaceZipBuffer, iconBuffer } = task;
    const jobDir = path.join(jobsRoot, job.id);
    const artifactsOutDir = path.join(jobDir, 'artifacts');
    fs.mkdirSync(artifactsOutDir, { recursive: true });

    try {
      const ksPath = process.env.RELEASE_KEYSTORE_PATH || '';
      const ksPass = process.env.RELEASE_KEYSTORE_PASS || '';
      const ksAlias = process.env.RELEASE_KEY_ALIAS || '';
      const keyPass = process.env.RELEASE_KEY_PASS || ksPass;

      if (config.buildVariant === 'signed_release' && (!ksPath || !ksPass || !ksAlias || !fs.existsSync(ksPath))) {
        throw new Error('Server release signing keystore environment variables or keystore file are missing.');
      }

      job.status = 'preparing';
      job.progress = 15;
      appendLog(job, `Generating isolated Android project in ${jobDir}...`);
      persistJobMetadata(jobsRoot, job);

      generateAndroidProject(jobDir, config, iconBuffer);

      const assetsDir = path.join(jobDir, 'app', 'src', 'main', 'assets');
      const extractStats = extractWorkspaceZipSafely(workspaceZipBuffer, assetsDir);
      appendLog(
        job,
        `Extracted ${extractStats.extractedCount} asset(s), skipped ${extractStats.skippedUnsafeCount} unsafe entry(s).`
      );

      job.status = 'compiling';
      job.progress = 45;
      persistJobMetadata(jobsRoot, job);

      const tasks = ['--no-daemon', '--stacktrace'];
      const isDebug = config.buildVariant === 'debug';
      const wantApk = config.targetOutputs === 'apk' || config.targetOutputs === 'both';
      const wantAab = config.targetOutputs === 'aab' || config.targetOutputs === 'both';

      if (wantApk) {
        tasks.push(isDebug ? ':app:assembleDebug' : ':app:assembleRelease');
      }
      if (wantAab) {
        tasks.push(isDebug ? ':app:bundleDebug' : ':app:bundleRelease');
      }

      await runCommand(gradleBin, tasks, jobDir, job);

      job.status = 'signing';
      job.progress = 85;
      persistJobMetadata(jobsRoot, job);

      if (wantApk) {
        const apkDir = path.join(jobDir, 'app', 'build', 'outputs', 'apk', isDebug ? 'debug' : 'release');
        const compiledApk = locatePrimaryArtifact(apkDir, '.apk');
        if (!compiledApk) {
          throw new Error('APK output file not produced by Gradle.');
        }

        const finalApk = path.join(artifactsOutDir, `app-${config.buildVariant}.apk`);

        if (config.buildVariant === 'signed_release') {
          const alignedApk = path.join(jobDir, 'aligned-unsigned.apk');
          if (commandExistsSync(zipalignBin)) {
            await runCommand(zipalignBin, ['-p', '-f', '4', compiledApk, alignedApk], jobDir, job);
          } else {
            fs.copyFileSync(compiledApk, alignedApk);
            appendLog(job, 'zipalign not found on PATH; proceeding with Gradle output alignment.');
          }
          await runCommand(
            apksignerBin,
            [
              'sign',
              '--ks', ksPath,
              '--ks-pass', 'env:WEB2APK_KS_PASS',
              '--ks-key-alias', ksAlias,
              '--key-pass', 'env:WEB2APK_KEY_PASS',
              '--out', finalApk,
              alignedApk,
            ],
            jobDir,
            job,
            { WEB2APK_KS_PASS: ksPass, WEB2APK_KEY_PASS: keyPass }
          );
          await runCommand(apksignerBin, ['verify', finalApk], jobDir, job);
        } else {
          fs.copyFileSync(compiledApk, finalApk);
          if (config.buildVariant === 'release') {
            appendLog(job, 'Note: release variant built unsigned. Select Signed Release for Play/device install signing.');
          }
        }

        job.apkPath = finalApk;
        job.apkSizeBytes = fs.statSync(finalApk).size;
        job.apkSha256 = sha256File(finalApk);
        appendLog(job, `APK ready (${job.apkSizeBytes} bytes, sha256=${job.apkSha256.slice(0, 12)}...)`);
      }

      if (wantAab) {
        const aabDir = path.join(jobDir, 'app', 'build', 'outputs', 'bundle', isDebug ? 'debug' : 'release');
        const compiledAab = locatePrimaryArtifact(aabDir, '.aab');
        if (!compiledAab) {
          throw new Error('AAB output file not produced by Gradle.');
        }

        const finalAab = path.join(artifactsOutDir, `app-${config.buildVariant}.aab`);
        fs.copyFileSync(compiledAab, finalAab);

        if (config.buildVariant === 'signed_release') {
          await runCommand(
            jarsignerBin,
            [
              '-verbose',
              '-sigalg', 'SHA256withRSA',
              '-digestalg', 'SHA-256',
              '-keystore', ksPath,
              '-storepass:env', 'WEB2APK_KS_PASS',
              '-keypass:env', 'WEB2APK_KEY_PASS',
              finalAab,
              ksAlias,
            ],
            jobDir,
            job,
            { WEB2APK_KS_PASS: ksPass, WEB2APK_KEY_PASS: keyPass }
          );
        }

        if (commandExistsSync(bundletoolBin)) {
          await runCommand(bundletoolBin, ['validate', `--bundle=${finalAab}`], jobDir, job);
        }

        job.aabPath = finalAab;
        job.aabSizeBytes = fs.statSync(finalAab).size;
        job.aabSha256 = sha256File(finalAab);
        appendLog(job, `AAB ready (${job.aabSizeBytes} bytes, sha256=${job.aabSha256.slice(0, 12)}...)`);
      }

      // Remove heavy Gradle intermediate directories after extracting final artifacts
      fs.rmSync(path.join(jobDir, 'app', 'build', 'intermediates'), { recursive: true, force: true });
      fs.rmSync(path.join(jobDir, 'app', 'build', 'tmp'), { recursive: true, force: true });

      job.status = 'succeeded';
      job.progress = 100;
      appendLog(job, 'Build completed successfully.');
      persistJobMetadata(jobsRoot, job);
    } catch (err) {
      job.status = 'failed';
      job.error = err?.message || 'Build failed';
      appendLog(job, `ERROR: ${job.error}`);
      persistJobMetadata(jobsRoot, job);
    }
  }

  function pumpQueue() {
    while (activeCount < MAX_CONCURRENT_BUILDS && pendingQueue.length > 0) {
      const nextTask = pendingQueue.shift();
      activeCount += 1;
      executeBuildJob(nextTask).finally(() => {
        activeCount -= 1;
        pumpQueue();
      });
    }
  }

  function purgeExpiredJobs() {
    const cutoff = Date.now() - jobTtlMs;
    for (const [id, job] of jobs.entries()) {
      if (['succeeded', 'failed'].includes(job.status) && (job.updatedAt || job.createdAt || 0) < cutoff) {
        jobs.delete(id);
        fs.rmSync(path.join(jobsRoot, id), { recursive: true, force: true });
      }
    }
  }

  // Unauthenticated container liveness probe (for Cloud Run / Docker / Render / Railway)
  app.get('/healthz', (req, res) => {
    res.json({ ok: true, status: 'healthy' });
  });

  // Authenticated readiness & SDK probe used by the Android app
  app.get('/api/health', requireAuth, (req, res) => {
    const sdkRoot = findSdkRoot();
    const ksPath = process.env.RELEASE_KEYSTORE_PATH || '';
    const ksConfigured = Boolean(
      ksPath && process.env.RELEASE_KEYSTORE_PASS && process.env.RELEASE_KEY_ALIAS && fs.existsSync(ksPath)
    );
    res.json({
      ok: true,
      androidSdk: sdkRoot || 'Not configured',
      timeoutMs: buildTimeoutMs,
      maxConcurrentBuilds: MAX_CONCURRENT_BUILDS,
      activeJobs: activeCount,
      queuedJobs: pendingQueue.length,
      signedReleaseReady: ksConfigured,
      tools: {
        gradle: commandExistsSync(gradleBin),
        apksigner: commandExistsSync(apksignerBin),
        zipalign: commandExistsSync(zipalignBin),
        jarsigner: commandExistsSync(jarsignerBin),
        bundletool: commandExistsSync(bundletoolBin),
      },
    });
  });

  app.post(
    '/api/builds',
    requireAuth,
    upload.fields([
      { name: 'workspace_zip', maxCount: 1 },
      { name: 'app_icon', maxCount: 1 },
    ]),
    (req, res) => {
      try {
        purgeExpiredJobs();
        const rawConfig = JSON.parse(req.body?.config || '{}');
        const validatedConfig = validateBuildConfigPayload(rawConfig);
        if (validatedConfig.buildVariant === 'signed_release') {
          const ksPath = process.env.RELEASE_KEYSTORE_PATH || '';
          const ksPass = process.env.RELEASE_KEYSTORE_PASS || '';
          const ksAlias = process.env.RELEASE_KEY_ALIAS || '';
          if (!ksPath || !ksPass || !ksAlias || !fs.existsSync(ksPath)) {
            return res.status(400).json({
              error: 'Signed Release builds require RELEASE_KEYSTORE_PATH, RELEASE_KEYSTORE_PASS, and RELEASE_KEY_ALIAS on the server.',
            });
          }
        }
        const zipFile = req.files?.workspace_zip?.[0];
        if (!zipFile) {
          return res.status(400).json({ error: 'workspace_zip file part is required.' });
        }
        const iconBuffer = req.files?.app_icon?.[0]?.buffer || null;

        const buildId = crypto.randomBytes(6).toString('hex');
        const now = Date.now();
        const job = {
          id: buildId,
          status: 'queued',
          progress: 5,
          logs: '',
          error: null,
          createdAt: now,
          updatedAt: now,
          apkPath: null,
          aabPath: null,
          apkSizeBytes: 0,
          aabSizeBytes: 0,
          apkSha256: null,
          aabSha256: null,
        };
        appendLog(job, `Queued build ${buildId} for ${validatedConfig.packageName}`);
        jobs.set(buildId, job);
        persistJobMetadata(jobsRoot, job);

        pendingQueue.push({
          job,
          config: validatedConfig,
          workspaceZipBuffer: zipFile.buffer,
          iconBuffer,
        });
        setImmediate(pumpQueue);

        return res.status(202).json(serializeJob(job));
      } catch (err) {
        return res.status(400).json({ error: err?.message || 'Invalid build request.' });
      }
    }
  );

  app.get('/api/builds/:id', requireAuth, (req, res) => {
    if (!isValidBuildId(req.params.id)) {
      return res.status(400).json({ error: 'Invalid build ID format.' });
    }
    const job = jobs.get(req.params.id);
    if (!job) {
      return res.status(404).json({ error: 'Build job not found.' });
    }
    res.json(serializeJob(job));
  });

  app.get('/api/builds/:id/artifact', requireAuth, (req, res) => {
    if (!isValidBuildId(req.params.id)) {
      return res.status(400).json({ error: 'Invalid build ID format.' });
    }
    const job = jobs.get(req.params.id);
    if (!job) {
      return res.status(404).json({ error: 'Build job not found.' });
    }
    const type = req.query.type === 'aab' ? 'aab' : 'apk';
    const rawTargetPath = type === 'aab' ? job.aabPath : job.apkPath;
    if (!rawTargetPath || !fs.existsSync(rawTargetPath)) {
      return res.status(404).json({ error: `Requested ${type.toUpperCase()} artifact is not available.` });
    }
    const resolvedArtifact = path.resolve(rawTargetPath);
    const jobSandboxDir = path.resolve(jobsRoot, job.id);
    if (!resolvedArtifact.startsWith(jobSandboxDir + path.sep)) {
      return res.status(403).json({ error: 'Artifact path outside job sandbox.' });
    }
    res.download(resolvedArtifact, `web2apk-${job.id}.${type}`);
  });

  // Structured JSON error handler (catches Multer size/field errors cleanly)
  app.use((err, req, res, _next) => {
    const status = err?.code === 'LIMIT_FILE_SIZE' ? 413 : 400;
    res.status(status).json({ error: err?.message || 'Request failed.' });
  });

  return { app, jobs };
}

const isMainModule =
  process.argv[1] && import.meta.url === pathToFileURL(path.resolve(process.argv[1])).href;

if (isMainModule) {
  const { app } = createBuildServerApp();
  app.listen(DEFAULT_PORT, '0.0.0.0', () => {
    console.log(`Web2APK Pro isolated build worker listening on 0.0.0.0:${DEFAULT_PORT}`);
  });
}

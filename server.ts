import express from 'express';
import fs from 'fs';
import path from 'path';
import { fileURLToPath } from 'url';
import { createServer as createViteServer } from 'vite';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ANDROID_ROOT = path.resolve(__dirname, 'android');

interface FileEntry {
  path: string;
  name: string;
  size: number;
  lines: number;
  category: string;
  ext: string;
}

function classifyFile(relPath: string): string {
  if (relPath.startsWith('app/src/test/')) return 'Tests';
  if (relPath.includes('/presentation/')) return 'UI & Screens';
  if (relPath.includes('/data/')) return 'Data & Room';
  if (relPath.includes('/domain/')) return 'Domain Logic';
  if (relPath.includes('/service/')) return 'Battery Services';
  if (relPath.includes('/widget/')) return 'Widgets';
  if (relPath.includes('/util/')) return 'Utilities';
  if (relPath.includes('/res/values')) return 'Localization';
  if (relPath.includes('/res/')) return 'Resources';
  if (relPath.endsWith('.kts') || relPath.endsWith('.toml') || relPath.endsWith('.properties') || relPath.endsWith('.pro')) {
    return 'Gradle & Build';
  }
  if (relPath.endsWith('.md')) return 'Documentation';
  return 'Core';
}

function collectFiles(dir: string, baseDir: string = dir): FileEntry[] {
  if (!fs.existsSync(dir)) return [];
  const entries: FileEntry[] = [];
  for (const item of fs.readdirSync(dir, { withFileTypes: true })) {
    if (item.name === 'build' || item.name === '.gradle' || item.name === '.idea') continue;
    const full = path.join(dir, item.name);
    if (item.isDirectory()) {
      entries.push(...collectFiles(full, baseDir));
    } else if (item.isFile()) {
      const rel = path.relative(baseDir, full).replace(/\\/g, '/');
      const content = fs.readFileSync(full, 'utf8');
      const lines = content.split('\n').length;
      const stat = fs.statSync(full);
      entries.push({
        path: rel,
        name: item.name,
        size: stat.size,
        lines,
        category: classifyFile(rel),
        ext: path.extname(item.name).replace('.', ''),
      });
    }
  }
  return entries.sort((a, b) => a.path.localeCompare(b.path));
}

function safeResolveAndroidPath(relPath: string): string | null {
  if (!relPath || relPath.includes('\0')) return null;
  const normalized = path.normalize(relPath).replace(/^(\.\.(\/|\\|$))+/, '');
  const resolved = path.resolve(ANDROID_ROOT, normalized);
  if (!resolved.startsWith(ANDROID_ROOT + path.sep)) return null;
  if (!fs.existsSync(resolved) || !fs.statSync(resolved).isFile()) return null;
  return resolved;
}

function parseStringsXml(xml: string): Record<string, string> {
  const result: Record<string, string> = {};
  const regex = /<string\s+name="([^"]+)">([\s\S]*?)<\/string>/g;
  let match: RegExpExecArray | null;
  while ((match = regex.exec(xml)) !== null) {
    result[match[1]] = match[2].replace(/&amp;/g, '&').replace(/\\'/g, "'");
  }
  return result;
}

// Pure-Node zero-dependency ZIP builder (STORE mode) for BatteryPilot-Android.zip
const CRC_TABLE = new Uint32Array(256);
for (let i = 0; i < 256; i++) {
  let c = i;
  for (let k = 0; k < 8; k++) {
    c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  }
  CRC_TABLE[i] = c >>> 0;
}

function crc32(buf: Buffer): number {
  let c = 0xffffffff;
  for (let i = 0; i < buf.length; i++) {
    c = CRC_TABLE[(c ^ buf[i]) & 0xff] ^ (c >>> 8);
  }
  return (c ^ 0xffffffff) >>> 0;
}

function buildZipBuffer(files: Array<{ name: string; data: Buffer }>): Buffer {
  const localParts: Buffer[] = [];
  const centralParts: Buffer[] = [];
  let offset = 0;

  for (const file of files) {
    const nameBuf = Buffer.from(file.name, 'utf8');
    const crc = crc32(file.data);
    const size = file.data.length;

    const localHeader = Buffer.alloc(30);
    localHeader.writeUInt32LE(0x04034b50, 0);
    localHeader.writeUInt16LE(20, 4);
    localHeader.writeUInt16LE(0, 6);
    localHeader.writeUInt16LE(0, 8);
    localHeader.writeUInt16LE(0, 10);
    localHeader.writeUInt16LE(0, 12);
    localHeader.writeUInt32LE(crc, 14);
    localHeader.writeUInt32LE(size, 18);
    localHeader.writeUInt32LE(size, 22);
    localHeader.writeUInt16LE(nameBuf.length, 26);
    localHeader.writeUInt16LE(0, 28);

    localParts.push(localHeader, nameBuf, file.data);

    const centralHeader = Buffer.alloc(46);
    centralHeader.writeUInt32LE(0x02014b50, 0);
    centralHeader.writeUInt16LE(20, 4);
    centralHeader.writeUInt16LE(20, 6);
    centralHeader.writeUInt16LE(0, 8);
    centralHeader.writeUInt16LE(0, 10);
    centralHeader.writeUInt16LE(0, 12);
    centralHeader.writeUInt16LE(0, 14);
    centralHeader.writeUInt32LE(crc, 16);
    centralHeader.writeUInt32LE(size, 20);
    centralHeader.writeUInt32LE(size, 24);
    centralHeader.writeUInt16LE(nameBuf.length, 28);
    centralHeader.writeUInt16LE(0, 30);
    centralHeader.writeUInt16LE(0, 32);
    centralHeader.writeUInt16LE(0, 34);
    centralHeader.writeUInt16LE(0, 36);
    centralHeader.writeUInt32LE(0, 38);
    centralHeader.writeUInt32LE(offset, 42);

    centralParts.push(centralHeader, nameBuf);
    offset += localHeader.length + nameBuf.length + size;
  }

  const centralBuf = Buffer.concat(centralParts);
  const endRecord = Buffer.alloc(22);
  endRecord.writeUInt32LE(0x06054b50, 0);
  endRecord.writeUInt16LE(0, 4);
  endRecord.writeUInt16LE(0, 6);
  endRecord.writeUInt16LE(files.length, 8);
  endRecord.writeUInt16LE(files.length, 10);
  endRecord.writeUInt32LE(centralBuf.length, 12);
  endRecord.writeUInt32LE(offset, 16);
  endRecord.writeUInt16LE(0, 20);

  return Buffer.concat([...localParts, centralBuf, endRecord]);
}

async function startServer() {
  const app = express();
  const PORT = Number(process.env.PORT) || 3000;

  app.get('/api/project/tree', (_req, res) => {
    const files = collectFiles(ANDROID_ROOT);
    const totalLines = files.reduce((sum, f) => sum + f.lines, 0);
    const totalBytes = files.reduce((sum, f) => sum + f.size, 0);
    const kotlinFiles = files.filter((f) => f.ext === 'kt').length;
    const xmlFiles = files.filter((f) => f.ext === 'xml').length;
    res.json({
      fileCount: files.length,
      kotlinFiles,
      xmlFiles,
      totalLines,
      totalBytes,
      files,
    });
  });

  app.get('/api/project/file', (req, res) => {
    const relPath = typeof req.query.path === 'string' ? req.query.path : '';
    const resolved = safeResolveAndroidPath(relPath);
    if (!resolved) {
      res.status(404).json({ error: 'File not found' });
      return;
    }
    const content = fs.readFileSync(resolved, 'utf8');
    res.json({ path: relPath, content });
  });

  app.get('/api/project/strings', (_req, res) => {
    const enPath = safeResolveAndroidPath('app/src/main/res/values/strings.xml');
    const bnPath = safeResolveAndroidPath('app/src/main/res/values-bn/strings.xml');
    const en = enPath ? parseStringsXml(fs.readFileSync(enPath, 'utf8')) : {};
    const bn = bnPath ? parseStringsXml(fs.readFileSync(bnPath, 'utf8')) : {};
    const keys = Array.from(new Set([...Object.keys(en), ...Object.keys(bn)]));
    res.json({
      pairs: keys.map((key) => ({ key, en: en[key] ?? '', bn: bn[key] ?? '' })),
    });
  });

  app.get('/api/project/download', (_req, res) => {
    const entries = collectFiles(ANDROID_ROOT);
    const zipInputs = entries.map((entry) => ({
      name: `BatteryPilot-Android/${entry.path}`,
      data: fs.readFileSync(path.join(ANDROID_ROOT, entry.path)),
    }));
    const zipBuffer = buildZipBuffer(zipInputs);
    res.setHeader('Content-Type', 'application/zip');
    res.setHeader('Content-Disposition', 'attachment; filename="BatteryPilot-Android.zip"');
    res.setHeader('Content-Length', String(zipBuffer.length));
    res.send(zipBuffer);
  });

  if (process.env.NODE_ENV === 'production') {
    const distPath = path.resolve(__dirname, 'dist');
    app.use(express.static(distPath));
    app.get('*', (_req, res) => {
      res.sendFile(path.join(distPath, 'index.html'));
    });
  } else {
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`BatteryPilot project hub running on http://0.0.0.0:${PORT}`);
  });
}

startServer();

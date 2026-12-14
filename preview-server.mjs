import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';

const PORT = Number(process.env.PORT || 3000);
const ROOT_DIR = process.cwd();
const APP_SRC_DIR = path.join(ROOT_DIR, 'app', 'src');
const WEB_INDEX = path.join(ROOT_DIR, 'web', 'index.html');

function listProjectFiles(dir, base = ROOT_DIR) {
  if (!fs.existsSync(dir)) return [];
  const results = [];
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      results.push(...listProjectFiles(full, base));
    } else if (/\.(kt|xml|kts|md|properties)$/i.test(entry.name)) {
      results.push(path.relative(base, full));
    }
  }
  return results.sort();
}

const server = http.createServer((req, res) => {
  const url = new URL(req.url || '/', `http://localhost:${PORT}`);

  if (url.pathname === '/api/files') {
    const files = [
      ...listProjectFiles(APP_SRC_DIR),
      'build.gradle.kts',
      'app/build.gradle.kts',
      'settings.gradle.kts',
      'README.md',
    ].filter((p) => fs.existsSync(path.join(ROOT_DIR, p)));

    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
    res.end(JSON.stringify({ files }));
    return;
  }

  if (url.pathname === '/api/file') {
    const relPath = url.searchParams.get('path') || '';
    const resolved = path.resolve(ROOT_DIR, relPath);
    if (!resolved.startsWith(ROOT_DIR) || !fs.existsSync(resolved) || fs.statSync(resolved).isDirectory()) {
      res.writeHead(404, { 'Content-Type': 'application/json; charset=utf-8' });
      res.end(JSON.stringify({ error: 'File not found' }));
      return;
    }
    const content = fs.readFileSync(resolved, 'utf8');
    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
    res.end(JSON.stringify({ path: relPath, content }));
    return;
  }

  if (url.pathname === '/' || url.pathname === '/index.html') {
    const html = fs.readFileSync(WEB_INDEX, 'utf8');
    res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
    res.end(html);
    return;
  }

  res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
  res.end('Not found');
});

server.listen(PORT, '0.0.0.0', () => {
  console.log(`FloatType Android Project Companion running on http://0.0.0.0:${PORT}`);
});

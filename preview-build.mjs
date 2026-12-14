import fs from 'node:fs';
import path from 'node:path';

const rootDir = process.cwd();
const androidManifest = path.join(rootDir, 'app', 'src', 'main', 'AndroidManifest.xml');
const buildGradle = path.join(rootDir, 'app', 'build.gradle.kts');
const webIndex = path.join(rootDir, 'web', 'index.html');
const distDir = path.join(rootDir, 'dist');

for (const required of [androidManifest, buildGradle, webIndex]) {
  if (!fs.existsSync(required)) {
    console.error(`Missing required project file: ${required}`);
    process.exit(1);
  }
}

fs.mkdirSync(distDir, { recursive: true });
fs.copyFileSync(webIndex, path.join(distDir, 'index.html'));
console.log('Verified Android project structure and built web companion bundle in dist/.');

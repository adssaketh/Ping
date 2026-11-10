// Builds the bundled business-logo pack: native/app/src/main/assets/logos/<brandKey>.webp (192x192, transparent).
// Usage (from native/): npm i --no-save sharp simple-icons   (in a scratch folder), then
//   NODE_PATH=<scratch>/node_modules node tools/logos/build-pack.mjs
// Inputs: tools/logos/pack.json (what goes in, licence and source of each logo) and tools/logos/src/ (the Commons files,
// kept in the repo so the pack can be rebuilt offline). Output is committed; CI does not rebuild it.
import fs from 'fs'; import path from 'path'; import { createRequire } from 'module';
// ESM ignores NODE_PATH, so the scratch-folder packages are loaded with require
const require = createRequire(process.env.NODE_PATH ? process.env.NODE_PATH + '/x.js' : import.meta.url);
const sharp = require('sharp');
const here = path.dirname(new URL(import.meta.url).pathname);
const cfg = JSON.parse(fs.readFileSync(path.join(here, 'pack.json'), 'utf8'));
const out = path.join(here, '../../app/src/main/assets/logos');
fs.mkdirSync(out, { recursive: true });
const S = cfg.size, inner = Math.round(S * (1 - 2 * cfg.padding));
for (const it of cfg.items) {
  let input;
  if (it.source === 'simple-icons') {
    const svg = fs.readFileSync(path.join(process.env.NODE_PATH, 'simple-icons', 'icons', it.slug + '.svg'), 'utf8')
      .replace('<svg ', `<svg fill="#${it.hex}" `);
    input = Buffer.from(svg);
  } else input = fs.readFileSync(path.join(here, it.file));
  const meta = await sharp(input).metadata();
  // vector files: pick a density that gives about 1200 px on the long side (some files are 3500 px wide)
  const density = Math.max(30, Math.min(400, Math.round(72 * 1200 / Math.max(meta.width || 1, meta.height || 1))));
  let img = sharp(input, { density });
  const big = await img.resize({ width: 1200, height: 1200, fit: 'inside', withoutEnlargement: false }).png().toBuffer();
  let work = sharp(big);
  if (it.crop) {
    const m = await work.metadata(); const [x0, y0, x1, y1] = it.crop;
    work = sharp(await work.extract({ left: Math.round(x0 * m.width), top: Math.round(y0 * m.height), width: Math.max(1, Math.round((x1 - x0) * m.width)), height: Math.max(1, Math.round((y1 - y0) * m.height)) }).png().toBuffer());
  }
  // cut transparent / white margins so every logo uses the same share of the circle
  const trimmed = await work.trim({ threshold: 10 }).png().toBuffer().catch(() => work.png().toBuffer());
  const fitted = await sharp(trimmed).resize(inner, inner, { fit: 'contain', background: { r: 0, g: 0, b: 0, alpha: 0 } }).png().toBuffer();
  await sharp({ create: { width: S, height: S, channels: 4, background: { r: 0, g: 0, b: 0, alpha: 0 } } })
    .composite([{ input: fitted, gravity: 'centre' }]).webp({ quality: 92, alphaQuality: 100 }).toFile(path.join(out, it.key + '.webp'));
}
console.log('built', cfg.items.length);

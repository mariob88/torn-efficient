// Regenerates the torn-efficient launcher icon set from the synthwave brand
// palette (docs-site/public/og.svg): sliced retro sun on a void gradient with
// a starfield and a purple perspective grid.
//
// Usage:  node tools/app-icon/generate-icons.mjs   (requires rsvg-convert)
//
// Outputs:
//   - master.svg / round.svg / legacy.svg: design sources (full-bleed square /
//     circular clip / rounded-square clip for the pre-API-26 legacy icon)
//   - docs-site/src/assets/logo.svg: docs-site header logo (copy of the master scene)
//   - app/src/main/res/mipmap-<density>/ic_launcher{,_round}.png (48..192 px)
//   - app/src/main/res/drawable/ic_launcher_{background,foreground}.xml
//     (adaptive-icon layers: scene behind, sun in front)
import { writeFileSync, mkdirSync } from "node:fs";
import { execFileSync } from "node:child_process";
import { fileURLToPath } from "node:url";
import { dirname, join } from "node:path";

const root = join(dirname(fileURLToPath(import.meta.url)), "..", "..");
const here = dirname(fileURLToPath(import.meta.url));
const res = join(root, "app", "src", "main", "res");

// --- brand palette (straight from docs-site/public/og.svg) ---
const VOID_TOP = "#0b0820";
const VOID_BOTTOM = "#05030f";
const SUN_STOPS = [
  [0, "#ffe29a"],
  [0.55, "#ff9a62"],
  [1, "#ff4d8d"],
];
const GRID = "#7a3cff";
const STAR = "#f6f2ff";

// Retro-sun stripe gaps, as fractions of the sun diameter measured from its top
// edge (mirrors the mask rects in og.svg).
const GAP_F = [0.7652, 0.8217, 0.8826, 0.9478, 1.0174];
const GAP_T = [0.0152, 0.0196, 0.0239, 0.0283, 0.0326];

// Horizontal bands of the circle that remain after the gaps cut it.
function bands() {
  const out = [];
  let cursor = 0;
  for (let i = 0; i < GAP_F.length; i++) {
    const gapTop = Math.min(1, GAP_F[i]);
    if (gapTop > cursor) out.push([cursor, gapTop]);
    cursor = Math.min(1, GAP_F[i] + GAP_T[i]);
    if (cursor >= 1) break;
  }
  if (cursor < 1) out.push([cursor, 1]);
  return out;
}

const r2 = (n) => Math.round(n * 100) / 100;

// One horizontal slice of a circle: straight top/bottom chords, arc sides.
function bandPath(cx, cy, R, f0, f1) {
  const D = 2 * R;
  const top = cy - R;
  const y0 = top + D * f0;
  const y1 = top + D * f1;
  const w = (y) => Math.sqrt(Math.max(0, R * R - (y - cy) ** 2));
  const w0 = w(y0);
  const w1 = w(y1);
  return [
    `M${r2(cx - w0)},${r2(y0)}`,
    `L${r2(cx + w0)},${r2(y0)}`,
    `A${R},${R} 0 0 1 ${r2(cx + w1)},${r2(y1)}`,
    `L${r2(cx - w1)},${r2(y1)}`,
    `A${R},${R} 0 0 1 ${r2(cx - w0)},${r2(y0)}`,
    "Z",
  ].join(" ");
}

// --- 1024 master scene ---
const S = 1024;
const cx = 512,
  cy = 512,
  R = 340;
const sunTop = cy - R,
  sunBottom = cy + R;
const horizon = 780;

const stars = [
  [80, 70, 3, 0.9], [200, 130, 2, 0.7], [320, 55, 2.5, 0.95],
  [460, 100, 2, 0.65], [580, 45, 3, 0.9], [700, 120, 2, 0.7],
  [820, 75, 2.5, 0.85], [930, 140, 2, 0.6], [955, 60, 2.5, 0.9],
  [140, 200, 2, 0.6], [640, 180, 1.8, 0.55], [980, 210, 2, 0.6],
  [400, 160, 1.8, 0.55], [760, 230, 1.8, 0.55], [60, 300, 2, 0.5],
  [964, 320, 2, 0.5],
];

const perspX = [-4, -3, -2, -1, 0, 1, 2, 3, 4].map((k) => 512 + k * 240);
const horizY = [794, 816, 844, 882, 936];

const scene = `
  <defs>
    <linearGradient id="void" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0" stop-color="${VOID_TOP}"/>
      <stop offset="1" stop-color="${VOID_BOTTOM}"/>
    </linearGradient>
    <linearGradient id="sun" gradientUnits="userSpaceOnUse" x1="0" y1="${sunTop}" x2="0" y2="${sunBottom}">
      ${SUN_STOPS.map(([o, c]) => `<stop offset="${o}" stop-color="${c}"/>`).join("")}
    </linearGradient>
    <linearGradient id="gridfade" gradientUnits="userSpaceOnUse" x1="0" y1="${horizon}" x2="0" y2="${S}">
      <stop offset="0" stop-color="${GRID}" stop-opacity=".55"/>
      <stop offset="1" stop-color="${GRID}" stop-opacity="0"/>
    </linearGradient>
    <clipPath id="circ"><circle cx="${cx}" cy="${cy}" r="${S / 2}"/></clipPath>
  </defs>
  <rect width="${S}" height="${S}" fill="url(#void)"/>
  <g fill="${STAR}">
    ${stars.map(([x, y, rr, o]) => `<circle cx="${x}" cy="${y}" r="${rr}" opacity="${o}"/>`).join("")}
  </g>
  <g fill="url(#sun)">
    ${bands()
      .map(([f0, f1]) => `<path d="${bandPath(cx, cy, R, f0, f1)}"/>`)
      .join("\n    ")}
  </g>
  <g stroke="url(#gridfade)" stroke-width="2.5">
    ${perspX.map((x) => `<line x1="512" y1="${horizon}" x2="${x}" y2="${S}"/>`).join("")}
  </g>
  <g stroke="${GRID}" stroke-opacity=".35" stroke-width="2">
    ${horizY.map((y) => `<line x1="0" y1="${y}" x2="${S}" y2="${y}"/>`).join("")}
  </g>`;

const master = `<svg xmlns="http://www.w3.org/2000/svg" width="${S}" height="${S}" viewBox="0 0 ${S} ${S}">${scene}</svg>`;
const round = `<svg xmlns="http://www.w3.org/2000/svg" width="${S}" height="${S}" viewBox="0 0 ${S} ${S}"><g clip-path="url(#circ)">${scene}</g></svg>`;
// Pre-API-26 launcher icons have no adaptive mask, so the legacy square icon
// carries its own rounded silhouette instead of filling every pixel.
const legacy = `<svg xmlns="http://www.w3.org/2000/svg" width="${S}" height="${S}" viewBox="0 0 ${S} ${S}"><defs><clipPath id="rounded"><rect width="${S}" height="${S}" rx="22%" ry="22%"/></clipPath></defs><g clip-path="url(#rounded)">${scene}</g></svg>`;

// --- Android VectorDrawable adaptive-icon layers (108dp viewport) ---
// Background layer: full-bleed scene (void, stars, grid), scaled uniformly.
const K = 108 / S;
const sc = (n) => r2(n * K);
const fgStars = stars
  .map(([x, y, rr, o]) => {
    const sx = sc(x),
      sy = sc(y),
      rp = Math.max(0.4, rr * K);
    return `      <path android:pathData="M${r2(sx - rp)},${sy} A${rp},${rp} 0 1 1 ${r2(sx + rp)},${sy} A${rp},${rp} 0 1 1 ${r2(sx - rp)},${sy} Z" android:fillColor="${STAR}" android:fillAlpha="${o}"/>`;
  })
  .join("\n");
const fgPersp = perspX
  .map(
    (x) =>
      `      <path android:pathData="M54,${sc(horizon)} L${sc(x)},108" android:strokeColor="${GRID}" android:strokeWidth="0.3" android:strokeAlpha="0.45"/>`
  )
  .join("\n");
const fgHoriz = horizY
  .map(
    (y) =>
      `      <path android:pathData="M0,${sc(y)} L108,${sc(y)}" android:strokeColor="${GRID}" android:strokeWidth="0.25" android:strokeAlpha="0.3"/>`
  )
  .join("\n");

const background = `<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- Void gradient, starfield and perspective grid from docs-site/public/og.svg. -->
    <path android:pathData="M0,0 L108,0 L108,108 L0,108 Z">
      <aapt:attr name="android:fillColor">
        <gradient android:type="linear" android:startX="0" android:startY="0" android:endX="0" android:endY="108">
          <item android:offset="0" android:color="${VOID_TOP}"/>
          <item android:offset="1" android:color="${VOID_BOTTOM}"/>
        </gradient>
      </aapt:attr>
    </path>
${fgStars}
${fgPersp}
${fgHoriz}
</vector>
`;

// Foreground layer: the sliced sun only, inside the adaptive safe zone.
const FC = 54,
  FR = 32;
const grad = `
        <aapt:attr name="android:fillColor">
          <gradient android:type="linear" android:startX="${FC}" android:startY="${FC - FR}" android:endX="${FC}" android:endY="${FC + FR}">
            ${SUN_STOPS.map(([o, c]) => `<item android:offset="${o}" android:color="${c}"/>`).join("")}
          </gradient>
        </aapt:attr>`;

const foreground = `<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- Retro sliced sun, brand palette from docs-site/public/og.svg. -->
    <group>
      ${bands()
        .map(
          ([f0, f1]) =>
            `      <path
          android:pathData="${bandPath(FC, FC, FR, f0, f1)}">${grad}
      </path>`
        )
        .join("\n")}
    </group>
</vector>
`;

// --- write everything ---
const densities = [
  ["mdpi", 48],
  ["hdpi", 72],
  ["xhdpi", 96],
  ["xxhdpi", 144],
  ["xxxhdpi", 192],
];
writeFileSync(join(here, "master.svg"), master);
writeFileSync(join(here, "round.svg"), round);
writeFileSync(join(here, "legacy.svg"), legacy);
// Docs-site header logo (imported as a Vite asset via the Starlight `logo` config).
writeFileSync(join(root, "docs-site", "src", "assets", "logo.svg"), master);
writeFileSync(join(res, "drawable", "ic_launcher_background.xml"), background);
writeFileSync(join(res, "drawable", "ic_launcher_foreground.xml"), foreground);
for (const [name, size] of densities) {
  const dir = join(res, `mipmap-${name}`);
  mkdirSync(dir, { recursive: true });
  for (const variant of ["ic_launcher", "ic_launcher_round"]) {
    const svgPath = join(here, variant === "ic_launcher" ? "legacy.svg" : "round.svg");
    const out = join(dir, `${variant}.png`);
    execFileSync("rsvg-convert", ["-w", String(size), "-h", String(size), svgPath, "-o", out]);
  }
}
console.log("wrote master.svg, round.svg, legacy.svg, adaptive vectors and 10 density PNGs");
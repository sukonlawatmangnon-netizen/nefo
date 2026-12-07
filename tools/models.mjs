// Generates GeckoLib models (.geo.json), textures, glow masks and animations for every entity.
import { Canvas, rng, hash2, vnoise, mix, mul, hex, write, ASSETS } from './lib.mjs';

const PI = Math.PI;
const r2 = (n) => +n.toFixed(3);

/* ───────────────────────── Model container ───────────────────────── */
class Model {
  constructor(id) { this.id = id; this.bones = new Map(); }
  bone(name, parent, pivot, rot = [0, 0, 0]) { this.bones.set(name, { name, parent, pivot, rot, cubes: [] }); return name; }
  cube(bone, o, s, mat, opt = {}) {
    const c = { o, s: s.map((v) => Math.max(1, Math.round(v))), sizeF: s, mat, opt };
    if (!this.bones.has(bone)) throw new Error('no bone ' + bone);
    this.bones.get(bone).cubes.push(c);
    return c;
  }
  allCubes() { const l = []; for (const b of this.bones.values()) l.push(...b.cubes); return l; }

  pack() {
    const cubes = this.allCubes();
    for (const size of [64, 128, 256, 512, 1024]) {
      const order = [...cubes].sort((a, b) => (b.s[1] + b.s[2]) - (a.s[1] + a.s[2]));
      let x = 0, y = 0, rowH = 0, ok = true;
      for (const c of order) {
        const [w, h, d] = c.s;
        const bw = 2 * (d + w), bh = d + h;
        if (bw > size) { ok = false; break; }
        if (x + bw > size) { x = 0; y += rowH; rowH = 0; }
        c.uv = [x, y]; c.bw = bw; c.bh = bh;
        x += bw; rowH = Math.max(rowH, bh);
        if (y + rowH > size) { ok = false; break; }
      }
      if (ok) { this.tex = size; return; }
    }
    throw new Error('cannot pack ' + this.id);
  }

  geo() {
    const bones = [];
    for (const b of this.bones.values()) {
      const o = { name: b.name, pivot: b.pivot };
      if (b.parent) o.parent = b.parent;
      if (b.rot.some((v) => v)) o.rotation = b.rot;
      if (b.cubes.length) {
        o.cubes = b.cubes.map((c) => {
          const q = { origin: c.o.map(r2), size: c.s, uv: c.uv };
          if (c.opt.rot) { q.pivot = c.opt.pivot ?? c.o.map((v, i) => v + c.s[i] / 2); q.rotation = c.opt.rot; }
          if (c.opt.inflate) q.inflate = c.opt.inflate;
          return q;
        });
      }
      bones.push(o);
    }
    return {
      format_version: '1.12.0',
      'minecraft:geometry': [{
        description: { identifier: `geometry.${this.id}`, texture_width: this.tex, texture_height: this.tex,
          visible_bounds_width: 12, visible_bounds_height: 12, visible_bounds_offset: [0, 3, 0] },
        bones,
      }],
    };
  }

  paint() {
    const tex = new Canvas(this.tex, this.tex);
    const glow = new Canvas(this.tex, this.tex);
    let ci = 0;
    for (const c of this.allCubes()) {
      ci++;
      const [w, h, d] = c.s;
      const [u, v] = c.uv;
      const faces = [
        ['E', u, v + d, d, h], ['N', u + d, v + d, w, h], ['W', u + d + w, v + d, d, h], ['S', u + 2 * d + w, v + d, w, h],
        ['T', u + d, v, w, d], ['B', u + d + w, v, w, d],
      ];
      faces.forEach(([face, fx0, fy0, fw, fh], fi) => {
        for (let y = 0; y < fh; y++) for (let x = 0; x < fw; x++) {
          const ctx = { face, fi, x, y, fw, fh, c, ci, w, h, d, seed: ci * 13 + fi };
          let col = c.opt.paint ? c.opt.paint(ctx) : null;
          if (!col) col = c.mat(ctx);
          if (!col) continue;
          let shade = face === 'T' ? 1.08 : face === 'B' ? 0.72 : face === 'N' || face === 'S' ? 0.95 : 0.85;
          const edge = Math.min(x, y, fw - 1 - x, fh - 1 - y);
          if (edge === 0 && !c.opt.flat) shade *= 0.9;
          const out = [col[0] * shade, col[1] * shade, col[2] * shade, col[3] ?? 255];
          if (col[4]) { out[0] = col[0]; out[1] = col[1]; out[2] = col[2]; glow.set(fx0 + x, fy0 + y, [col[0], col[1], col[2], 255]); }
          tex.set(fx0 + x, fy0 + y, out);
        }
      });
    }
    return { tex, glow };
  }
}

/* ───────────────────────── Materials ───────────────────────── */
const wool = (base, lo = 0.7) => (c) => {
  const n1 = hash2(Math.floor(c.x / 2) + c.fi * 17, Math.floor(c.y / 2), c.seed);
  const n2 = vnoise(c.x / 3 + c.fi * 9, c.y / 3, c.seed + 3);
  const curl = Math.sin((c.x + n2 * 6) * 1.3) * Math.sin((c.y + n2 * 6) * 1.1);
  const f = lo + (1 - lo) * n2 + 0.12 * curl + 0.12 * (n1 - 0.5);
  return mul(base, f);
};
const tattered = (base, bloodTint = [96, 30, 40]) => (c) => {
  const n = vnoise(c.x / 2.5 + c.fi * 5, c.y / 2.5, c.seed);
  const n2 = hash2(c.x, c.y, c.seed);
  if (n > 0.72) return mix(bloodTint, [60, 14, 24], n2);
  const f = 0.6 + 0.5 * n + 0.15 * (n2 - 0.5);
  return mul(base, f);
};
const flesh = (c) => {
  const n = vnoise(c.x / 2, c.y / 3, c.seed);
  const vein = Math.abs(Math.sin((c.x + n * 8) * 0.9)) < 0.12 ? 1 : 0;
  return vein ? [140, 40, 58] : mix([78, 20, 34], [118, 36, 50], n);
};
const bone = (c) => {
  const n = vnoise(c.x / 2, c.y / 4, c.seed);
  return mix([164, 154, 134], [226, 218, 198], n);
};
const hoof = (c) => mul([48, 40, 48], 0.7 + 0.5 * hash2(c.x, c.y, c.seed));
const claw = (c) => mix([34, 22, 40], [92, 66, 96], (c.y / Math.max(1, c.fh)) * 0.8);
const skin = (base) => (c) => mul(base, 0.9 + 0.2 * vnoise(c.x / 3, c.y / 3, c.seed));
const skinSheep = skin([214, 196, 184]);
const skinW = skin([238, 234, 224]);
const skinB = (c) => {
  const n = vnoise(c.x / 3, c.y / 4, c.seed);
  const f = mix([22, 22, 30], [52, 46, 62], n);
  if (c.x % 9 === 4 && c.y % 5 === 2) return [90, 80, 110];
  return f;
};
const gold = (c) => {
  const n = vnoise(c.x / 2, c.y / 2, c.seed);
  const pat = (c.x + c.y) % 6 === 0 ? 0.75 : 1;
  return mul(mix([176, 130, 40], [250, 214, 110], n), pat);
};
const horn = (c) => {
  const t = c.y / Math.max(1, c.fh);
  return mix([18, 50, 58], [70, 140, 140], t * 0.7 + 0.2 * hash2(c.x, c.y, c.seed));
};
const petal = (a, b) => (c) => {
  const dx = (c.x - c.fw / 2) / c.fw, dy = (c.y - c.fh / 2) / c.fh;
  return mix(a, b, Math.min(1, Math.sqrt(dx * dx + dy * dy) * 1.8 + 0.1 * hash2(c.x, c.y, c.seed)));
};
const cloudMat = (c) => {
  const n = vnoise(c.x / 3, c.y / 3, c.seed);
  const v = 150 + n * 90;
  return [v * 0.98, v * 0.92, v * 1.0, 255];
};
const leaf = (c) => mul([60, 130, 70], 0.7 + 0.5 * vnoise(c.x / 2, c.y / 2, c.seed));
const mudplate = (c) => {
  const n = vnoise(c.x / 2, c.y / 2, c.seed);
  return mix([120, 106, 90], [186, 170, 146], n);
};

/* Face painters */
const sheepFace = (wcol, eye = [30, 30, 40], glowEye = false, skinCol = [236, 226, 216]) => (c) => {
  if (c.face === 'N') {
    const mx = c.fw / 2;
    const ey = Math.floor(c.fh * 0.35);
    const ex = Math.max(1, Math.round(c.fw * 0.2));
    const eyeW = Math.max(2, Math.round(c.fw * 0.2));
    for (const sx of [mx - ex - eyeW, mx + ex]) {
      if (c.x >= sx && c.x < sx + eyeW && c.y >= ey && c.y < ey + Math.max(2, eyeW - 1)) {
        return glowEye ? [235, 245, 255, 255, 1] : eye;
      }
    }
    // nostrils
    const ny = Math.floor(c.fh * 0.78);
    if (c.y === ny && (Math.abs(c.x - mx) === 1 || Math.abs(c.x - mx) === 2)) return [90, 60, 66];
    if (c.y >= c.fh * 0.7) return mul(skinCol, 0.92);
    return mul(skinCol, 0.96 + 0.08 * hash2(c.x, c.y, c.seed));
  }
  return mul(skinCol, 0.85 + 0.2 * vnoise(c.x / 2, c.y / 2, c.seed));
};
const maskFace = (c) => {
  const base = mul([240, 238, 232], 0.94 + 0.08 * vnoise(c.x / 2, c.y / 2, c.seed));
  if (c.face !== 'N') return base;
  const mx = c.fw / 2;
  if (Math.abs(c.x - mx + 0.5) < 1 && c.y >= 1 && c.y <= 3) return [255, 60, 70, 255, 1]; // gem
  if (Math.abs(c.x - mx + 0.5) < 2 && c.y === 2) return [255, 90, 100, 255, 1];
  if (c.y === Math.floor(c.fh * 0.55) && (c.x < mx - 1 || c.x > mx) && c.x > 0 && c.x < c.fw - 1) return [255, 120, 80, 255, 1];
  if (c.x === Math.floor(mx) && c.y > c.fh * 0.4 && c.y < c.fh * 0.8) return [200, 190, 180];
  return base;
};
const ornament = (c) => {
  const cx = c.fw / 2, cy = c.fh * 0.45;
  const dx = c.x - cx + 0.5, dy = c.y - cy;
  const dist = Math.sqrt(dx * dx + dy * dy);
  if (c.face === 'N' || c.face === 'S') {
    if (dist < 1.6) return [255, 50, 60, 255, 1];
    const sw = Math.sin(Math.abs(dx) * 0.9 + dy * 0.5) + Math.sin(dist * 1.2);
    if (Math.abs(sw) < 0.35) return [220, 172, 70];
    if (Math.abs(dx) < 0.6) return [210, 160, 60];
  }
  return mul([232, 226, 214], 0.94 + 0.1 * vnoise(c.x / 2, c.y / 2, c.seed));
};
const beltEye = (c) => {
  if (c.face === 'N') {
    const dx = c.x - c.fw / 2 + 0.5, dy = c.y - c.fh / 2 + 0.5;
    const r = Math.sqrt(dx * dx + dy * dy);
    if (r < 1.2) return [255, 250, 200, 255, 1];
    if (r < 2.2) return [255, 140, 40, 255, 1];
  }
  return gold(c);
};
const circlePaint = (accent) => (c) => {
  if (c.face !== 'N' && c.face !== 'S') return [0, 0, 0, 0];
  const R = c.fw / 2;
  const dx = c.x + 0.5 - R, dy = c.y + 0.5 - c.fh / 2;
  const r = Math.sqrt(dx * dx + dy * dy) / R;
  const a = Math.atan2(dy, dx);
  const col = [...accent, 255, 1];
  const ring = (rad, th = 0.012) => Math.abs(r - rad) < th * (R > 40 ? 1.5 : 2.2);
  if (ring(0.98, 0.014) || ring(0.93) || ring(0.62) || ring(0.38, 0.01)) return col;
  if (r < 0.93 && r > 0.66) {
    const seg = Math.floor(((a + PI) / (2 * PI)) * 36);
    const f = ((a + PI) / (2 * PI)) * 36 - seg;
    if (f > 0.35 && f < 0.65 && (seg % 2 === 0 ? r > 0.72 && r < 0.88 : r > 0.76 && r < 0.84)) return col; // runes
  }
  // hexagram
  for (let k = 0; k < 2; k++) {
    const ang = (k * PI) / 3;
    for (let j = 0; j < 3; j++) {
      const th = ang + (j * 2 * PI) / 3;
      const nx = Math.cos(th + PI / 2), ny = Math.sin(th + PI / 2);
      const proj = dx * nx + dy * ny;
      if (Math.abs(proj / R - 0.31) < 0.012 * 1.6 && r < 0.62) return col;
    }
  }
  if (r < 0.1) return col;
  return [0, 0, 0, 0];
};
const groundCirclePaint = (c) => {
  if (c.face !== 'T') return [0, 0, 0, 0];
  const R = c.fw / 2;
  const dx = c.x + 0.5 - R, dy = c.y + 0.5 - R;
  const r = Math.sqrt(dx * dx + dy * dy) / R;
  const a = Math.atan2(dy, dx);
  const col = [255, 214, 120, 255, 1];
  if (Math.abs(r - 0.97) < 0.02 || Math.abs(r - 0.85) < 0.012 || Math.abs(r - 0.5) < 0.012) return col;
  if (r > 0.6 && r < 0.83 && Math.abs(Math.sin(a * 8)) < 0.12) return col;
  if (r < 0.5 && Math.abs(Math.sin(a * 5 + 0.7)) < 0.07) return col;
  return [0, 0, 0, 0];
};
const mixMat = (pairs) => (c) => {
  const h = hash2(c.x, c.y, c.seed);
  let acc = 0;
  for (const [p, m] of pairs) { acc += p; if (h < acc) return m(c); }
  return pairs[pairs.length - 1][1](c);
};

/* ───────────────────────── helpers ───────────────────────── */
function tufts(m, boneName, rand, count, region, size, mat, spread = 40) {
  const [x0, x1, y0, y1, z0, z1] = region;
  for (let i = 0; i < count; i++) {
    const s = size * (0.6 + rand() * 0.8);
    const o = [x0 + rand() * (x1 - x0) - s / 2, y0 + rand() * (y1 - y0) - s / 2, z0 + rand() * (z1 - z0) - s / 2];
    m.cube(boneName, o, [s, s * (0.8 + rand() * 0.9), s], mat,
      { rot: [(rand() - 0.5) * spread * 2, (rand() - 0.5) * spread * 2, (rand() - 0.5) * spread * 2] });
  }
}
function spike(m, boneName, base, dir, len, th, mat, segs = 4, curl = 0) {
  // Chain of shrinking cubes forming a curved spike/horn. dir=[dx,dy,dz] normalized-ish
  let p = [...base];
  let [dx, dy, dz] = dir;
  const n = Math.hypot(dx, dy, dz); dx /= n; dy /= n; dz /= n;
  const step = len / segs;
  for (let i = 0; i < segs; i++) {
    const t = th * (1 - i / (segs + 0.7)) + 0.8;
    const rx = -Math.atan2(dz, Math.hypot(dx, dy)) * 57.3 * 0 + Math.atan2(dy, Math.hypot(dx, dz)) * 0;
    // orient the cube along the direction using yaw/pitch approximations
    const pitch = Math.atan2(-dz, dy) * 57.3;  // rotation about X to tilt from +Y toward -Z/+Z
    const roll = Math.atan2(dx, Math.hypot(dy, dz)) * -57.3; // about Z
    m.cube(boneName, [p[0] - t / 2, p[1], p[2] - t / 2], [t, step + 0.6, t], mat,
      { rot: [-pitch * 0 + pitch, 0, roll], pivot: [p[0], p[1], p[2]] });
    p = [p[0] + dx * step, p[1] + dy * step, p[2] + dz * step];
    // curl bends the direction progressively
    const ny = dy * Math.cos(curl) - dz * Math.sin(curl);
    const nz = dy * Math.sin(curl) + dz * Math.cos(curl);
    dy = ny; dz = nz;
  }
}

/* ───────────────────────── Animations ───────────────────────── */
const ACTIONS = ['idle', 'walk', 'windup', 'charge', 'swing', 'stomp', 'roar', 'cast', 'slam', 'ult_charge', 'ult_release', 'intro', 'death', 'happy'];
function kfs(len, steps, fn) {
  const o = {};
  for (let i = 0; i <= steps; i++) { const t = (len * i) / steps; o[t.toFixed(3)] = fn(t, i / steps, (i / steps) * 2 * PI).map(r2); }
  return o;
}
function keys(map) { // [[t,[x,y,z]],...]
  const o = {}; for (const [t, v] of map) o[(+t).toFixed(3)] = v.map(r2); return o;
}
function put(bones, name, kind, track) {
  bones[name] = bones[name] || {};
  bones[name][kind] = track;
}
const anim = (len, loop, bones) => ({ loop, animation_length: len, bones });

function humanoidAnims(id, rig, A = {}) {
  const k = { leg: 1, arm: 1, ...A };
  const anims = {};
  const { body, head, armR, armL, legR, legL } = rig;
  const L = (name, len, loop, build) => {
    const b = {};
    build(b, len);
    anims[`animation.${id}.${name}`] = anim(len, loop, b);
  };
  const S = (b, bone, kind, len, steps, fn) => put(b, bone, kind, kfs(len, steps, fn));
  // IDLE
  L('idle', 4, true, (b, len) => {
    S(b, body, 'position', len, 8, (t, f, p) => [0, Math.sin(p) * 0.7, 0]);
    S(b, body, 'rotation', len, 8, (t, f, p) => [Math.sin(p) * 1.2, 0, 0]);
    S(b, head, 'rotation', len, 8, (t, f, p) => [Math.sin(p + 1) * 2.5, Math.sin(p * 0.5) * 6, 0]);
    S(b, armR[0], 'rotation', len, 8, (t, f, p) => [Math.sin(p + 0.5) * 3, 0, 3 + Math.sin(p) * 2]);
    S(b, armL[0], 'rotation', len, 8, (t, f, p) => [Math.sin(p + 0.5) * 3, 0, -3 - Math.sin(p) * 2]);
    S(b, armR[1], 'rotation', len, 8, (t, f, p) => [-8 + Math.sin(p) * 3, 0, 0]);
    S(b, armL[1], 'rotation', len, 8, (t, f, p) => [-8 + Math.sin(p) * 3, 0, 0]);
  });
  // WALK
  L('walk', 1.4, true, (b, len) => {
    const A1 = 26 * k.leg, A2 = 30 * k.arm;
    S(b, legR[0], 'rotation', len, 14, (t, f, p) => [Math.sin(p) * A1, 0, 0]);
    S(b, legL[0], 'rotation', len, 14, (t, f, p) => [-Math.sin(p) * A1, 0, 0]);
    S(b, legR[1], 'rotation', len, 14, (t, f, p) => [Math.max(0, Math.sin(p + 1.6)) * A1 * 1.3, 0, 0]);
    S(b, legL[1], 'rotation', len, 14, (t, f, p) => [Math.max(0, -Math.sin(p + 1.6)) * A1 * 1.3, 0, 0]);
    S(b, armR[0], 'rotation', len, 14, (t, f, p) => [-Math.sin(p) * A2, 0, 4]);
    S(b, armL[0], 'rotation', len, 14, (t, f, p) => [Math.sin(p) * A2, 0, -4]);
    S(b, armR[1], 'rotation', len, 14, (t, f, p) => [-14 - Math.max(0, Math.sin(p)) * 12, 0, 0]);
    S(b, armL[1], 'rotation', len, 14, (t, f, p) => [-14 - Math.max(0, -Math.sin(p)) * 12, 0, 0]);
    S(b, body, 'position', len, 14, (t, f, p) => [0, Math.abs(Math.sin(p)) * 1.6, 0]);
    S(b, body, 'rotation', len, 14, (t, f, p) => [3, Math.sin(p) * 3, Math.sin(p) * 2]);
    S(b, head, 'rotation', len, 14, (t, f, p) => [-3, -Math.sin(p) * 3, 0]);
  });
  // WINDUP: crouch & pull back, trembling
  L('windup', 1.0, true, (b, len) => {
    S(b, body, 'rotation', len, 10, () => [-12, 0, 0]);
    S(b, body, 'position', len, 20, (t, f, p) => [Math.sin(p * 10) * 0.5, -4, 0]);
    S(b, head, 'rotation', len, 4, () => [14, 0, 0]);
    for (const a of [armR, armL]) { S(b, a[0], 'rotation', len, 4, () => [48, 0, a === armR ? 14 : -14]); S(b, a[1], 'rotation', len, 4, () => [34, 0, 0]); }
    for (const l of [legR, legL]) { S(b, l[0], 'rotation', len, 4, () => [-26, 0, 0]); S(b, l[1], 'rotation', len, 4, () => [36, 0, 0]); }
  });
  // CHARGE
  L('charge', 0.45, true, (b, len) => {
    S(b, body, 'rotation', len, 8, (t, f, p) => [30, Math.sin(p) * 3, 0]);
    S(b, body, 'position', len, 8, (t, f, p) => [0, Math.abs(Math.sin(p)) * 2, 0]);
    S(b, head, 'rotation', len, 4, () => [-22, 0, 0]);
    S(b, armR[0], 'rotation', len, 8, (t, f, p) => [62 + Math.sin(p) * 8, 0, 10]);
    S(b, armL[0], 'rotation', len, 8, (t, f, p) => [62 - Math.sin(p) * 8, 0, -10]);
    S(b, armR[1], 'rotation', len, 4, () => [22, 0, 0]);
    S(b, armL[1], 'rotation', len, 4, () => [22, 0, 0]);
    S(b, legR[0], 'rotation', len, 8, (t, f, p) => [Math.sin(p) * 55, 0, 0]);
    S(b, legL[0], 'rotation', len, 8, (t, f, p) => [-Math.sin(p) * 55, 0, 0]);
    S(b, legR[1], 'rotation', len, 8, (t, f, p) => [Math.max(0, Math.sin(p + 1.6)) * 60, 0, 0]);
    S(b, legL[1], 'rotation', len, 8, (t, f, p) => [Math.max(0, -Math.sin(p + 1.6)) * 60, 0, 0]);
  });
  // SWING
  L('swing', 0.9, true, (b) => {
    put(b, armR[0], 'rotation', keys([[0, [0, 0, 0]], [0.3, [-165, 0, 8]], [0.45, [28, 0, 0]], [0.9, [0, 0, 0]]]));
    put(b, armR[1], 'rotation', keys([[0, [-8, 0, 0]], [0.3, [-30, 0, 0]], [0.45, [-5, 0, 0]], [0.9, [-8, 0, 0]]]));
    put(b, armL[0], 'rotation', keys([[0, [0, 0, -3]], [0.3, [30, 0, -20]], [0.45, [-20, 0, -10]], [0.9, [0, 0, -3]]]));
    put(b, body, 'rotation', keys([[0, [0, 0, 0]], [0.3, [-12, 6, 0]], [0.45, [16, -8, 0]], [0.9, [0, 0, 0]]]));
    put(b, head, 'rotation', keys([[0, [0, 0, 0]], [0.3, [-10, 0, 0]], [0.45, [14, 0, 0]], [0.9, [0, 0, 0]]]));
  });
  // STOMP
  L('stomp', 1.2, true, (b) => {
    put(b, legR[0], 'rotation', keys([[0, [0, 0, 0]], [0.45, [-80, 0, 0]], [0.6, [8, 0, 0]], [1.2, [0, 0, 0]]]));
    put(b, legR[1], 'rotation', keys([[0, [0, 0, 0]], [0.45, [80, 0, 0]], [0.6, [0, 0, 0]], [1.2, [0, 0, 0]]]));
    put(b, body, 'position', keys([[0, [0, 0, 0]], [0.45, [0, 3, 0]], [0.6, [0, -4, 0]], [1.2, [0, 0, 0]]]));
    put(b, body, 'rotation', keys([[0, [0, 0, 0]], [0.45, [-8, 0, 0]], [0.6, [14, 0, 0]], [1.2, [0, 0, 0]]]));
    put(b, armR[0], 'rotation', keys([[0, [0, 0, 3]], [0.45, [-30, 0, 70]], [0.6, [20, 0, 20]], [1.2, [0, 0, 3]]]));
    put(b, armL[0], 'rotation', keys([[0, [0, 0, -3]], [0.45, [-30, 0, -70]], [0.6, [20, 0, -20]], [1.2, [0, 0, -3]]]));
  });
  // ROAR
  L('roar', 2, true, (b, len) => {
    S(b, head, 'rotation', len, 20, (t, f, p) => [-30 + Math.sin(p * 6) * 3, 0, 0]);
    S(b, body, 'rotation', len, 20, (t, f, p) => [-14, 0, Math.sin(p * 6) * 1.5]);
    S(b, body, 'position', len, 20, (t, f, p) => [Math.sin(p * 9) * 0.4, 0, 0]);
    S(b, armR[0], 'rotation', len, 4, () => [-22, 0, 62]);
    S(b, armL[0], 'rotation', len, 4, () => [-22, 0, -62]);
    S(b, armR[1], 'rotation', len, 4, () => [-30, 0, 0]);
    S(b, armL[1], 'rotation', len, 4, () => [-30, 0, 0]);
  });
  // CAST
  L('cast', 2, true, (b, len) => {
    S(b, body, 'position', len, 8, (t, f, p) => [0, 2 + Math.sin(p * 2) * 1.2, 0]);
    S(b, armR[0], 'rotation', len, 8, (t, f, p) => [-10, 0, 130 + Math.sin(p * 2) * 8]);
    S(b, armL[0], 'rotation', len, 8, (t, f, p) => [-10, 0, -130 - Math.sin(p * 2) * 8]);
    S(b, armR[1], 'rotation', len, 4, () => [-20, 0, 10]);
    S(b, armL[1], 'rotation', len, 4, () => [-20, 0, -10]);
    S(b, head, 'rotation', len, 4, () => [-14, 0, 0]);
  });
  // SLAM
  L('slam', 1.3, true, (b) => {
    for (const a of [armR, armL]) {
      const sg = a === armR ? 1 : -1;
      put(b, a[0], 'rotation', keys([[0, [0, 0, sg * 3]], [0.5, [-175, 0, sg * 12]], [0.7, [35, 0, sg * 5]], [1.3, [0, 0, sg * 3]]]));
      put(b, a[1], 'rotation', keys([[0, [-8, 0, 0]], [0.5, [-25, 0, 0]], [0.7, [-4, 0, 0]], [1.3, [-8, 0, 0]]]));
    }
    put(b, body, 'rotation', keys([[0, [0, 0, 0]], [0.5, [-18, 0, 0]], [0.7, [26, 0, 0]], [1.3, [0, 0, 0]]]));
    put(b, head, 'rotation', keys([[0, [0, 0, 0]], [0.5, [-14, 0, 0]], [0.7, [18, 0, 0]], [1.3, [0, 0, 0]]]));
  });
  // ULT charge / release
  L('ult_charge', 2, true, (b, len) => {
    S(b, body, 'position', len, 20, (t, f, p) => [Math.sin(p * 12) * 0.5, 3 + Math.sin(p) * 1, 0]);
    S(b, armR[0], 'rotation', len, 10, (t, f, p) => [-16, 0, 100 + Math.sin(p * 8) * 5]);
    S(b, armL[0], 'rotation', len, 10, (t, f, p) => [-16, 0, -100 - Math.sin(p * 8) * 5]);
    S(b, armR[1], 'rotation', len, 4, () => [-40, 0, 20]);
    S(b, armL[1], 'rotation', len, 4, () => [-40, 0, -20]);
    S(b, head, 'rotation', len, 4, () => [-22, 0, 0]);
    S(b, body, 'rotation', len, 4, () => [-10, 0, 0]);
  });
  L('ult_release', 1.2, true, (b) => {
    for (const a of [armR, armL]) {
      const sg = a === armR ? 1 : -1;
      put(b, a[0], 'rotation', keys([[0, [-16, 0, sg * 100]], [0.3, [-100, 0, sg * 15]], [1.2, [-95, 0, sg * 20]]]));
      put(b, a[1], 'rotation', keys([[0, [-40, 0, 0]], [0.3, [-5, 0, 0]], [1.2, [-5, 0, 0]]]));
    }
    put(b, body, 'rotation', keys([[0, [-10, 0, 0]], [0.3, [22, 0, 0]], [1.2, [14, 0, 0]]]));
    put(b, head, 'rotation', keys([[0, [-22, 0, 0]], [0.3, [-4, 0, 0]], [1.2, [-4, 0, 0]]]));
  });
  // INTRO: rise from crouch to roar
  L('intro', 4, 'hold_on_last_frame', (b) => {
    put(b, body, 'rotation', keys([[0, [42, 0, 0]], [1.5, [36, 0, 0]], [2.6, [-4, 0, 0]], [3.2, [-18, 0, 0]], [4, [-14, 0, 0]]]));
    put(b, body, 'position', keys([[0, [0, -10, 0]], [1.5, [0, -9, 0]], [2.6, [0, 1, 0]], [4, [0, 0, 0]]]));
    put(b, head, 'rotation', keys([[0, [40, 0, 0]], [1.5, [40, 0, 0]], [2.6, [0, 0, 0]], [3.2, [-34, 0, 0]], [4, [-30, 0, 0]]]));
    for (const a of [armR, armL]) {
      const sg = a === armR ? 1 : -1;
      put(b, a[0], 'rotation', keys([[0, [20, 0, 0]], [1.5, [20, 0, 0]], [2.6, [-10, 0, sg * 30]], [3.2, [-24, 0, sg * 70]], [4, [-22, 0, sg * 62]]]));
      put(b, a[1], 'rotation', keys([[0, [10, 0, 0]], [3.2, [-30, 0, 0]], [4, [-30, 0, 0]]]));
    }
    for (const l of [legR, legL]) {
      put(b, l[0], 'rotation', keys([[0, [-60, 0, 0]], [1.5, [-60, 0, 0]], [2.6, [0, 0, 0]], [4, [0, 0, 0]]]));
      put(b, l[1], 'rotation', keys([[0, [90, 0, 0]], [1.5, [90, 0, 0]], [2.6, [0, 0, 0]], [4, [0, 0, 0]]]));
    }
  });
  L('death', 3, 'hold_on_last_frame', (b) => {
    put(b, body, 'rotation', keys([[0, [0, 0, 0]], [1.5, [20, 0, 4]], [3, [58, 0, 8]]]));
    put(b, body, 'position', keys([[0, [0, 0, 0]], [1.5, [0, -4, 0]], [3, [0, -14, 0]]]));
    put(b, head, 'rotation', keys([[0, [0, 0, 0]], [3, [38, 0, 0]]]));
    for (const a of [armR, armL]) { put(b, a[0], 'rotation', keys([[0, [0, 0, 0]], [3, [30, 0, a === armR ? 10 : -10]]])); }
    for (const l of [legR, legL]) { put(b, l[0], 'rotation', keys([[0, [0, 0, 0]], [3, [-62, 0, 0]]])); put(b, l[1], 'rotation', keys([[0, [0, 0, 0]], [3, [84, 0, 0]]])); }
  });
  anims[`animation.${id}.happy`] = anims[`animation.${id}.idle`];
  return anims;
}

function sheepAnims(id) {
  const anims = {};
  const L = (name, len, loop, build) => { const b = {}; build(b, len); anims[`animation.${id}.${name}`] = anim(len, loop, b); };
  const S = (b, bone, kind, len, steps, fn) => put(b, bone, kind, kfs(len, steps, fn));
  L('idle', 4, true, (b, len) => {
    S(b, 'head', 'rotation', len, 8, (t, f, p) => [Math.sin(p) * 3, Math.sin(p * 0.5) * 8, 0]);
    S(b, 'tail', 'rotation', len, 8, (t, f, p) => [0, 0, Math.sin(p * 2) * 10]);
    S(b, 'body', 'position', len, 8, (t, f, p) => [0, Math.sin(p) * 0.3, 0]);
  });
  L('walk', 0.9, true, (b, len) => {
    S(b, 'leg_fr', 'rotation', len, 12, (t, f, p) => [Math.sin(p) * 38, 0, 0]);
    S(b, 'leg_bl', 'rotation', len, 12, (t, f, p) => [Math.sin(p) * 38, 0, 0]);
    S(b, 'leg_fl', 'rotation', len, 12, (t, f, p) => [-Math.sin(p) * 38, 0, 0]);
    S(b, 'leg_br', 'rotation', len, 12, (t, f, p) => [-Math.sin(p) * 38, 0, 0]);
    S(b, 'body', 'position', len, 12, (t, f, p) => [0, Math.abs(Math.sin(p)) * 0.9, 0]);
    S(b, 'head', 'rotation', len, 12, (t, f, p) => [Math.sin(p * 2) * 3, 0, 0]);
    S(b, 'tail', 'rotation', len, 12, (t, f, p) => [0, 0, Math.sin(p * 2) * 14]);
  });
  L('happy', 1.0, true, (b) => {
    put(b, 'body', 'position', keys([[0, [0, 0, 0]], [0.25, [0, 4, 0]], [0.5, [0, 0, 0]], [0.75, [0, 4, 0]], [1, [0, 0, 0]]]));
    put(b, 'head', 'rotation', keys([[0, [0, 0, -12]], [0.5, [0, 0, 12]], [1, [0, 0, -12]]]));
    put(b, 'tail', 'rotation', keys([[0, [0, 0, -35]], [0.25, [0, 0, 35]], [0.5, [0, 0, -35]], [0.75, [0, 0, 35]], [1, [0, 0, -35]]]));
  });
  L('death', 1.0, 'hold_on_last_frame', (b) => {
    put(b, 'body', 'rotation', keys([[0, [0, 0, 0]], [1, [0, 0, 80]]]));
    put(b, 'body', 'position', keys([[0, [0, 0, 0]], [1, [0, -4, 0]]]));
  });
  for (const n of ACTIONS) {
    const key = `animation.${id}.${n}`;
    if (!anims[key]) anims[key] = anims[`animation.${id}.idle`];
  }
  return anims;
}

function guardianAnims(id) {
  const anims = {};
  const sides = [1, -1];
  const baseA = [18, 44, 72, 102, 132, 160];
  const L = (name, len, loop, fnArms, extra) => {
    const b = {};
    for (const s of sides) for (let i = 0; i < 6; i++) {
      const o = fnArms(i, s);
      const pn = (t, f, p) => o.z(t, f, p, i, s);
      put(b, `arm_${s > 0 ? 'r' : 'l'}${i}`, 'rotation', kfs(len, 12, (t, f, p) => [o.x ? o.x(t, f, p, i) : 0, 0, s * pn(t, f, p)]));
      put(b, `fore_${s > 0 ? 'r' : 'l'}${i}`, 'rotation', kfs(len, 12, (t, f, p) => [0, 0, s * (o.fz ? o.fz(t, f, p, i) : 0)]));
      put(b, `hand_${s > 0 ? 'r' : 'l'}${i}`, 'rotation', kfs(len, 12, (t, f, p) => [0, 0, s * (o.hz ? o.hz(t, f, p, i) : Math.sin(p * 2 + i) * 10)]));
    }
    if (extra) extra(b, len);
    anims[`animation.${id}.${name}`] = anim(len, loop, b);
  };
  const idleArms = (spread = 0, wave = 8, speed = 1) => (i) => ({
    z: (t, f, p) => baseA[i] + spread + Math.sin(p * speed + i * 0.9) * wave,
    x: (t, f, p) => Math.sin(p * speed + i) * 6,
    fz: (t, f, p) => 18 + Math.sin(p * speed * 2 + i) * 12,
  });
  const bodyBob = (amp = 1.5, rotx = 0) => (b, len) => {
    put(b, 'body', 'position', kfs(len, 12, (t, f, p) => [0, Math.sin(p) * amp, 0]));
    put(b, 'body', 'rotation', kfs(len, 12, (t, f, p) => [rotx + Math.sin(p) * 1.2, 0, 0]));
    put(b, 'head', 'rotation', kfs(len, 12, (t, f, p) => [Math.sin(p + 1) * 3 + rotx * -0.5, Math.sin(p * 0.5) * 8, 0]));
    put(b, 'robe', 'rotation', kfs(len, 12, (t, f, p) => [Math.sin(p + 2) * 3, 0, Math.sin(p) * 2]));
    for (const sd of ['r', 'l']) {
      put(b, `cloak_${sd}`, 'rotation', kfs(len, 12, (t, f, p) => [Math.sin(p + (sd === 'r' ? 0 : 1.5)) * 10, 0, Math.sin(p * 2) * 5]));
    }
    put(b, 'flowers', 'rotation', kfs(len, 12, (t, f, p) => [0, 0, Math.sin(p) * 3]));
  };
  L('idle', 5, true, idleArms(0, 9, 1), bodyBob(2));
  L('walk', 2, true, idleArms(6, 12, 1), bodyBob(1.5, 6));
  L('windup', 1.0, true, (i) => ({ z: (t, f, p) => baseA[i] * 0.4 + Math.sin(p * 6 + i) * 4, x: () => 25, fz: () => 50 }), bodyBob(0.8, -6));
  L('charge', 0.8, true, (i) => ({ z: () => 30 + i * 4, x: () => -85 + i * 3, fz: () => 8 }), bodyBob(0.8, 24));
  L('swing', 0.9, true, (i, s) => ({
    z: (t, f) => baseA[i] * (0.4 + 0.6 * Math.sin(f * PI)) + 10,
    x: (t, f) => -110 * Math.sin(f * PI) * (i % 2 ? 1 : 0.6),
    fz: (t, f) => 30 * Math.sin(f * PI),
  }), bodyBob(1, 8));
  L('stomp', 1.2, true, (i) => ({ z: (t, f) => 20 + i * 6 + 30 * Math.sin(f * PI), x: () => 8, fz: () => 12 }), bodyBob(3, 6));
  L('roar', 2, true, idleArms(36, 14, 4), (b, len) => { bodyBob(1, -12)(b, len); });
  L('cast', 2, true, (i) => ({
    z: (t, f, p) => 128 + (i % 3) * 14 + Math.sin(p * 2 + i * 1.2) * 12,
    x: (t, f, p) => Math.sin(p * 2 + i) * 18,
    fz: (t, f, p) => 10 + Math.sin(p * 4 + i) * 14,
  }), bodyBob(2.5, -6));
  L('slam', 1.3, true, (i) => ({
    z: (t, f) => 100 + 40 * Math.sin(f * PI) - 70 * Math.max(0, Math.sin((f - 0.5) * PI * 2)),
    x: (t, f) => -80 * Math.sin(f * PI), fz: () => 10,
  }), bodyBob(1, 10));
  L('ult_charge', 2, true, (i) => ({
    z: (t, f, p) => 150 + (i % 3) * 8 + Math.sin(p * 10 + i) * 5, x: (t, f, p) => Math.sin(p * 8 + i) * 8, fz: () => 6,
  }), (b, len) => {
    put(b, 'body', 'position', kfs(len, 20, (t, f, p) => [Math.sin(p * 14) * 0.6, 4 + Math.sin(p) * 2, 0]));
    put(b, 'head', 'rotation', kfs(len, 4, () => [-18, 0, 0]));
  });
  L('ult_release', 1.2, true, (i) => ({
    z: (t, f) => 40 + i * 14 + 30 * f, x: () => -60, fz: () => 4,
  }), bodyBob(1, 14));
  L('intro', 4, 'hold_on_last_frame', (i) => ({
    z: (t, f) => baseA[i] * Math.min(1, f * 1.6) * 0.5 + (f > 0.6 ? (f - 0.6) * 2.5 * baseA[i] * 0.5 : 0), x: (t, f) => (1 - f) * 20, fz: (t, f) => 60 * (1 - f),
  }), (b, len) => {
    put(b, 'head', 'rotation', keys([[0, [36, 0, 0]], [2, [30, 0, 0]], [3, [-22, 0, 0]], [4, [-14, 0, 0]]]));
    put(b, 'body', 'position', keys([[0, [0, -10, 0]], [2, [0, -8, 0]], [3, [0, 4, 0]], [4, [0, 2, 0]]]));
  });
  L('death', 3, 'hold_on_last_frame', (i) => ({
    z: (t, f) => baseA[i] * (1 - f) + 12 * f, x: (t, f) => 18 * f, fz: (t, f) => 40 * f,
  }), (b) => {
    put(b, 'body', 'rotation', keys([[0, [0, 0, 0]], [3, [30, 0, 0]]]));
    put(b, 'head', 'rotation', keys([[0, [0, 0, 0]], [3, [44, 0, 0]]]));
  });
  anims[`animation.${id}.happy`] = anims[`animation.${id}.idle`];
  return anims;
}

/* ═════════════════════════ MODEL 1: companion sheep ═════════════════════════ */
function buildSheep(id, palette) {
  const m = new Model(id);
  const R = rng(7);
  const W = wool(palette.wool, 0.72);
  m.bone('body', null, [0, 15, 0]);
  m.cube('body', [-4, 12, -7], [8, 7, 14], skinSheep);
  m.cube('body', [-5, 11, -8], [10, 9, 16], W);
  tufts(m, 'body', R, 14, [-5, 5, 18, 21, -8, 8], 3.2, W, 30);
  tufts(m, 'body', R, 8, [-5.5, 5.5, 12, 18, -8, 8], 2.4, W, 40);
  // golden collar + pendant
  m.cube('body', [-4.2, 16.4, -8.4], [8.4, 1.6, 2], gold, { flat: true });
  m.cube('body', [-1, 13.6, -9.2], [2, 3, 1], (c) => [255, 220, 120, 255, 1], { flat: true });
  m.bone('head', 'body', [0, 18, -7]);
  m.cube('head', [-3, 17, -13], [6, 6, 8], sheepFace(palette.wool, [20, 20, 28], palette.glowEye, palette.skin));
  m.cube('head', [-3.5, 22.4, -11], [7, 2.6, 6], W);
  m.cube('head', [-6, 19.5, -10], [3, 1.6, 3], skinSheep, { rot: [0, 0, 18] });
  m.cube('head', [3, 19.5, -10], [3, 1.6, 3], skinSheep, { rot: [0, 0, -18] });
  m.bone('tail', 'body', [0, 19, 8]);
  m.cube('tail', [-1.5, 17, 8], [3, 4, 3], W);
  const legs = [['leg_fr', -2.5, -5], ['leg_fl', 2.5, -5], ['leg_br', -2.5, 5], ['leg_bl', 2.5, 5]];
  for (const [n, x, z] of legs) {
    m.bone(n, 'body', [x, 12, z]);
    m.cube(n, [x - 1.5, 2, z - 1.5], [3, 10, 3], skin(palette.leg));
    m.cube(n, [x - 1.6, 0, z - 1.7], [3.2, 2, 3.4], hoof);
    m.cube(n, [x - 2.2, 6.5, z - 2.2], [4.4, 4, 4.4], W);
  }
  return m;
}

/* ═════════════════════════ MODEL 2: Phase 1 – the muscular sheep ═════════════════════════ */
function buildForgottenOne() {
  const m = new Model('forgotten_one');
  const R = rng(11);
  const W = wool([232, 222, 198], 0.62);
  const Wd = wool([196, 184, 160], 0.6);
  m.bone('body', null, [0, 22, 0]);
  m.cube('body', [-9, 18, -5.5], [18, 8, 11], W);
  m.cube('body', [-8.5, 25, -5], [17, 8, 10], W);
  m.cube('body', [-12, 31, -6.5], [24, 13, 13], W);
  m.cube('body', [-6.5, 44, -4.5], [13, 3, 9], W);
  m.cube('body', [-5, 22, -6.2], [10, 14, 1.2], mudplate, {});
  tufts(m, 'body', R, 34, [-12, 12, 20, 46, -7, 7], 4.2, W, 35);
  for (let i = 0; i < 12; i++) {
    const x = -11 + R() * 22, y = 26 + R() * 18, z = R() > 0.5 ? 6.6 : -6.9;
    m.cube('body', [x, y, z], [3 + R() * 5, 2 + R() * 3, 0.8], mudplate, { rot: [0, 0, R() * 60 - 30] });
  }
  m.bone('head', 'body', [0, 44, -1]);
  m.cube('head', [-4.5, 43, -10], [9, 10, 11], sheepFace([230, 220, 200], [18, 18, 26], false, [238, 230, 220]));
  m.cube('head', [-5.5, 50.8, -6], [11, 3.4, 8], W);
  m.cube('head', [-9, 49, -6], [5, 2, 3], skinSheep, { rot: [0, 0, 22] });
  m.cube('head', [4, 49, -6], [5, 2, 3], skinSheep, { rot: [0, 0, -22] });
  m.cube('head', [-6.5, 42, -6], [13, 5, 11], W);
  for (const [s, sx] of [[1, 'r'], [-1, 'l']]) {
    const nameA = `arm_${sx}`, nameF = `forearm_${sx}`;
    const cx = s * 15;
    m.bone(nameA, 'body', [s * 14, 41, 0]);
    m.cube(nameA, [s * 14 - 5.5, 36, -6], [11, 10, 12], W);
    m.cube(nameA, [cx - 5, 26, -5.5], [10, 12, 11], W);
    tufts(m, nameA, R, 6, [cx - 6, cx + 6, 28, 44, -6, 6], 3.4, W, 40);
    m.bone(nameF, nameA, [cx, 27, 0]);
    m.cube(nameF, [cx - 5.5, 12, -6], [11, 15, 12], W);
    m.cube(nameF, [cx - 4.5, 7, -5.5], [9, 6, 11], hoof);
    tufts(m, nameF, R, 5, [cx - 6, cx + 6, 12, 26, -6, 6], 3.2, W, 40);
    const lx = s * 6;
    const nameL = `leg_${sx}`, nameS = `shin_${sx}`;
    m.bone(nameL, 'body', [lx, 20, 0]);
    m.cube(nameL, [lx - 5.5, 9, -5.5], [11, 12, 11], W);
    tufts(m, nameL, R, 5, [lx - 6, lx + 6, 10, 20, -6, 6], 3.4, W, 40);
    m.bone(nameS, nameL, [lx, 10, 0]);
    m.cube(nameS, [lx - 5, 3, -5], [10, 8, 10], Wd);
    m.cube(nameS, [lx - 5, 0, -7], [10, 3.5, 12], hoof);
  }
  return { m, rig: { body: 'body', head: 'head', armR: ['arm_r', 'forearm_r'], armL: ['arm_l', 'forearm_l'], legR: ['leg_r', 'shin_r'], legL: ['leg_l', 'shin_l'] } };
}

/* ═════════════════════════ MODEL 3: Phase 2 – the ancient guardian ═════════════════════════ */
function buildAncient() {
  const m = new Model('ancient_guardian');
  const R = rng(23);
  const W = mixMat([[0.7, wool([186, 178, 170], 0.5)], [0.3, tattered([166, 158, 152])]]);
  const Wd = mixMat([[0.55, wool([140, 132, 130], 0.45)], [0.45, tattered([120, 112, 112])]]);
  // legs (root-level so they don't lean with torso)
  const rig = { body: 'body', head: 'head', armR: ['arm_r', 'forearm_r'], armL: ['arm_l', 'forearm_l'], legR: ['leg_r', 'shin_r'], legL: ['leg_l', 'shin_l'] };
  m.bone('body', null, [0, 46, 0], [12, 0, 0]);
  for (const [s, sx] of [[1, 'r'], [-1, 'l']]) {
    const lx = s * 14;
    m.bone(`leg_${sx}`, null, [lx, 48, 0]);
    m.cube(`leg_${sx}`, [lx - 10, 26, -10], [20, 24, 20], W);
    m.cube(`leg_${sx}`, [lx - s * 6 - 2, 30, -10.8], [4, 16, 2], flesh, {});
    tufts(m, `leg_${sx}`, R, 8, [lx - 11, lx + 11, 26, 50, -11, 11], 7, W, 35);
    m.bone(`shin_${sx}`, `leg_${sx}`, [lx + s, 28, 2]);
    m.cube(`shin_${sx}`, [lx + s - 8, 6, -6], [16, 22, 16], Wd);
    m.cube(`shin_${sx}`, [lx + s - 5, 8, -6.8], [10, 14, 1.5], flesh);
    m.cube(`shin_${sx}`, [lx + s - 8.5, 0, -16], [17, 6, 26], claw);
    for (let j = 0; j < 3; j++) m.cube(`shin_${sx}`, [lx + s - 7 + j * 5.5, 0.5, -22], [3.5, 3, 9], bone, { rot: [-12, 0, 0] });
    tufts(m, `shin_${sx}`, R, 5, [lx - 8, lx + 8, 8, 28, -8, 8], 5, Wd, 40);
  }
  // torso
  m.cube('body', [-16, 40, -9], [32, 14, 18], W);
  m.cube('body', [-14, 52, -9], [28, 12, 16], Wd);
  m.cube('body', [-22, 62, -12], [44, 28, 24], W);
  m.cube('body', [-18, 88, -8], [36, 10, 20], W);
  m.cube('body', [-9, 54, -12.6], [18, 28, 2], flesh);
  m.cube('body', [-4, 52, 9], [8, 44, 4], flesh);
  tufts(m, 'body', R, 50, [-24, 24, 42, 98, -14, 14], 8, W, 35);
  for (let i = 0; i < 20; i++) {
    const y = 44 + R() * 50, z = R() > 0.5 ? 13 : -13.6;
    m.cube('body', [-18 + R() * 36, y, z], [2.5, 8 + R() * 18, 1.2], tattered([150, 142, 136]), { rot: [R() * 16 - 8, 0, R() * 24 - 12] });
  }
  // spine spikes
  for (let i = 0; i < 9; i++) {
    const y = 48 + i * 5.4, sc = 1 - Math.abs(i - 4) * 0.08;
    m.cube('body', [-1.8, y, 12], [3.6, 4, 16 * sc], bone, { rot: [-38, 0, 0] });
    for (const s of [1, -1]) m.cube('body', [s * 9 - 1.4, y + 4, 9], [2.8, 3, 11 * sc], bone, { rot: [-34, 0, s * 18] });
  }
  // head
  m.bone('head', 'body', [0, 94, -10]);
  m.cube('head', [-9, 86, -32], [18, 20, 26], sheepFace([180, 176, 170], [255, 255, 255], true, [168, 166, 164]));
  m.cube('head', [-7, 84, -35], [14, 8, 6], skin([156, 154, 152]));
  m.cube('head', [-10, 104, -24], [20, 4, 14], W);
  m.cube('head', [-16, 96, -16], [8, 3, 8], skin([150, 148, 146]), { rot: [0, 0, 22] });
  m.cube('head', [8, 96, -16], [8, 3, 8], skin([150, 148, 146]), { rot: [0, 0, -22] });
  for (const s of [1, -1]) {
    spike(m, 'head', [s * 8, 104, -14], [s * 0.6, 1, 0.4], 22, 6, bone, 5, 0.12);
    spike(m, 'head', [s * 6, 100, -20], [s * 0.9, 0.5, -0.2], 14, 4, bone, 4, 0);
  }
  // arms
  for (const [s, sx] of [[1, 'r'], [-1, 'l']]) {
    const nA = `arm_${sx}`, nF = `forearm_${sx}`, nH = `hand_${sx}`;
    const cx = s * 34;
    m.bone(nA, 'body', [s * 30, 86, -2]);
    m.cube(nA, [s * 30 - 13, 76, -13], [26, 20, 26], W);
    tufts(m, nA, R, 10, [s * 30 - 14, s * 30 + 14, 76, 100, -14, 14], 8, W, 40);
    spike(m, nA, [s * 36, 94, 0], [s * 0.7, 1, -0.1], 18, 6, bone, 4, 0.1);
    m.cube(nA, [cx - 9, 52, -10], [18, 26, 20], Wd);
    m.cube(nA, [cx - 4 * s - 2, 56, -10.8], [4, 18, 2], flesh);
    m.bone(nF, nA, [cx, 54, -1]);
    m.cube(nF, [cx - 10, 22, -11], [20, 32, 22], W);
    m.cube(nF, [cx - 5, 26, -11.8], [10, 22, 2], flesh);
    tufts(m, nF, R, 8, [cx - 11, cx + 11, 22, 52, -11, 11], 7, W, 40);
    spike(m, nF, [cx + s * 9, 40, 2], [s * 0.9, 0.6, 0.3], 14, 5, bone, 3, 0);
    m.bone(nH, nF, [cx, 24, 0]);
    m.cube(nH, [cx - 8, 10, -8], [16, 14, 16], flesh);
    m.cube(nH, [cx - 8.5, 18, -8.5], [17, 6, 17], Wd);
    for (let j = 0; j < 4; j++) {
      const fx = cx - 6.5 + j * 4.4;
      m.cube(nH, [fx - 1.6, -1, -9 - (j % 2)], [3.2, 12, 3.8], claw, { rot: [-8, 0, 0] });
      m.cube(nH, [fx - 1.2, -14, -10.5 - (j % 2)], [2.4, 14, 2.8], bone, { rot: [-16, 0, (j - 1.5) * 4] });
      m.cube(nH, [fx - 0.7, -22, -12.5 - (j % 2)], [1.4, 9, 1.8], bone, { rot: [-26, 0, (j - 1.5) * 5] });
    }
  }
  return { m, rig };
}

/* ═════════════════════════ MODEL 4: Phase 3 – the true guardian ═════════════════════════ */
function buildTrue() {
  const m = new Model('true_guardian');
  const R = rng(37);
  const TEAL = hex('#2f8a86');
  // ambient
  m.bone('circle', null, [0, 66, 16]);
  m.cube('circle', [-48, 18, 16], [96, 96, 1], mixMat([[1, (c) => [0, 0, 0, 0]]]), { paint: circlePaint([255, 70, 92]), flat: true });
  m.bone('circle2', null, [0, 66, 20]);
  m.cube('circle2', [-34, 32, 20], [68, 68, 1], (c) => [0, 0, 0, 0], { paint: circlePaint([255, 190, 90]), flat: true });
  m.bone('ground_circle', null, [0, 2, 0]);
  m.cube('ground_circle', [-46, 1, -46], [92, 1, 92], (c) => [0, 0, 0, 0], { paint: groundCirclePaint, flat: true });
  for (let i = 0; i < 8; i++) {
    const a = PI * (0.62 + (i / 7) * 0.76) + (i % 2) * 0.02;
    const cx = Math.cos(a) * 46, cz = -Math.sin(a) * 40 + 12, cy = 18 + ((i * 37) % 70);
    m.bone(`cloud_${i}`, null, [cx, cy, cz]);
    m.cube(`cloud_${i}`, [cx - 15, cy - 4, cz - 7], [30, 8, 14], cloudMat);
    m.cube(`cloud_${i}`, [cx - 10, cy + 3, cz - 5], [20, 6, 10], cloudMat);
    m.cube(`cloud_${i}`, [cx + 6, cy - 2, cz - 9], [14, 6, 8], cloudMat);
  }
  // robe
  m.bone('robe', null, [0, 50, 0]);
  m.cube('robe', [-11, 36, -6.5], [22, 16, 13], skinB);
  m.cube('robe', [-8.5, 22, -5.2], [17, 15, 10.4], skinB);
  m.cube('robe', [-6.2, 8, -4.2], [12.4, 15, 8.4], skinB);
  m.cube('robe', [-11.5, 36, -7], [23, 1.2, 14], gold, { flat: true });
  m.cube('robe', [-8.8, 22, -5.6], [17.6, 1, 11.2], gold, { flat: true });
  m.cube('robe', [-0.8, 8, -4.6], [1.6, 28, 1], gold, { flat: true });
  for (const [s, sx] of [[1, 'r'], [-1, 'l']]) {
    m.bone(`cloak_${sx}`, 'robe', [s * 6, 44, 4]);
    for (let j = 0; j < 3; j++) {
      m.cube(`cloak_${sx}`, [s * (7 + j * 3.5) - 2, 2 - j * 4, 4 + j], [4, 40 - j * 2, 1.4], j % 2 ? skinW : skinB, { rot: [0, 0, s * (4 + j * 5)], pivot: [s * 6, 44, 4] });
    }
    m.cube('robe', [s * 3 - 2, 0, -2.5], [4, 9, 4], bone);
    m.cube('robe', [s * 3 - 2.4, 0, -5], [4.8, 2, 6.5], bone);
  }
  // torso
  m.bone('body', null, [0, 50, 0]);
  m.cube('body', [-9, 50, -5], [18, 22, 10], skinW);
  m.cube('body', [-7, 52, -5.8], [14, 17, 1], ornament, { flat: true });
  m.cube('body', [-12.5, 66, -5.5], [25, 5, 11], skinW);
  m.cube('body', [-6.5, 44, -4.2], [13, 7, 8.4], skinB);
  m.cube('body', [-3.2, 41.4, -6.2], [6.4, 6.4, 2], beltEye, { flat: true });
  m.cube('body', [-2.4, 71, -2.4], [4.8, 4, 4.8], skinB);
  // flowers
  m.bone('flowers', 'body', [0, 44, -6]);
  const FP = [petal([252, 210, 220], [236, 120, 160]), petal([255, 120, 120], [200, 40, 60]), petal([150, 220, 210], [40, 130, 130]), petal([255, 236, 240], [240, 190, 210])];
  for (let i = 0; i < 16; i++) {
    const a = (i / 16) * PI * 1.9 - PI * 0.95;
    const x = Math.sin(a) * 11, y = 36 + R() * 14, z = -8 - Math.cos(a) * 3 - R() * 2;
    const s = 4 + R() * 4;
    m.cube('flowers', [x - s / 2, y, z], [s, s * 0.7, s * 0.7], FP[i % 4], { rot: [R() * 40, R() * 50, R() * 50] });
    m.cube('flowers', [x - s * 0.35, y + 1.3, z - 0.8], [s * 0.7, s * 0.5, s * 0.7], FP[(i + 1) % 4], { rot: [R() * 40, R() * 50, R() * 50] });
    if (i % 3 === 0) m.cube('flowers', [x - 0.5, y - 5, z + 1], [1, 6, 1], leaf, { rot: [0, 0, R() * 40 - 20] });
  }
  // head
  m.bone('head', 'body', [0, 74, 0]);
  m.cube('head', [-5, 75, -5.5], [10, 13, 11], skinB);
  m.cube('head', [-3.6, 76, -6.7], [7.2, 11, 1.4], maskFace, { flat: true });
  m.cube('head', [-1.5, 88, -2], [3, 3, 4], gold);
  const hornCfg = [[-9, -0.9, 8], [-5, -0.45, 12], [0, 0, 16], [5, 0.45, 12], [9, 0.9, 8]];
  hornCfg.forEach(([x, lean, len], idx) => {
    spike(m, 'head', [x * 0.55, 87, 1.5], [lean, 1, 0.05], len * 2.2, 3.4 + (idx === 2 ? 1.2 : 0), horn, 7, 0);
  });
  for (const s of [1, -1]) spike(m, 'head', [s * 5, 80, 3], [s * 1, 0.1, 0.7], 18, 3, horn, 5, 0.15);
  // 12 arms
  const baseA = [18, 44, 72, 102, 132, 160];
  for (const s of [1, -1]) {
    const sx = s > 0 ? 'r' : 'l';
    for (let i = 0; i < 6; i++) {
      const py = 67 - i * 2.1, px = s * (9 + i * 0.3);
      const skinM = i % 2 === 0 ? skinB : skinW;
      const bn = `arm_${sx}${i}`, fn = `fore_${sx}${i}`, hn = `hand_${sx}${i}`;
      m.bone(bn, 'body', [px, py, 0], [(i % 2 ? 12 : -12) * (i / 3 - 0.6), 0, 0]);
      m.cube(bn, [px - 2.6, py - 20, -2.6], [5.2, 20, 5.2], skinM);
      m.cube(bn, [px - 3.2, py - 4, -3.2], [6.4, 4, 6.4], i % 2 ? skinB : skinW);
      m.bone(fn, bn, [px, py - 20, 0]);
      m.cube(fn, [px - 2.2, py - 42, -2.2], [4.4, 22, 4.4], skinM);
      m.bone(hn, fn, [px, py - 42, 0]);
      m.cube(hn, [px - 2.8, py - 49, -1.8], [5.6, 7, 3.6], skinM);
      for (let j = 0; j < 4; j++) {
        m.cube(hn, [px - 2.8 + j * 1.45, py - 58, -1], [1.2, 9.5, 1.8], skinM, { rot: [0, 0, (j - 1.5) * 9], pivot: [px, py - 49, 0] });
      }
      m.cube(hn, [px + 2.6 * s - 0.9, py - 50, -1], [1.3, 6, 1.6], skinM, { rot: [0, 0, s * -35], pivot: [px + 2.6 * s, py - 49, 0] });
      if (i === 1 || i === 4) m.cube(fn, [px - 3, py - 26, -3], [6, 3, 6], gold);
    }
  }
  return { m };
}

/* ═════════════════════════ build & write ═════════════════════════ */
function emit(m, anims, name = m.id) {
  m.pack();
  write(`${ASSETS}/geo/entity/${name}.geo.json`, m.geo());
  write(`${ASSETS}/animations/entity/${name}.animation.json`, { format_version: '1.8.0', animations: anims });
  const { tex, glow } = m.paint();
  tex.save(`${ASSETS}/textures/entity/${name}.png`);
  glow.save(`${ASSETS}/textures/entity/${name}_glowmask.png`);
  console.log(name, 'tex', m.tex, 'cubes', m.allCubes().length);
}

const sheep = buildSheep('great_sheep', { wool: [150, 152, 160], skin: [214, 200, 190], leg: [86, 80, 86], glowEye: false });
emit(sheep, sheepAnims('great_sheep'));
// spirit sheep: ghostly blue (shares geometry)
const spirit = buildSheep('wool_spirit', { wool: [120, 190, 230], skin: [150, 210, 245], leg: [70, 140, 190], glowEye: true });
emit(spirit, sheepAnims('wool_spirit'));
const p1 = buildForgottenOne();
emit(p1.m, humanoidAnims('forgotten_one', p1.rig, { leg: 0.8, arm: 0.7 }));
const p2 = buildAncient();
emit(p2.m, humanoidAnims('ancient_guardian', p2.rig, { leg: 0.7, arm: 0.6 }));
const p3 = buildTrue();
emit(p3.m, guardianAnims('true_guardian'));

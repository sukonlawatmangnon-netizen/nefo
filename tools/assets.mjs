// Generates item/armor/particle textures, JSON models, lang files and data JSON.
import { Canvas, rng, hash2, vnoise, mix, mul, hex, write, ASSETS, DATA } from './lib.mjs';
const A = ASSETS;
const ID = 'forgotten_guardian';
const PI = Math.PI;

/* ───────── item sprites (32x32) ───────── */
function glowDot(cv, cx, cy, r, col) {
  for (let y = -r * 2; y <= r * 2; y++) for (let x = -r * 2; x <= r * 2; x++) {
    const d = Math.sqrt(x * x + y * y) / (r * 2);
    if (d < 1) cv.set(cx + x, cy + y, [col[0], col[1], col[2], Math.pow(1 - d, 2) * 255]);
  }
}
function sword(file, pal) {
  const cv = new Canvas(32, 32);
  // blade: diagonal from (7,25) to (27,5)
  for (let i = 0; i < 22; i++) {
    const t = i / 21;
    const x = 9 + i * 0.95, y = 23 - i * 0.95;
    const wid = 3.2 - t * 1.4;
    for (let k = -wid; k <= wid; k += 0.5) {
      const px = x + k * 0.7, py = y + k * 0.7;
      const e = Math.abs(k) / wid;
      const c = mix(pal.core, pal.edge, e * e);
      cv.set(px, py, mul(c, 0.9 + 0.2 * (1 - t)));
    }
  }
  cv.line(9, 23, 27, 5, pal.shine, 1);
  // tip glint
  glowDot(cv, 28, 4, 2, pal.edge);
  // guard
  cv.line(5, 19, 13, 27, pal.gold, 3);
  cv.line(4, 18, 6, 20, pal.shine, 2);
  cv.line(12, 26, 14, 28, pal.shine, 2);
  // grip & pommel
  cv.line(8, 24, 3, 29, [60, 30, 40], 3);
  cv.line(7, 25, 4, 28, [140, 40, 60], 1);
  cv.circle(2, 30, 2, pal.gold);
  glowDot(cv, 9, 23, 2, pal.gem);
  cv.set(9, 23, [255, 255, 255]);
  cv.save(file);
}
function bow(file, pal, pull) {
  const cv = new Canvas(32, 32);
  const sx = 24 - pull * 3.5; // string x
  const pts = [];
  for (let i = 0; i <= 40; i++) {
    const t = i / 40;
    const a = -PI * 0.5 + t * PI;
    const x = 12 + Math.cos(a) * 3 + (pull ? -pull * 0.8 : 0) + Math.sin(t * PI) * 4 * 0 - 0;
    const y = 3 + t * 26;
    const bulge = Math.sin(t * PI) * 10;
    pts.push([22 - bulge + (1 - Math.sin(t * PI)) * 4 - pull * 0.6 * Math.sin(t * PI), y]);
  }
  for (let i = 0; i < pts.length - 1; i++) {
    const t = i / pts.length;
    cv.line(pts[i][0], pts[i][1], pts[i + 1][0], pts[i + 1][1], mix(pal.a, pal.b, Math.abs(t - 0.5) * 2), 3);
    cv.line(pts[i][0] - 1, pts[i][1], pts[i + 1][0] - 1, pts[i + 1][1], pal.shine, 1);
  }
  cv.line(pts[0][0], pts[0][1], sx, 16, [255, 255, 255, 220], 1);
  cv.line(pts[40][0], pts[40][1], sx, 16, [255, 255, 255, 220], 1);
  // gold tips & grip
  glowDot(cv, pts[0][0], pts[0][1], 1, pal.gem);
  glowDot(cv, pts[40][0], pts[40][1], 1, pal.gem);
  cv.rect(Math.round(pts[20][0]) - 2, 13, 4, 6, pal.gold);
  glowDot(cv, Math.round(pts[20][0]), 16, 2, pal.gem);
  if (pull > 0) { // nocked glowing arrow
    cv.line(sx, 16, 5, 16, [230, 240, 255], 1);
    glowDot(cv, 4, 16, 2, pal.gem);
    cv.line(sx, 16, sx + 3, 14, pal.gem, 1);
    cv.line(sx, 16, sx + 3, 18, pal.gem, 1);
  }
  cv.save(file);
}
function relic(file) {
  const cv = new Canvas(32, 32);
  const cols = ['#ff5a3c', '#ffa63c', '#ffe03c', '#a6ff3c', '#3cff7a', '#3cffe0', '#3ca6ff', '#5a3cff', '#a63cff', '#ff3ce0', '#ff3c7a', '#ffffff'].map(hex);
  cv.circle(16, 16, 13, [255, 214, 120], false);
  cv.circle(16, 16, 9, [255, 120, 140], false);
  for (let i = 0; i < 12; i++) {
    const a = (i / 12) * PI * 2 - PI / 2;
    const x = 16 + Math.cos(a) * 13, y = 16 + Math.sin(a) * 13;
    cv.line(16, 16, x, y, [255, 255, 255, 60], 1);
    glowDot(cv, Math.round(x), Math.round(y), 2, cols[i]);
    cv.circle(Math.round(x), Math.round(y), 1, [255, 255, 255]);
  }
  glowDot(cv, 16, 16, 4, [255, 80, 100]);
  cv.circle(16, 16, 2, [255, 240, 220]);
  cv.circle(16, 16, 1, [255, 40, 60]);
  cv.save(file);
}
function armorIcon(file, piece, pal) {
  const cv = new Canvas(32, 32);
  const P = (x, y, w, h, c) => cv.rect(x, y, w, h, c);
  const shade = (c, x, y) => mul(c, 0.8 + 0.3 * vnoise(x / 3, y / 3, 5));
  const fillR = (x, y, w, h, c) => { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) cv.set(x + i, y + j, shade(mix(c, mul(c, 0.6), j / h), x + i, y + j)); };
  if (piece === 'helmet') {
    fillR(7, 8, 18, 14, pal.main); fillR(7, 20, 4, 6, pal.main); fillR(21, 20, 4, 6, pal.main);
    P(11, 14, 10, 4, [10, 10, 14]); P(14, 14, 4, 2, pal.glow);
    for (const s of [0, 1]) { cv.line(s ? 25 : 7, 10, s ? 29 : 3, 1, pal.trim, 2); cv.line(s ? 27 : 5, 5, s ? 27 : 5, 2, pal.glow, 1); }
    cv.line(16, 8, 16, 2, pal.trim, 2); glowDot(cv, 16, 11, 1, pal.glow);
  } else if (piece === 'chestplate') {
    fillR(8, 8, 16, 18, pal.main); fillR(1, 6, 8, 10, pal.main); fillR(23, 6, 8, 10, pal.main);
    fillR(1, 16, 6, 8, mul(pal.main, 0.8)); fillR(25, 16, 6, 8, mul(pal.main, 0.8));
    P(14, 8, 4, 18, pal.trim); P(8, 22, 16, 2, pal.trim);
    glowDot(cv, 16, 14, 2, pal.glow); cv.circle(16, 14, 1, [255, 255, 255]);
    cv.line(1, 6, 8, 6, pal.trim, 2); cv.line(24, 6, 31, 6, pal.trim, 2);
  } else if (piece === 'leggings') {
    fillR(7, 5, 18, 8, pal.main); fillR(7, 13, 8, 15, pal.main); fillR(17, 13, 8, 15, pal.main);
    P(7, 5, 18, 2, pal.trim); P(15, 13, 2, 8, [10, 10, 14]);
    glowDot(cv, 16, 9, 1, pal.glow); P(8, 22, 6, 1, pal.trim); P(18, 22, 6, 1, pal.trim);
  } else {
    fillR(5, 12, 9, 14, pal.main); fillR(18, 12, 9, 14, pal.main);
    fillR(3, 22, 12, 6, mul(pal.main, 0.85)); fillR(17, 22, 12, 6, mul(pal.main, 0.85));
    P(5, 12, 9, 2, pal.trim); P(18, 12, 9, 2, pal.trim); glowDot(cv, 9, 18, 1, pal.glow); glowDot(cv, 22, 18, 1, pal.glow);
    P(3, 27, 12, 1, pal.trim); P(17, 27, 12, 1, pal.trim);
  }
  cv.save(file);
}
function armorLayer(file, pal, seed) {
  const cv = new Canvas(64, 32);
  const R = rng(seed);
  for (let y = 0; y < 32; y++) for (let x = 0; x < 64; x++) {
    const n = vnoise(x / 3, y / 3, seed);
    let c = mix(mul(pal.main, 0.75), mul(pal.main, 1.1), n);
    if (y % 8 === 0 || y % 8 === 7) c = mix(c, pal.trim, 0.85);
    if ((x + (y >> 3) * 3) % 8 === 0 && y % 8 > 1 && y % 8 < 6) c = mix(c, pal.trim, 0.6);
    if ((x % 8 === 3 || x % 8 === 4) && y % 8 === 3 && hash2(x >> 3, y >> 3, seed) > 0.45) c = pal.glow;
    cv.set(x, y, c);
  }
  cv.save(file);
}
const swordPal = { core: hex('#d8f4ff'), edge: hex('#2f8bff'), shine: hex('#ffffff'), gold: hex('#f0b840'), gem: hex('#ff3c5a') };
const futurePal = { core: hex('#f4fbff'), edge: hex('#3cffd8'), shine: hex('#ffffff'), gold: hex('#9aa8c8'), gem: hex('#3cffd8') };
sword(`${A}/textures/item/chosen_sword.png`, swordPal);
sword(`${A}/textures/item/future_blade.png`, futurePal);
const bpal = { a: hex('#1c1a2e'), b: hex('#7a52d8'), shine: hex('#e8d8ff'), gold: hex('#f0b840'), gem: hex('#ff4e7a') };
for (let i = 0; i < 4; i++) bow(`${A}/textures/item/chosen_bow${i === 0 ? '' : '_pulling_' + (i - 1)}.png`, bpal, i);
relic(`${A}/textures/item/twelve_hands.png`);
const heroPal = { main: hex('#d8b24a'), trim: hex('#fff1b8'), glow: hex('#ff3c5a') };
const futureArm = { main: hex('#cfe8f6'), trim: hex('#3cffd8'), glow: hex('#3cffd8') };
for (const p of ['helmet', 'chestplate', 'leggings', 'boots']) {
  armorIcon(`${A}/textures/item/hero_${p}.png`, p, heroPal);
  armorIcon(`${A}/textures/item/future_${p}.png`, p, futureArm);
}
armorLayer(`${A}/textures/models/armor/hero_layer_1.png`, heroPal, 3);
armorLayer(`${A}/textures/models/armor/hero_layer_2.png`, heroPal, 4);
armorLayer(`${A}/textures/models/armor/future_layer_1.png`, futureArm, 5);
armorLayer(`${A}/textures/models/armor/future_layer_2.png`, futureArm, 6);

/* ───────── particles ───────── */
{
  const cv = new Canvas(32, 32);
  for (let y = 0; y < 32; y++) for (let x = 0; x < 32; x++) {
    const d = Math.hypot(x - 15.5, y - 15.5) / 16;
    if (d < 1) cv.set(x, y, [255, 255, 255, Math.min(1, Math.pow(1 - d, 1.7) * 1.4) * 255]);
  }
  cv.save(`${A}/textures/particle/glow.png`);
  const sp = new Canvas(32, 32);
  for (let y = 0; y < 32; y++) for (let x = 0; x < 32; x++) {
    const dx = Math.abs(x - 15.5) / 16, dy = Math.abs(y - 15.5) / 16;
    const v = Math.max(0, 1 - Math.pow(Math.pow(dx, 0.5) + Math.pow(dy, 0.5), 2));
    const core = Math.max(0, 1 - Math.hypot(dx, dy) * 3);
    if (v + core > 0.02) sp.set(x, y, [255, 255, 255, Math.min(1, v + core) * 255]);
  }
  sp.save(`${A}/textures/particle/spark.png`);
  const pt = new Canvas(16, 16);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const dx = (x - 7.5) / 5, dy = (y - 7.5) / 7.5;
    if (dx * dx + dy * dy < 1 && (dy > -0.5 || Math.abs(dx) < 0.6)) pt.set(x, y, mix([255, 232, 240], [255, 160, 200], (y / 16)).concat([255]));
  }
  pt.save(`${A}/textures/particle/petal.png`);
  const names = { glow_gold: 'glow', glow_red: 'glow', glow_cyan: 'glow', glow_violet: 'glow', glow_green: 'glow', glow_white: 'glow', spark_gold: 'spark', spark_cyan: 'spark', spark_red: 'spark', petal: 'petal' };
  for (const [n, t] of Object.entries(names)) write(`${A}/particles/${n}.json`, { textures: [`${ID}:${t}`] });
}

/* ───────── item models ───────── */
const gen = (tex) => ({ parent: 'item/generated', textures: { layer0: `${ID}:item/${tex}` } });
const hand = (tex) => ({ parent: 'item/handheld', textures: { layer0: `${ID}:item/${tex}` } });
write(`${A}/models/item/chosen_sword.json`, hand('chosen_sword'));
write(`${A}/models/item/future_blade.json`, hand('future_blade'));
write(`${A}/models/item/twelve_hands.json`, gen('twelve_hands'));
for (const p of ['helmet', 'chestplate', 'leggings', 'boots']) { write(`${A}/models/item/hero_${p}.json`, gen('hero_' + p)); write(`${A}/models/item/future_${p}.json`, gen('future_' + p)); }
write(`${A}/models/item/chosen_bow.json`, {
  parent: 'item/bow', textures: { layer0: `${ID}:item/chosen_bow` },
  display: { thirdperson_righthand: { rotation: [-80, 260, -40], translation: [-1, -2, 2.5], scale: [0.9, 0.9, 0.9] }, thirdperson_lefthand: { rotation: [-80, -280, 40], translation: [-1, -2, 2.5], scale: [0.9, 0.9, 0.9] }, firstperson_righthand: { rotation: [0, -90, 25], translation: [1.13, 3.2, 1.13], scale: [0.68, 0.68, 0.68] }, firstperson_lefthand: { rotation: [0, 90, -25], translation: [1.13, 3.2, 1.13], scale: [0.68, 0.68, 0.68] } },
  overrides: [0, 1, 2].map((i) => ({ predicate: { pulling: 1, ...(i ? { pull: i === 1 ? 0.4 : 0.8 } : {}) }, model: `${ID}:item/chosen_bow_pulling_${i}` })),
});
for (let i = 0; i < 3; i++) write(`${A}/models/item/chosen_bow_pulling_${i}.json`, { parent: `${ID}:item/chosen_bow`, textures: { layer0: `${ID}:item/chosen_bow_pulling_${i}` }, overrides: undefined });
// spawn eggs
for (const e of ['great_sheep_spawn_egg', 'forgotten_one_spawn_egg', 'ancient_guardian_spawn_egg', 'true_guardian_spawn_egg']) write(`${A}/models/item/${e}.json`, { parent: 'item/template_spawn_egg' });

/* ───────── lang ───────── */
const L = {
  'itemGroup.forgotten_guardian': 'The Forgotten Great One · ผู้ยิ่งใหญ่ที่ถูกลืม',
  'entity.forgotten_guardian.great_sheep': 'Great-Wish Sheep · อยากยิ่งใหญ่',
  'entity.forgotten_guardian.forgotten_one': 'The Forgotten Great One · ผู้ยิ่งใหญ่ที่ถูกลืม',
  'entity.forgotten_guardian.ancient_guardian': 'The Ancient Guardian · ผู้พิทักษ์โบราณ',
  'entity.forgotten_guardian.true_guardian': 'The True Guardian · ผู้พิทักษ์แท้จริง',
  'entity.forgotten_guardian.wool_spirit': 'Wool Spirit · วิญญาณขนแกะ',
  'item.forgotten_guardian.great_sheep_spawn_egg': 'Spawn Great-Wish Sheep',
  'item.forgotten_guardian.forgotten_one_spawn_egg': 'Spawn Phase 1 · Forgotten Great One',
  'item.forgotten_guardian.ancient_guardian_spawn_egg': 'Spawn Phase 2 · Ancient Guardian',
  'item.forgotten_guardian.true_guardian_spawn_egg': 'Spawn Phase 3 · True Guardian',
  'item.forgotten_guardian.chosen_sword': 'Sword of the Chosen · ดาบผู้ถูกเลือก',
  'item.forgotten_guardian.chosen_bow': 'Bow of the Chosen · ธนูผู้ถูกเลือก',
  'item.forgotten_guardian.twelve_hands': 'Relic of the Twelve Hands · พลังแห่งสิบสองกร',
  'item.forgotten_guardian.future_blade': 'Blade of the Future · ดาบแห่งอนาคต',
  'item.forgotten_guardian.hero_helmet': 'Hero\'s Helm · หมวกของวีรบุรุษ',
  'item.forgotten_guardian.hero_chestplate': 'Hero\'s Cuirass · เกราะของวีรบุรุษ',
  'item.forgotten_guardian.hero_leggings': 'Hero\'s Greaves · เกราะขาของวีรบุรุษ',
  'item.forgotten_guardian.hero_boots': 'Hero\'s Boots · รองเท้าของวีรบุรุษ',
  'item.forgotten_guardian.future_helmet': 'Helm of Tomorrow · หมวกจากอนาคต',
  'item.forgotten_guardian.future_chestplate': 'Chest of Tomorrow · เกราะจากอนาคต',
  'item.forgotten_guardian.future_leggings': 'Greaves of Tomorrow · เกราะขาจากอนาคต',
  'item.forgotten_guardian.future_boots': 'Boots of Tomorrow · รองเท้าจากอนาคต',
  'key.categories.forgotten_guardian': 'Twelve Hands · สิบสองกร',
  'death.attack.guardian_power': '%1$s was erased by a Guardian power',
  'death.attack.guardian_power.player': '%1$s was erased by the power of %2$s',
  'subtitles.forgotten_guardian.gong': 'Gong rings', 'subtitles.forgotten_guardian.roar': 'Guardian roars', 'subtitles.forgotten_guardian.boom': 'Shockwave', 'subtitles.forgotten_guardian.chime': 'Chime', 'subtitles.forgotten_guardian.drum': 'War drum', 'subtitles.forgotten_guardian.whoosh': 'Whoosh',
};
for (let i = 0; i < 12; i++) L[`key.forgotten_guardian.hand_${i + 1}`] = `Hand ${i + 1}`;
L['key.forgotten_guardian.armor_blast'] = 'Future Armor: Energy Blast';
write(`${A}/lang/en_us.json`, L);
const T = { ...L };
for (const k of Object.keys(T)) if (T[k].includes(' · ')) T[k] = T[k].split(' · ')[1];
Object.assign(T, { 'key.categories.forgotten_guardian': 'สิบสองกร', 'key.forgotten_guardian.armor_blast': 'เกราะอนาคต: ปล่อยพลัง' });
const HN = ['เปลวสุริยา', 'สายฟ้าฟาด', 'น้ำแข็งนิรันดร์', 'พสุธาคำราม', 'สายลมพิฆาต', 'แสงศักดิ์สิทธิ์', 'เงาลวง', 'ป่าพิทักษ์', 'กาลเวลาหยุดนิ่ง', 'ฝนดาวตก', 'ทำลายล้าง', 'เรียกวิญญาณ'];
HN.forEach((n, i) => { T[`key.forgotten_guardian.hand_${i + 1}`] = `มือที่ ${i + 1}: ${n}`; });
write(`${A}/lang/th_th.json`, T);

/* ───────── data ───────── */
write(`${DATA}/damage_type/guardian_power.json`, { message_id: 'guardian_power', scaling: 'never', exhaustion: 0.0 });
for (const tag of ['bypasses_armor', 'bypasses_cooldown', 'bypasses_effects', 'no_knockback']) {
  if (tag === 'no_knockback') continue;
  write(`${DATA.replace('forgotten_guardian', 'minecraft')}/tags/damage_type/${tag}.json`, { values: [`${ID}:guardian_power`] });
}
write('/home/user/sandbox/mod/src/main/resources/pack.mcmeta', { pack: { description: 'The Forgotten Great One resources', pack_format: 15 } });
console.log('assets done');

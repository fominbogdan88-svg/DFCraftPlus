// Генератор карты «Заброшенный мир» (dfcraft:abandoned_world), версия 1.
// Запуск:  node scripts/gen-map.mjs  ->  src/data/abandoned_world_v1.json
// Карта детерминирована (seed ниже): один и тот же JSON для игры, плана и 3D-просмотра.
//
// Система координат: x — на восток, z — на юг, y — абсолютная высота блоков.
// Локальные x/z = 0..55, то есть одна «делянка» PlotAllocator (шаг 64). Земля — y = 64.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const W = 56, D = 56, Y0 = 60, Y1 = 96, H = Y1 - Y0 + 1;
const GROUND = 64;
const SEED = 20260101;

// ---------------------------------------------------------------- утилиты
function mulberry32(a) {
  return () => {
    a |= 0; a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rng = mulberry32(SEED);
const ri = (a, b) => a + Math.floor(rng() * (b - a + 1));
function cellHash(x, z, salt = 0) {
  let h = (Math.imul(x + 1013, 73856093) ^ Math.imul(z - 77, 19349663) ^ Math.imul(salt + 31, 83492791)) | 0;
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  return ((h ^ (h >>> 16)) >>> 0) / 4294967296;
}

const palette = ['minecraft:air'];
const pidx = new Map([['minecraft:air', 0]]);
const grid = new Uint16Array(W * H * D);
const idx = (x, y, z) => ((y - Y0) * D + z) * W + x;
const inb = (x, y, z) => x >= 0 && x < W && z >= 0 && z < D && y >= Y0 && y <= Y1;
function pid(b) {
  if (!b.includes(':')) b = 'minecraft:' + b;
  let i = pidx.get(b);
  if (i === undefined) { i = palette.length; palette.push(b); pidx.set(b, i); }
  return i;
}
const nameAt = (x, y, z) => (inb(x, y, z) ? palette[grid[idx(x, y, z)]] : 'minecraft:air');
const isAir = (x, y, z) => nameAt(x, y, z) === 'minecraft:air';
function set(x, y, z, b) { if (inb(x, y, z)) grid[idx(x, y, z)] = pid(b); }
function setIfAir(x, y, z, b) { if (isAir(x, y, z)) set(x, y, z, b); }
function fill(x1, y1, z1, x2, y2, z2, b) {
  for (let y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
    for (let z = Math.min(z1, z2); z <= Math.max(z1, z2); z++)
      for (let x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) set(x, y, z, typeof b === 'function' ? b(x, y, z) : b);
}
/** Взвешенный выбор: mix([['a', 3], ['b', 1]]) -> функция (x,y,z) -> блок (детерминированно по клетке). */
function mix(list, salt = 0) {
  const total = list.reduce((s, [, w]) => s + w, 0);
  return (x, y, z) => {
    let r = cellHash(x * 7 + y * 13, z * 11 - y * 5, salt) * total;
    for (const [b, w] of list) { if ((r -= w) < 0) return b; }
    return list[0][0];
  };
}
const reserved = Array.from({ length: W }, () => new Uint8Array(D));
function reserve(x1, z1, x2, z2, v = 1) {
  for (let x = Math.max(0, x1); x <= Math.min(W - 1, x2); x++)
    for (let z = Math.max(0, z1); z <= Math.min(D - 1, z2); z++) reserved[x][z] = v;
}
/** Оболочка коробки (стены без пола и потолка). */
function walls(x1, y1, z1, x2, y2, z2, b) {
  fill(x1, y1, z1, x2, y2, z1, b); fill(x1, y1, z2, x2, y2, z2, b);
  fill(x1, y1, z1, x1, y2, z2, b); fill(x2, y1, z1, x2, y2, z2, b);
}
function line(x1, y1, z1, x2, y2, z2, b) {
  const n = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1), Math.abs(z2 - z1), 1);
  for (let i = 0; i <= n; i++)
    set(Math.round(x1 + ((x2 - x1) * i) / n), Math.round(y1 + ((y2 - y1) * i) / n), Math.round(z1 + ((z2 - z1) * i) / n), b);
}

// ---------------------------------------------------------------- материалы
const BRICK = mix([['bricks', 5], ['stone_bricks', 2], ['cracked_stone_bricks', 2], ['mossy_stone_bricks', 1]], 1);
const STONEWALL = mix([['stone_bricks', 4], ['cracked_stone_bricks', 3], ['mossy_stone_bricks', 3], ['cobblestone', 2], ['mossy_cobblestone', 1]], 2);
const WOODFLOOR = mix([['spruce_planks', 5], ['dark_oak_planks', 3], ['coarse_dirt', 1], ['mud', 1]], 3);
const ROADMIX = mix([['gravel', 3], ['coarse_dirt', 1.5], ['andesite', 2], ['cobblestone', 1.5], ['mossy_cobblestone', 1], ['stone', 1]], 4);
const PLAZAMIX = mix([['stone_bricks', 4], ['cracked_stone_bricks', 3], ['mossy_stone_bricks', 2], ['andesite', 1], ['gravel', 1]], 5);
const GROUNDMIX = mix([['coarse_dirt', 5], ['podzol', 3], ['dirt', 2], ['grass_block', 3], ['moss_block', 1.5], ['gravel', 1.5], ['mud', 0.7]], 6);
const CONCRETE = mix([['light_gray_concrete', 4], ['gray_concrete', 3], ['cracked_stone_bricks', 1.5], ['andesite', 1.5]], 7);
const COPPER = mix([['weathered_cut_copper', 3], ['oxidized_cut_copper', 4], ['cut_copper', 1]], 8);

// ---------------------------------------------------------------- метки для плана
const zones = [];
const pois = [];
function zone(id, name, kind, x1, z1, x2, z2) { zones.push({ id, name, kind, x1, z1, x2, z2 }); }

// ================================================================ ЗЕМЛЯ
for (let x = 0; x < W; x++) for (let z = 0; z < D; z++) {
  set(x, 61, z, 'stone'); set(x, 62, z, 'stone'); set(x, 63, z, 'dirt');
  set(x, GROUND, z, GROUNDMIX(x, GROUND, z));
}

// ================================================================ ДОРОГИ И ПЛОЩАДЬ
function road(x1, z1, x2, z2) {
  fill(x1, GROUND, z1, x2, GROUND, z2, ROADMIX); reserve(x1, z1, x2, z2);
}
road(0, 26, 55, 29);
road(26, 0, 29, 55);
// площадь
fill(22, GROUND, 22, 33, GROUND, 33, PLAZAMIX); reserve(22, 22, 33, 33);
// тропинки к зданиям
function path_(x1, z1, x2, z2) {
  fill(x1, GROUND, z1, x2, GROUND, z2, mix([['gravel', 3], ['coarse_dirt', 2], ['cobblestone', 1]], 9)); reserve(x1, z1, x2, z2);
}
path_(14, 18, 16, 25);   // школа -> дорога
path_(41, 18, 43, 25);   // часовня -> дорога
path_(46, 44, 46, 29);   // магазин АЗС (северный вход) -> дорога (узкая)
path_(7, 19, 8, 18);
path_(36, 43, 52, 43);
path_(28, 54, 28, 54);
// фонтан (высохший)
walls(25, GROUND, 25, 30, GROUND + 1, 30, 'stone_bricks');
fill(26, GROUND, 26, 29, GROUND, 29, mix([['mud', 3], ['clay', 2], ['coarse_dirt', 1]], 10));
fill(27, GROUND + 1, 27, 28, GROUND + 3, 28, 'stone_bricks');
set(27, GROUND + 4, 27, 'stone_brick_slab'); set(28, GROUND + 4, 28, 'cracked_stone_bricks');
set(26, GROUND + 1, 25, 'air'); set(29, GROUND + 1, 30, 'air'); set(25, GROUND + 1, 28, 'air');
set(27, GROUND + 1, 26, 'cobweb');
zone('plaza', 'Площадь с фонтаном', 'plaza', 22, 22, 33, 33);
pois.push({ id: 'fountain', name: 'Высохший фонтан', x: 27.5, z: 27.5 });

// ================================================================ ФОНАРНЫЕ СТОЛБЫ
function lamp(x, z, lit = false) {
  fill(x, GROUND + 1, z, x, GROUND + 4, z, 'stone_brick_wall');
  set(x, GROUND + 5, z, 'iron_bars');
  set(x + 1, GROUND + 5, z, 'iron_bars');
  if (lit) set(x + 1, GROUND + 4, z, 'lantern[hanging=true]');
  else if (cellHash(x, z, 50) > 0.5) set(x + 1, GROUND + 4, z, 'chain');
  reserved[x][z] = 1;
}
[[22, 22, true], [33, 22], [22, 33], [33, 33, true], [24, 12], [31, 6, true], [24, 45], [31, 38], [40, 31], [16, 31]].forEach(([x, z, l]) => lamp(x, z, !!l));

// ================================================================ ШКОЛА (северо-запад)
function school() {
  const x1 = 3, z1 = 3, x2 = 19, z2 = 17;
  reserve(x1 - 1, z1 - 1, x2 + 1, z2 + 1);
  fill(x1, GROUND, z1, x2, GROUND, z2, WOODFLOOR);
  walls(x1, GROUND + 1, z1, x2, GROUND + 5, z2, BRICK);
  // перегородка коридора
  fill(x1, GROUND + 1, 11, x2, GROUND + 5, 11, STONEWALL);
  fill(10, GROUND + 1, 11, 12, GROUND + 3, 11, 'air');
  // окна
  for (let y = GROUND + 2; y <= GROUND + 3; y++) {
    for (let x = x1 + 2; x <= x2 - 2; x++) if (x % 4 !== 0) {
      for (const z of [z1, z2]) if (!(z === z1 && y >= GROUND + 2)) set(x, y, z, cellHash(x, y + z, 11) < 0.4 ? 'glass_pane' : 'air');
    }
    for (let z = z1 + 2; z <= z2 - 2; z++) if (z % 4 !== 3 && z !== 11) for (const x of [x1, x2]) set(x, y, z, cellHash(x + z, y, 12) < 0.4 ? 'glass_pane' : 'air');
  }
  // класс: доска, парты, стулья, кафедра
  fill(6, GROUND + 2, z1 + 1, 16, GROUND + 3, z1 + 1, 'black_concrete');
  fill(6, GROUND + 2, z1, 16, GROUND + 3, z1, BRICK);
  fill(6, GROUND + 4, z1 + 1, 16, GROUND + 4, z1 + 1, 'spruce_slab[type=top]');
  for (const z of [7, 9]) for (const x of [5, 6, 7, 8, 14, 15, 16, 17]) {
    if (cellHash(x, z, 13) < 0.22) continue;
    set(x, GROUND + 1, z, 'spruce_slab');
    if (cellHash(x, z, 14) < 0.7) set(x, GROUND + 1, z + 1, 'spruce_stairs[facing=north]');
  }
  set(11, GROUND + 1, 5, 'lectern[facing=south]');
  set(11, GROUND + 1, 4, 'spruce_planks'); // подиум за кафедрой не мешает доске
  set(11, GROUND + 3, 6, 'light[level=12]');
  // коридор: шкафчики
  for (let x = 4; x <= 18; x += 2) if (x < 14 || x > 16) { set(x, GROUND + 1, 16, 'iron_bars'); set(x, GROUND + 2, 16, 'iron_bars'); }
  // дверь на юг
  fill(14, GROUND + 1, z2, 16, GROUND + 3, z2, 'air');
  set(13, GROUND + 4, z2, 'stone_brick_stairs[facing=east,half=top]'); set(17, GROUND + 4, z2, 'stone_brick_stairs[facing=west,half=top]');
  // крыша: плоская, с провалом
  fill(x1, GROUND + 6, z1, x2, GROUND + 6, z2, mix([['stone_brick_slab', 4], ['cobblestone_slab', 2], ['dark_oak_planks', 1]], 15));
  for (let x = x1; x <= x2; x++) for (let z = z1; z <= z2; z++) {
    const hole = (x >= 11 && z <= 10) || cellHash(x, z, 16) < 0.1;
    if (hole) set(x, GROUND + 6, z, 'air');
  }
  // потолочные балки над провалом
  for (let x = 11; x <= 19; x += 2) fill(x, GROUND + 5, z1, x, GROUND + 5, 10, 'dark_oak_log[axis=z]');
  // обвал стен в северо-восточном углу
  for (let x = 15; x <= x2; x++) for (let z = z1; z <= 8; z++) for (let y = GROUND + 4; y <= GROUND + 5; y++) if (cellHash(x, z + y, 17) < 0.8) set(x, y, z, 'air');
  // обломки
  for (let x = 12; x <= 18; x++) for (let z = 4; z <= 10; z++) if (cellHash(x, z, 18) < 0.28) {
    set(x, GROUND + 1, z, mix([['cobblestone', 2], ['bricks', 2], ['stone_brick_stairs[facing=north]', 1], ['cracked_stone_bricks', 1]], 19)(x, 0, z));
  }
  // паутина
  for (const [x, z] of [[4, 4], [18, 16], [4, 16], [4, 10], [12, 12]]) set(x, GROUND + 4, z, 'cobweb');
  // флагшток у входа
  fill(12, GROUND + 1, 19, 12, GROUND + 7, 19, 'iron_bars'); set(13, GROUND + 7, 19, 'gray_wool'); set(13, GROUND + 6, 19, 'gray_wool');
  zone('school', 'Школа №3', 'building', x1, z1, x2, z2);
  pois.push({ id: 'lectern1', name: 'Кафедра 1 — класс', x: 11.5, z: 5.5, kind: 'lectern' });
}
school();

// ================================================================ ЧАСОВНЯ (северо-восток)
function chapel() {
  const x1 = 36, z1 = 2, x2 = 48, z2 = 17;
  reserve(x1 - 1, z1 - 1, 54, z2 + 1);
  fill(x1, GROUND, z1, x2, GROUND, z2, mix([['polished_andesite', 3], ['stone_bricks', 3], ['cracked_stone_bricks', 2], ['mossy_stone_bricks', 2], ['gravel', 1]], 20));
  walls(x1, GROUND + 1, z1, x2, GROUND + 7, z2, STONEWALL);
  // контрфорсы
  for (let z = z1; z <= z2; z += 5) for (const x of [x1 - 1, x2 + 1]) fill(x, GROUND + 1, z, x, GROUND + 5, z, 'stone_bricks');
  // готические окна
  for (const z of [5, 6, 9, 10, 13, 14]) for (const x of [x1, x2]) {
    for (let y = GROUND + 3; y <= GROUND + 6; y++) {
      const g = cellHash(x + z, y, 21);
      set(x, y, z, g < 0.35 ? 'purple_stained_glass_pane' : g < 0.5 ? 'red_stained_glass_pane' : 'air');
    }
  }
  // дверь (юг) и стрельчатая арка
  fill(41, GROUND + 1, z2, 43, GROUND + 4, z2, 'air');
  fill(41, GROUND + 5, z2, 43, GROUND + 5, z2, 'stone_bricks');
  // розетка над дверью
  fill(41, GROUND + 6, z2, 43, GROUND + 6, z2, 'air'); set(42, GROUND + 6, z2, 'red_stained_glass');
  // скамьи
  for (const z of [7, 9, 11, 13, 15]) for (const x of [38, 39, 40, 44, 45, 46]) {
    if (cellHash(x, z, 22) < 0.25) continue;
    set(x, GROUND + 1, z, 'dark_oak_slab');
  }
  // алтарь и кафедра
  fill(40, GROUND + 1, 3, 44, GROUND + 1, 3, 'stone_brick_slab');
  fill(41, GROUND + 1, 4, 43, GROUND + 1, 4, 'stone_bricks');
  set(42, GROUND + 2, 4, 'lectern[facing=south]');
  set(42, GROUND + 4, 5, 'light[level=12]');
  set(38, GROUND + 1, 3, 'candle[candles=3,lit=false]'); set(46, GROUND + 1, 3, 'candle[candles=2,lit=false]');
  // двускатная крыша
  for (let z = z1; z <= z2; z++) {
    for (let k = 0; k <= 5; k++) {
      const y = GROUND + 8 + k;
      set(x1 + k, y, z, `stone_brick_stairs[facing=east]`);
      set(x2 - k, y, z, `stone_brick_stairs[facing=west]`);
    }
    set(42, GROUND + 14, z, 'stone_brick_slab');
  }
  for (const z of [z1, z2]) for (let k = 0; k <= 5; k++) {
    const y = GROUND + 8 + k;
    fill(x1 + k + 1, y, z, x2 - k - 1, y, z, STONEWALL);
  }
  // стропила и провал крыши
  for (let z = z1 + 1; z < z2; z += 3) fill(x1 + 1, GROUND + 7, z, x2 - 1, GROUND + 7, z, 'dark_oak_log[axis=x]');
  for (let x = x1; x <= x2; x++) for (let z = z1 + 1; z < z2; z++) for (let y = GROUND + 8; y <= GROUND + 14; y++) {
    const hole = x >= 38 && x <= 46 && z >= 6 && z <= 12;
    if ((hole && cellHash(x, z + y, 23) < 0.92) || (cellHash(x, z + y, 24) < 0.09)) set(x, y, z, 'air');
  }
  // обломки в нефе
  for (let x = 38; x <= 46; x++) for (let z = 6; z <= 12; z++) if (cellHash(x, z, 25) < 0.22 && isAir(x, GROUND + 1, z)) set(x, GROUND + 1, z, mix([['stone_brick_stairs[facing=south]', 2], ['cobblestone', 2], ['dark_oak_stairs[facing=east]', 1], ['mossy_cobblestone', 1]], 26)(x, 0, z));
  // колокольня
  const tx1 = 49, tz1 = 2, tx2 = 53, tz2 = 6;
  fill(tx1, GROUND, tz1, tx2, GROUND, tz2, 'stone_bricks');
  walls(tx1, GROUND + 1, tz1, tx2, GROUND + 18, tz2, STONEWALL);
  fill(x2, GROUND + 1, 4, 49, GROUND + 2, 4, 'air'); // проход из нефа
  for (let y = GROUND + 1; y <= GROUND + 18; y++) set(50, y, 4, 'ladder[facing=east]');
  // бойницы
  for (const y of [GROUND + 5, GROUND + 10, GROUND + 14]) { set(53, y, 4, 'air'); set(51, y, 6, 'air'); set(51, y, 2, 'air'); }
  // звонница: арки
  for (let y = GROUND + 19; y <= GROUND + 21; y++) {
    for (const [x, z] of [[tx1, tz1], [tx2, tz1], [tx1, tz2], [tx2, tz2]]) set(x, y, z, 'stone_bricks');
  }
  fill(tx1, GROUND + 19, tz1, tx2, GROUND + 19, tz2, 'dark_oak_planks');
  fill(tx1 + 1, GROUND + 19, tz1 + 1, tx2 - 1, GROUND + 19, tz2 - 1, 'air');
  fill(tx1, GROUND + 19, 4, tx2, GROUND + 19, 4, 'air');
  fill(tx1, GROUND + 22, tz1, tx2, GROUND + 22, tz2, 'stone_brick_slab');
  for (let x = tx1; x <= tx2; x++) for (let z = tz1; z <= tz2; z++) if (cellHash(x, z, 27) < 0.35) set(x, GROUND + 22, z, 'air');
  fill(51, GROUND + 21, 4, 51, GROUND + 21, 4, 'dark_oak_planks');
  set(51, GROUND + 20, 4, 'bell[attachment=ceiling,facing=north]');
  fill(tx1, GROUND + 19, tz1, tx1, GROUND + 21, tz1, 'stone_bricks');
  // кладбищенская ограда и кресты
  for (let x = 36; x <= 48; x += 2) set(x, GROUND + 1, 19, 'iron_bars');
  for (const [x, z] of [[37, 20], [47, 21], [45, 22], [38, 23]]) { set(x, GROUND + 1, z, 'cobblestone'); set(x, GROUND + 2, z, 'cobblestone_wall'); set(x - 1, GROUND + 2, z, 'cobblestone_wall'); set(x + 1, GROUND + 2, z, 'cobblestone_wall'); }
  zone('chapel', 'Часовня', 'building', x1, z1, 53, z2);
  pois.push({ id: 'lectern2', name: 'Кафедра 2 — алтарь', x: 42.5, z: 4.5, kind: 'lectern' });
  pois.push({ id: 'bell', name: 'Колокольня', x: 51.5, z: 4.5 });
}
chapel();

// ================================================================ АЗС (юго-восток)
function car(x, z, alongX, body) {
  const lx = alongX ? 4 : 2, lz = alongX ? 2 : 4;
  fill(x, GROUND + 1, z, x + lx - 1, GROUND + 1, z + lz - 1, body);
  for (const [dx, dz] of [[0, 0], [lx - 1, 0], [0, lz - 1], [lx - 1, lz - 1]]) set(x + dx, GROUND + 1, z + dz, 'black_concrete');
  const cx1 = alongX ? x + 1 : x, cx2 = alongX ? x + 2 : x + 1, cz1 = alongX ? z : z + 1, cz2 = alongX ? z + 1 : z + 2;
  fill(cx1, GROUND + 2, cz1, cx2, GROUND + 2, cz2, cellHash(x, z, 31) < 0.5 ? 'tinted_glass' : 'glass');
  fill(cx1, GROUND + 3, cz1, cx2, GROUND + 3, cz2, body);
  reserve(x - 1, z - 1, x + lx, z + lz);
}
function gasStation() {
  reserve(34, 34, 54, 53);
  fill(35, GROUND, 34, 54, GROUND, 43, mix([['polished_andesite', 3], ['andesite', 2], ['stone', 2], ['gravel', 1], ['cracked_stone_bricks', 1]], 32));
  // навес
  for (let x = 38; x <= 50; x++) for (let z = 36; z <= 41; z++) set(x, GROUND + 6, z, cellHash(x, z, 33) < 0.12 ? 'air' : COPPER(x, 0, z).replace(/$/, '_slab'));
  for (const [x, z] of [[38, 36], [50, 36], [38, 41], [50, 41], [44, 36], [44, 41]]) fill(x, GROUND + 1, z, x, GROUND + 5, z, 'oxidized_cut_copper');
  // колонки
  for (const x of [41, 44, 47]) {
    fill(x - 1, GROUND + 1, 38, x + 1, GROUND + 1, 38, 'light_gray_concrete_slab');
    fill(x, GROUND + 1, 38, x, GROUND + 1, 38, 'red_terracotta');
    set(x, GROUND + 2, 38, 'gray_concrete'); set(x + 1, GROUND + 2, 38, 'iron_bars');
  }
  fill(41, GROUND + 1, 38, 41, GROUND + 1, 38, 'red_terracotta');
  // мачта-указатель
  fill(53, GROUND + 1, 38, 53, GROUND + 10, 38, 'gray_concrete');
  fill(53, GROUND + 9, 36, 53, GROUND + 11, 40, mix([['orange_concrete', 4], ['yellow_concrete', 2], ['air', 3]], 34));
  // магазин
  const sx1 = 44, sz1 = 45, sx2 = 52, sz2 = 51;
  fill(sx1, GROUND, sz1, sx2, GROUND, sz2, mix([['light_gray_concrete', 3], ['gray_concrete', 2], ['cracked_stone_bricks', 1]], 35));
  walls(sx1, GROUND + 1, sz1, sx2, GROUND + 4, sz2, CONCRETE);
  fill(46, GROUND + 2, sz1, 50, GROUND + 3, sz1, mix([['air', 3], ['glass', 1]], 36)); // разбитая витрина
  fill(46, GROUND + 1, sz1, 47, GROUND + 2, sz1, 'air'); // проход
  fill(sx1, GROUND + 5, sz1, sx2, GROUND + 5, sz2, mix([['smooth_stone_slab', 4], ['stone_brick_slab', 1]], 37));
  for (let x = sx1; x <= sx2; x++) for (let z = sz1; z <= sz2; z++) if ((x >= 49 && z >= 49) || cellHash(x, z, 38) < 0.1) set(x, GROUND + 5, z, 'air');
  fill(46, GROUND + 1, 48, 50, GROUND + 1, 48, 'dark_oak_planks'); // прилавок
  fill(46, GROUND + 2, 48, 46, GROUND + 2, 48, 'barrel');
  for (let z = 46; z <= 50; z += 2) set(52 - 1, GROUND + 1, z, 'barrel');
  set(50, GROUND + 1, 50, 'lectern[facing=north]');
  set(50, GROUND + 3, 49, 'light[level=12]');
  set(46, GROUND + 4, sz1, 'cobweb');
  // машины
  car(36, 46, true, 'red_terracotta');
  car(37, 49, true, 'light_blue_terracotta');
  car(39, 44, false, 'brown_terracotta');
  zone('gas', 'Заправка', 'building', 35, 34, 54, 51);
  pois.push({ id: 'lectern3', name: 'Кафедра 3 — магазин', x: 50.5, z: 50.5, kind: 'lectern' });
}
gasStation();

// ================================================================ КОЛЕСО ОБОЗРЕНИЯ (юго-запад)
function ferrisWheel() {
  const cx = 13, cy = 77, R = 9, zA = 43, zB = 45;
  reserve(3, 41, 23, 47);
  const rim = 'weathered_cut_copper', spoke = 'oxidized_cut_copper';
  const pts = [];
  for (let i = 0; i < 64; i++) {
    const a = (i / 64) * Math.PI * 2;
    pts.push([Math.round(cx + R * Math.cos(a)), Math.round(cy + R * Math.sin(a))]);
  }
  for (const z of [zA, zB]) {
    pts.forEach(([x, y]) => { if (cellHash(x, y, 40 + z) > 0.07) set(x, y, z, rim); });
    for (let k = 0; k < 8; k++) {
      const a = (k / 8) * Math.PI * 2;
      line(cx, cy, z, Math.round(cx + R * Math.cos(a)), Math.round(cy + R * Math.sin(a)), z, spoke);
    }
  }
  fill(cx, cy, zA, cx, cy, zB, 'iron_block'); fill(cx - 1, cy - 1, 44, cx + 1, cy + 1, 44, 'iron_block');
  // опоры (А-образные), с обеих сторон колеса
  for (const z of [zA - 1, zB + 1]) {
    line(cx, cy - 1, z, 5, GROUND + 1, z, 'dark_oak_log[axis=y]'); line(cx + 1, cy - 1, z, 6, GROUND + 1, z, 'dark_oak_log[axis=y]');
    line(cx, cy - 1, z, 21, GROUND + 1, z, 'dark_oak_log[axis=y]'); line(cx - 1, cy - 1, z, 20, GROUND + 1, z, 'dark_oak_log[axis=y]');
    fill(5, GROUND + 1, z, 21, GROUND + 1, z, 'cobblestone_slab');
  }
  fill(cx, cy, zA - 1, cx, cy, zA, 'iron_block'); fill(cx, cy, zB, cx, cy, zB + 1, 'iron_block');
  // кабинки
  const colors = ['red', 'yellow', 'light_blue', 'orange', 'lime', 'white', 'red', 'cyan'];
  for (let k = 0; k < 8; k++) {
    if (k === 5) continue; // одна кабинка сорвалась
    const a = (k / 8) * Math.PI * 2 + Math.PI / 8 * 0;
    const px = Math.round(cx + R * Math.cos(a)), py = Math.round(cy + R * Math.sin(a));
    const c = colors[k];
    fill(px - 1, py - 4, 43, px + 1, py - 2, 45, `${c}_concrete`);
    fill(px, py - 3, 44, px, py - 3, 44, 'air'); fill(px - 1, py - 3, 44, px + 1, py - 3, 44, 'air');
    fill(px, py - 3, 43, px, py - 3, 43, 'glass'); fill(px, py - 3, 45, px, py - 3, 45, 'glass');
    set(px, py - 1, 44, 'chain'); set(px, py - 1, 43, 'chain'); set(px, py - 1, 45, 'chain');
    if (py - 4 <= GROUND) { fill(px - 1, py - 4, 43, px + 1, py - 4, 45, 'air'); }
  }
  // билетная будка
  walls(15, GROUND + 1, 39, 18, GROUND + 3, 41, 'spruce_planks'); fill(16, GROUND + 1, 41, 17, GROUND + 2, 41, 'air');
  fill(15, GROUND + 4, 39, 18, GROUND + 4, 41, 'spruce_slab');
  zone('ferris', 'Колесо обозрения', 'landmark', 3, 41, 23, 47);
  pois.push({ id: 'ferris', name: 'Колесо обозрения', x: 13.5, z: 44.5 });
}
ferrisWheel();

// ================================================================ ВОДОНАПОРНАЯ БАШНЯ
function waterTower() {
  const cx = 33, cz = 46;
  reserve(29, 42, 37, 50);
  for (const [x, z] of [[31, 44], [35, 44], [31, 48], [35, 48]]) fill(x, GROUND + 1, z, x, GROUND + 12, z, 'dark_oak_log[axis=y]');
  for (const y of [GROUND + 5, GROUND + 9]) {
    walls(31, y, 44, 35, y, 48, 'dark_oak_planks');
    if (y === GROUND + 9) for (let x = 31; x <= 35; x++) for (let z = 44; z <= 48; z++) if (cellHash(x, z, 41) < 0.3) set(x, y, z, 'air');
  }
  line(31, GROUND + 1, 44, 35, GROUND + 9, 44, 'dark_oak_planks'); line(35, GROUND + 1, 44, 31, GROUND + 9, 44, 'dark_oak_planks');
  for (let y = GROUND + 1; y <= GROUND + 12; y++) set(30, y, 44, 'ladder[facing=east]');
  const r = (x, z) => Math.hypot(x - cx, z - cz);
  for (let y = GROUND + 13; y <= GROUND + 18; y++) for (let x = cx - 4; x <= cx + 4; x++) for (let z = cz - 4; z <= cz + 4; z++) {
    const d = r(x, z);
    if (y === GROUND + 13 && d <= 3.6) set(x, y, z, 'dark_oak_planks');
    else if (y > GROUND + 13 && d <= 3.6 && d > 2.5) set(x, y, z, cellHash(x, z + y, 42) < 0.11 ? 'air' : mix([['weathered_cut_copper', 3], ['oxidized_cut_copper', 3], ['light_gray_concrete', 1]], 43)(x, y, z));
  }
  for (let x = cx - 4; x <= cx + 4; x++) for (let z = cz - 4; z <= cz + 4; z++) {
    const d = r(x, z);
    if (d <= 3.6) set(x, GROUND + 19, z, 'oxidized_cut_copper_slab');
    if (d <= 2.2) set(x, GROUND + 20, z, 'oxidized_cut_copper');
    if (d <= 0.9) set(x, GROUND + 21, z, 'oxidized_cut_copper_slab');
  }
  // пробоина на боку
  fill(cx - 3, GROUND + 15, cz + 2, cx - 1, GROUND + 17, cz + 4, 'air');
  zone('tower', 'Водонапорная башня', 'landmark', 30, 43, 36, 49);
  pois.push({ id: 'tower', name: 'Водонапорная башня', x: 33.5, z: 46.5 });
}
waterTower();

// ================================================================ ЖИЛЫЕ ДОМА И ЛАВКИ (руины)
function ruinedHouse(id, name, x1, z1, x2, z2, doorX, material, side = 'south') {
  reserve(x1 - 1, z1 - 1, x2 + 1, z2 + 1);
  fill(x1, GROUND, z1, x2, GROUND, z2, WOODFLOOR);
  for (let x = x1; x <= x2; x++) for (let z = z1; z <= z2; z++) {
    const wall = x === x1 || x === x2 || z === z1 || z === z2;
    if (!wall) continue;
    const corner = (x === x1 || x === x2) && (z === z1 || z === z2);
    const h = corner ? ri(3, 4) : ri(1, 4);
    for (let y = 1; y <= h; y++) set(x, GROUND + y, z, material(x, GROUND + y, z));
  }
  // окна и дверь
  const doorZ = side === 'south' ? z2 : z1;
  fill(doorX, GROUND + 1, doorZ, doorX + 1, GROUND + 3, doorZ, 'air');
  set(doorX - 1, GROUND + 4, doorZ, 'dark_oak_log[axis=x]'); set(doorX + 2, GROUND + 4, doorZ, 'dark_oak_log[axis=x]');
  // остатки крыши
  const ridge = Math.floor((x1 + x2) / 2);
  for (let z = z1; z <= z2; z++) {
    if (cellHash(ridge, z, 51) < 0.55) { set(x1, GROUND + 5, z, 'dark_oak_stairs[facing=east]'); set(x1 + 1, GROUND + 6, z, 'dark_oak_stairs[facing=east]'); }
    if (cellHash(ridge, z, 52) < 0.3) { set(x2, GROUND + 5, z, 'dark_oak_stairs[facing=west]'); }
  }
  for (let z = z1 + 1; z < z2; z += 2) if (cellHash(z, ridge, 53) < 0.7) fill(x1 + 1, GROUND + 5, z, x2 - 1, GROUND + 5, z, 'dark_oak_log[axis=x]');
  // интерьер
  const ix = x1 + 1, iz = z1 + 1;
  set(ix, GROUND + 1, iz, 'furnace[facing=south]'); set(ix + 1, GROUND + 1, iz, 'cauldron');
  set(x2 - 1, GROUND + 1, iz, 'bookshelf'); set(x2 - 1, GROUND + 2, iz, 'bookshelf');
  set(ix, GROUND + 1, z2 - 1, 'crafting_table'); set(ix + 2, GROUND + 1, z1 + 3, 'dark_oak_slab');
  set(ix + 1, GROUND + 4, iz + 1, 'cobweb'); set(x2 - 1, GROUND + 3, z2 - 1, 'cobweb');
  zone(id, name, 'building', x1, z1, x2, z2);
}
const HOUSEMAT = mix([['oak_planks', 3], ['stripped_oak_log', 1], ['cobblestone', 2], ['mossy_cobblestone', 1], ['spruce_planks', 2]], 54);
ruinedHouse('houseA', 'Дом Орловых', 3, 19, 10, 25, 6, HOUSEMAT, 'south');
ruinedHouse('houseB', 'Дом у колеса', 3, 32, 10, 39, 6, HOUSEMAT, 'north');
const SHOPMAT = mix([['bricks', 4], ['terracotta', 2], ['stone_bricks', 2], ['cracked_stone_bricks', 1]], 55);
ruinedHouse('shopA', 'Бакалея', 34, 20, 39, 25, 36, SHOPMAT, 'south');
ruinedHouse('shopB', 'Аптека', 45, 20, 51, 25, 47, SHOPMAT, 'south');
// вывески лавок
fill(35, GROUND + 4, 25, 38, GROUND + 4, 25, 'spruce_planks'); fill(46, GROUND + 4, 25, 49, GROUND + 4, 25, 'white_concrete');
set(47, GROUND + 4, 25, 'green_concrete'); set(48, GROUND + 4, 25, 'green_concrete');

// ================================================================ АВТОБУС
function bus() {
  const x1 = 22, x2 = 24, z1 = 35, z2 = 42;
  reserve(x1 - 1, z1 - 1, x2 + 1, z2 + 1);
  walls(x1, GROUND + 1, z1, x2, GROUND + 3, z2, mix([['yellow_concrete', 5], ['orange_terracotta', 2], ['brown_terracotta', 1]], 60));
  fill(x1, GROUND + 4, z1, x2, GROUND + 4, z2, mix([['yellow_concrete', 4], ['orange_terracotta', 2]], 61));
  fill(x1 + 1, GROUND, z1 + 1, x2 - 1, GROUND, z2 - 1, 'spruce_planks');
  for (let z = z1 + 1; z < z2; z++) for (const x of [x1, x2]) if (cellHash(x, z, 62) < 0.6) set(x, GROUND + 2, z, 'glass_pane');
  fill(x1, GROUND + 1, z1 + 1, x1, GROUND + 3, z1 + 1, 'air'); // входная дверь
  fill(x1, GROUND + 1, 38, x1, GROUND + 2, 39, 'air');
  fill(x1, GROUND + 2, z1, x2, GROUND + 3, z1, 'tinted_glass');
  for (let z = z1 + 2; z < z2; z += 2) { set(x1 + 1, GROUND + 1, z, 'spruce_stairs[facing=south]'); set(x2 - 1, GROUND + 1, z, 'spruce_stairs[facing=south]'); }
  set(x1 + 1, GROUND + 3, z1 + 3, 'cobweb');
  fill(x1 + 1, GROUND + 3, z2 - 2, x2 - 1, GROUND + 3, z2 - 1, 'air'); // дыра в крыше
  fill(x1 - 1, GROUND + 1, z1 + 1, x1 - 1, GROUND + 1, z1 + 2, 'black_concrete'); fill(x2 + 1, GROUND + 1, z1 + 1, x2 + 1, GROUND + 1, z1 + 2, 'black_concrete');
  fill(x1 - 1, GROUND + 1, z2 - 2, x1 - 1, GROUND + 1, z2 - 1, 'black_concrete'); fill(x2 + 1, GROUND + 1, z2 - 2, x2 + 1, GROUND + 1, z2 - 1, 'black_concrete');
  zone('bus', 'Разбитый автобус', 'landmark', x1, z1, x2, z2);
}
bus();

// ================================================================ ВХОД: арка и остановка (спавн)
function gate() {
  reserve(23, 49, 35, 55);
  for (const x of [24, 25, 30, 31]) for (let z of [53]) fill(x, GROUND + 1, z, x, GROUND + 6, z, STONEWALL);
  fill(24, GROUND + 7, 53, 31, GROUND + 7, 53, 'stone_bricks');
  for (let x = 24; x <= 31; x++) if (cellHash(x, 7, 70) < 0.35 && x > 26) set(x, GROUND + 7, 53, 'air');
  set(28, GROUND + 8, 53, 'stone_brick_slab'); set(25, GROUND + 8, 53, 'stone_brick_slab');
  // остановка
  for (const [x, z] of [[32, 49], [35, 49], [32, 52], [35, 52]]) fill(x, GROUND + 1, z, x, GROUND + 3, z, 'spruce_fence');
  fill(32, GROUND + 4, 49, 35, GROUND + 4, 52, 'spruce_slab');
  for (let x = 32; x <= 35; x++) for (let z = 49; z <= 52; z++) if (cellHash(x, z, 71) < 0.25) set(x, GROUND + 4, z, 'air');
  fill(33, GROUND + 1, 52, 34, GROUND + 1, 52, 'spruce_stairs[facing=north]');
  fill(33, GROUND + 2, 53, 34, GROUND + 3, 53, 'iron_bars');
  // указатель «автобус»
  fill(31, GROUND + 1, 51, 31, GROUND + 4, 51, 'iron_bars'); set(31, GROUND + 5, 51, 'blue_concrete');
  // спавн: невидимый свет
  set(27, GROUND + 5, 49, 'light[level=11]'); set(28, GROUND + 5, 49, 'light[level=11]');
  zone('gate', 'Въезд и остановка (спавн)', 'spawn', 23, 49, 35, 55);
  pois.push({ id: 'spawn', name: 'Появление игрока', x: 27.5, z: 49.5, kind: 'spawn' });
}
gate();

// ================================================================ МЁРТВЫЕ ДЕРЕВЬЯ
function deadTree(x, z, h) {
  reserved[x][z] = 1;
  for (let y = 1; y <= h; y++) set(x, GROUND + y, z, 'dark_oak_log[axis=y]');
  const dirs = [[1, 0, 'x'], [-1, 0, 'x'], [0, 1, 'z'], [0, -1, 'z']];
  for (let i = 0; i < 4; i++) {
    const [dx, dz, ax] = dirs[i];
    const by = GROUND + h - ri(1, 3);
    const len = ri(1, 3);
    for (let k = 1; k <= len; k++) set(x + dx * k, by, z + dz * k, `dark_oak_log[axis=${ax}]`);
    set(x + dx * len, by + 1, z + dz * len, 'dark_oak_log[axis=y]');
    if (cellHash(x + i, z, 80) < 0.4) set(x + dx * len, by + 2, z + dz * len, 'dark_oak_fence');
    if (cellHash(x, z + i, 81) < 0.3) set(x + dx, by - 1, z + dz, 'cobweb');
  }
  set(x, GROUND + h + 1, z, 'dark_oak_fence'); set(x, GROUND + h + 2, z, 'dark_oak_fence');
}
[[22, 12, 8], [32, 13, 7], [17, 22, 6], [15, 33, 7], [5, 50, 6], [18, 51, 8], [52, 29, 6], [53, 12, 5], [31, 31, 0]].forEach(([x, z, h]) => { if (h && !reserved[x][z]) deadTree(x, z, h); });

// ================================================================ ПЕРИМЕТР (развалины ограды + невидимый барьер)
for (let x = 0; x < W; x++) for (let z = 0; z < D; z++) {
  if (!(x === 0 || z === 0 || x === W - 1 || z === D - 1)) continue;
  const w = cellHash(x, z, 90);
  set(x, GROUND + 1, z, w < 0.7 ? mix([['mossy_stone_brick_wall', 2], ['cobblestone_wall', 2], ['stone_brick_wall', 1]], 91)(x, 0, z) : 'barrier');
  if (w < 0.2) set(x, GROUND + 2, z, 'cobblestone_wall');
  for (let y = GROUND + 2; y <= GROUND + 24; y++) if (isAir(x, y, z)) set(x, y, z, 'barrier');
  reserved[x][z] = 1;
}

// ================================================================ ДЕКОР НА ЗЕМЛЕ
for (let x = 1; x < W - 1; x++) for (let z = 1; z < D - 1; z++) {
  if (!isAir(x, GROUND + 1, z)) continue;
  const r = cellHash(x, z, 100);
  if (reserved[x][z]) {
    // дорога/площадь: редкий мусор
    if (r < 0.025 && !(x >= 26 && x <= 29 && z >= 46 && z <= 53)) set(x, GROUND + 1, z, 'cobblestone_slab');
    else if (r > 0.985) set(x, GROUND + 1, z, 'moss_carpet');
    continue;
  }
  if (r < 0.07) { set(x, GROUND + 1, z, 'dead_bush'); }
  else if (r < 0.14) set(x, GROUND + 1, z, 'short_grass');
  else if (r < 0.17) set(x, GROUND + 1, z, 'fern');
  else if (r < 0.2) set(x, GROUND + 1, z, 'moss_carpet');
  else if (r < 0.215) set(x, GROUND + 1, z, 'mossy_cobblestone');
  else if (r < 0.222) { set(x, GROUND + 1, z, 'cobblestone'); set(x, GROUND + 2, z, 'cobblestone_wall'); }
  else if (r < 0.228) set(x, GROUND + 1, z, 'cobblestone_slab');
}
// валуны
for (const [x, z] of [[20, 24], [49, 33], [8, 46], [46, 53], [51, 40], [11, 12]]) if (!reserved[x][z]) {
  fill(x, GROUND + 1, z, x + 1, GROUND + 1, z + 1, 'mossy_cobblestone'); set(x, GROUND + 2, z, 'mossy_cobblestone'); reserve(x, z, x + 1, z + 1);
}
// перевёрнутая тележка / костровище у площади
set(31, GROUND + 1, 35, 'campfire[lit=false]'); set(30, GROUND + 1, 35, 'spruce_log[axis=x]'); set(32, GROUND + 1, 35, 'spruce_log[axis=x]');

// ================================================================ ВАЛИДАЦИЯ (достижимость кафедр)
const meta = {
  id: 'abandoned_world', title: 'Заброшенный мир', titleEn: 'Abandoned World', version: 1, seed: SEED,
  size: [W, D], groundY: GROUND, bounds: { minY: Y0, maxY: Y1 },
  spawn: { x: 27, y: 65, z: 49, yaw: 180 },
  lecterns: [
    { x: 11, y: 65, z: 5, name: 'Класс' },
    { x: 42, y: 66, z: 4, name: 'Алтарь' },
    { x: 50, y: 65, z: 50, name: 'Магазин' },
  ],
  zones, pois,
};
// кафедры: проверить блоки, спавн: расчистить
for (const l of meta.lecterns) if (!nameAt(l.x, l.y, l.z).startsWith('minecraft:lectern')) throw new Error(`нет кафедры в ${l.x},${l.y},${l.z}: ${nameAt(l.x, l.y, l.z)}`);
fill(meta.spawn.x - 1, 65, meta.spawn.z - 1, meta.spawn.x + 1, 67, meta.spawn.z + 1, 'air');

const PASS = /^minecraft:(air|light|short_grass|dead_bush|fern|moss_carpet|cobweb|chain|ladder|candle|campfire|barrier_x|.*_carpet|.*_pressure_plate)/;
const passable = (x, y, z) => !inb(x, y, z) ? true : PASS.test(nameAt(x, y, z)) && !nameAt(x, y, z).includes('barrier');
const solidAt = (x, y, z) => inb(x, y, z) && !PASS.test(nameAt(x, y, z));
function reach() {
  const sx = meta.spawn.x, sz = meta.spawn.z, sy = meta.spawn.y;
  const seen = new Set(); const q = [[sx, sy, sz]]; seen.add(`${sx},${sy},${sz}`);
  const stand = (x, y, z) => passable(x, y, z) && passable(x, y + 1, z) && solidAt(x, y - 1, z);
  while (q.length) {
    const [x, y, z] = q.shift();
    for (const [dx, dz] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
      const nx = x + dx, nz = z + dz;
      if (nx < 1 || nz < 1 || nx > W - 2 || nz > D - 2) continue;
      for (const dy of [0, 1, -1, -2]) {
        const ny = y + dy;
        if (dy === 1 && !passable(x, y + 2, z)) continue; // прыжок: нужна голова свободной
        if (stand(nx, ny, nz) && (dy >= 0 || (passable(nx, y, nz) && passable(nx, y + 1, nz)))) {
          const k = `${nx},${ny},${nz}`;
          if (!seen.has(k)) { seen.add(k); q.push([nx, ny, nz]); }
          break;
        }
      }
    }
  }
  return seen;
}
const seen = reach();
for (const l of meta.lecterns) {
  let ok = false;
  for (const k of seen) { const [x, y, z] = k.split(',').map(Number); if ((x - l.x) ** 2 + (y - l.y) ** 2 + (z - l.z) ** 2 < 9) { ok = true; break; } }
  if (!ok) throw new Error(`кафедра «${l.name}» недостижима от спавна`);
  console.log(`✓ кафедра «${l.name}» достижима`);
}
console.log('достижимых клеток:', seen.size);

// ================================================================ УПАКОВКА (RLE по X, затем слияние по Z и Y)
let runs = [];
for (let y = Y0; y <= Y1; y++) for (let z = 0; z < D; z++) {
  let x = 0;
  while (x < W) {
    const b = grid[idx(x, y, z)];
    if (b === 0) { x++; continue; }
    let e = x; while (e + 1 < W && grid[idx(e + 1, y, z)] === b) e++;
    runs.push([b, x, y, z, e, y, z]); x = e + 1;
  }
}
function mergeAxis(list, axis) { // axis: 3 = z, 2 = y
  const key = (r) => r.slice(0, 2).concat(r.slice(4, 5)).join() + (axis === 3 ? '|y' + r[2] : '|z' + r[3]);
  const byKey = new Map();
  for (const r of list) { const k = axis === 3 ? [r[0], r[1], r[4], r[2]].join() : [r[0], r[1], r[4], r[3], r[6]].join(); (byKey.get(k) || byKey.set(k, []).get(k)).push(r); }
  const out = [];
  for (const arr of byKey.values()) {
    arr.sort((a, b) => a[axis] - b[axis]);
    let cur = arr[0].slice();
    for (let i = 1; i < arr.length; i++) {
      const r = arr[i];
      if (axis === 3 && r[3] === cur[6] + 1) cur[6] = r[6];
      else if (axis === 2 && r[2] === cur[5] + 1) cur[5] = r[5];
      else { out.push(cur); cur = r.slice(); }
    }
    out.push(cur);
  }
  return out;
}
runs = mergeAxis(runs, 3);
runs = mergeAxis(runs, 2);
runs.sort((a, b) => a[2] - b[2] || a[3] - b[3] || a[1] - b[1]);

// проверка: распаковать и сравнить
const check = new Uint16Array(grid.length);
for (const [b, x1, y1, z1, x2, y2, z2] of runs) for (let y = y1; y <= y2; y++) for (let z = z1; z <= z2; z++) for (let x = x1; x <= x2; x++) check[idx(x, y, z)] = b;
for (let i = 0; i < grid.length; i++) if (check[i] !== grid[i]) throw new Error('упаковка не совпала с картой');

const out = {
  format: 1,
  meta,
  // область, которую игра очищает перед постройкой (локальные координаты)
  clear: [0, Y0, 0, W - 1, Y1, D - 1],
  palette,
  fills: runs,
};
const here = path.dirname(fileURLToPath(import.meta.url));
const dest = process.argv[2] ?? path.join(here, '..', '..', 'forge-mod', 'src', 'main', 'resources', 'dfcraft_maps', 'abandoned_world_v1.json');
fs.mkdirSync(path.dirname(dest), { recursive: true });
fs.writeFileSync(dest, JSON.stringify(out));
let solid = 0; for (const v of grid) if (v) solid++;
console.log(`блоков: ${solid}, заливок: ${runs.length}, палитра: ${palette.length}, файл: ${(fs.statSync(dest).size / 1024).toFixed(0)} КБ`);

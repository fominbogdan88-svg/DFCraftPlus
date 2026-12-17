// Генератор пиксель-арт текстур Сандевистана для DFCraftPlus.
// Запуск: node scripts/gen-textures.mjs
// Результат кладётся в src/kit/files/forge-mod/src/main/resources/assets/dfcraft/textures/**
import fs from "node:fs";
import path from "node:path";
import zlib from "node:zlib";

const OUT = "forge-mod/src/main/resources/assets/dfcraft/textures"; // запуск из корня репозитория: node kit/gen-textures.mjs

/* ---------- PNG encoder ---------- */
const crcTable = new Uint32Array(256).map((_, n) => {
  let c = n;
  for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  return c >>> 0;
});
const crc32 = (buf) => {
  let c = 0xffffffff;
  for (const b of buf) c = crcTable[(c ^ b) & 0xff] ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
};
const chunk = (type, data) => {
  const len = Buffer.alloc(4);
  len.writeUInt32BE(data.length);
  const td = Buffer.concat([Buffer.from(type), data]);
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(td));
  return Buffer.concat([len, td, crc]);
};
const encodePng = (w, h, rgba) => {
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let y = 0; y < h; y++) {
    raw[y * (w * 4 + 1)] = 0;
    Buffer.from(rgba.buffer, y * w * 4, w * 4).copy(raw, y * (w * 4 + 1) + 1);
  }
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(w, 0);
  ihdr.writeUInt32BE(h, 4);
  ihdr[8] = 8;
  ihdr[9] = 6;
  return Buffer.concat([
    Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
    chunk("IHDR", ihdr),
    chunk("IDAT", zlib.deflateSync(raw, { level: 9 })),
    chunk("IEND", Buffer.alloc(0)),
  ]);
};

/* ---------- Image helper ---------- */
const hex = (s, a = 255) => {
  const v = s.replace("#", "");
  return [parseInt(v.slice(0, 2), 16), parseInt(v.slice(2, 4), 16), parseInt(v.slice(4, 6), 16), a];
};
class Img {
  constructor(w, h) {
    this.w = w;
    this.h = h;
    this.d = new Uint8ClampedArray(w * h * 4);
  }
  set(x, y, c) {
    x = Math.round(x);
    y = Math.round(y);
    if (x < 0 || y < 0 || x >= this.w || y >= this.h || !c) return;
    const c4 = typeof c === "string" ? hex(c) : c;
    const i = (y * this.w + x) * 4;
    this.d.set(c4, i);
  }
  rect(x, y, w, h, c) {
    for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) this.set(x + i, y + j, c);
  }
  line(x0, y0, x1, y1, c) {
    const dx = Math.abs(x1 - x0), dy = Math.abs(y1 - y0);
    const sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1;
    let err = dx - dy;
    for (;;) {
      this.set(x0, y0, c);
      if (x0 === x1 && y0 === y1) break;
      const e2 = 2 * err;
      if (e2 > -dy) { err -= dy; x0 += sx; }
      if (e2 < dx) { err += dx; y0 += sy; }
    }
  }
  grid(rows, pal, ox = 0, oy = 0) {
    rows.forEach((row, y) => {
      if (row.length !== this.w && ox === 0)
        throw new Error(`Строка ${y} имеет длину ${row.length}, нужно ${this.w}: "${row}"`);
      [...row].forEach((ch, x) => {
        if (ch === ".") return;
        if (!pal[ch]) throw new Error(`Нет цвета для символа "${ch}"`);
        this.set(x + ox, y + oy, pal[ch]);
      });
    });
  }
  save(rel) {
    const file = path.join(OUT, rel);
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, encodePng(this.w, this.h, this.d));
    console.log("✔", rel, `${this.w}x${this.h}`);
  }
}

/* ---------- Палитры ---------- */
const K = "#0b1418"; // обводка

/* ================= ПРЕДМЕТ (16x16) =================
   Отсылка к иконке из Cyberpunk 2077: костяной блок с красным ядром и кабелем. */
{
  const img = new Img(16, 16);
  const pal = {
    K: "#15151a", W: "#f1ede0", w: "#c9c3b1", s: "#8d8676", d: "#5d5849",
    R: "#ff3b30", r: "#a3171a", o: "#ff8a6b", M: "#5b6069", B: "#232328",
    G: "#7dff4f", g: "#2f8f2a", c: "#33ffee",
  };
  img.grid([
    "..........KKKK..",
    ".........KWWWwK.",
    "........KWWRRwsK",
    "........KWRoRRsK",
    "........KwRRrrsK",
    ".......KKwwRrwsK",
    "...KKK.KWWwwsssK",
    "..KWWwKKWKsssdK.",
    "..KWwsKwwsKKKK..",
    "...KKKKWwsKRrK..",
    "...KBBKKKKKRrK..",
    "..KBMMBK..KrK...",
    ".KBMGGMBK.......",
    ".KBMGcMBK.......",
    "..KBMMBBK.......",
    "...KKKKK........",
  ], pal);
  img.save("item/sandevistan.png");
}

/* ================= ЭФФЕКТ (18x18) ================= */
{
  const img = new Img(18, 18);
  const glow = "#33ffee";
  // аура
  [[1, 1], [2, 2], [16, 1], [15, 2], [1, 16], [2, 15], [16, 16], [15, 15]].forEach(([x, y]) => img.set(x, y, hex(glow, 150)));
  img.line(0, 8, 3, 8, hex(glow, 170));
  img.line(14, 9, 17, 9, hex(glow, 170));
  // шея
  img.rect(5, 0, 8, 2, "#8a8f99");
  img.rect(6, 1, 6, 1, "#c4c8d0");
  img.set(8, 1, "#7dff4f"); img.set(9, 1, "#7dff4f");
  // позвонки
  for (let i = 0; i < 4; i++) {
    const y = 2 + i * 4;
    img.rect(3, y + 1, 12, 2, "#3a3e46"); // крыло
    img.rect(2, y + 1, 2, 2, "#15171a"); img.rect(14, y + 1, 2, 2, "#15171a"); // болты
    img.set(2, y + 1, "#8b909a"); img.set(14, y + 1, "#8b909a");
    img.rect(6, y, 6, 3, "#23262c");
    img.rect(6, y, 6, 1, "#555b66");
    img.rect(6, y + 2, 6, 1, "#101113");
    img.rect(8, y + 1, 2, 1, "#7dff4f");
    if (i < 3) img.rect(8, y + 3, 2, 1, "#15171a");
  }
  img.rect(7, 17, 4, 1, "#23262c");
  img.save("mob_effect/sandevistan.png");
}

/* ================= ИКОНКИ СПОСОБНОСТЕЙ (16x16) ================= */
const gui = (name, fn) => {
  const img = new Img(16, 16);
  fn(img);
  img.save(`gui/sandevistan/${name}.png`);
};

// 1. Замедление времени — песочные часы
gui("time_dilation", (img) => {
  img.grid([
    "................",
    "..KKKKKKKKKKKK..",
    "..KWWWWWWWWWWK..",
    "..KKKKKKKKKKKK..",
    "...KcCCCCCCcK...",
    "....KcCCCCcK....",
    ".....KcCCcK.....",
    "......KCCK......",
    "......KWWK......",
    ".....KcggcK.....",
    "....KcgggGcK....",
    "...KcggGGGGcK...",
    "..KKcGGGGGGcKK..",
    "..KWWWWWWWWWWK..",
    "..KKKKKKKKKKKK..",
    "................",
  ], { K, W: "#d7fffb", C: "#33ffee", c: "#12a8b8", g: "#3fae2a", G: "#7dff4f" });
});

// 2. Послеобразы — силуэты
gui("afterimage", (img) => {
  const fig = [
    "..XX...",
    "..XX...",
    ".XXXX..",
    "XXXXXX.",
    "X.XXX.X",
    "..XXX..",
    "..XXXX.",
    ".XX..XX",
    ".X....X",
  ];
  const draw = (ox, oy, col) =>
    fig.forEach((r, y) => [...r].forEach((ch, x) => ch === "X" && img.set(x + ox, y + oy, col)));
  draw(0, 4, hex("#7dff4f", 120));
  draw(3, 4, hex("#33d6e0", 190));
  draw(6, 4, "#33ffee");
  // белое ядро на переднем силуэте
  img.rect(8, 4, 2, 2, "#e8fffd");
  img.rect(7, 6, 4, 1, "#e8fffd");
  // линии скорости
  img.line(0, 2, 4, 2, hex("#33ffee", 120));
  img.line(1, 13, 6, 13, hex("#33ffee", 120));
});

// 3. Нейроразгон — молния
gui("overclock", (img) => {
  img.grid([
    "................",
    "........KKKK....",
    ".......KWCCK....",
    "......KWCCK.....",
    ".....KWCCK......",
    "....KWCCCKKKK...",
    "...KWCCCCCCCK...",
    "...KKKKKCCCK....",
    ".......KCCK.....",
    "......KCCK......",
    ".....KCCK.......",
    "....KCcK........",
    "...KCcK.........",
    "...KcK..........",
    "....K...........",
    "................",
  ], { K, W: "#eafffd", C: "#33ffee", c: "#12a8b8" });
  img.set(12, 3, "#7dff4f"); img.set(13, 4, "#7dff4f"); img.set(2, 9, "#7dff4f"); img.set(3, 10, "#7dff4f");
});

// 4. Кинетический удар — клинок
gui("kinetic_strike", (img) => {
  // клинок по диагонали
  for (let i = 0; i < 10; i++) {
    const x = 4 + i, y = 11 - i;
    img.set(x, y - 1, K); img.set(x + 1, y, K);
    img.set(x, y, "#e8fffd");
    img.set(x + 1, y - 1, "#33ffee");
    img.set(x - 1, y, "#9fb7bd");
  }
  img.set(14, 1, "#e8fffd");
  // гарда и рукоять
  img.line(2, 9, 6, 13, "#ffb02e");
  img.line(1, 9, 5, 13, K); img.line(3, 9, 7, 13, K);
  img.line(1, 14, 3, 12, "#5a3d1e");
  img.set(0, 15, K);
  // искры и полосы скорости
  img.set(13, 5, "#7dff4f"); img.set(14, 6, "#7dff4f"); img.set(8, 2, "#7dff4f");
  img.line(0, 4, 3, 4, hex("#33ffee", 140));
  img.line(0, 6, 2, 6, hex("#33ffee", 100));
});

// 5. Жатва — череп и плюс (убийство продлевает активное время)
gui("kill_extend", (img) => {
  img.grid([
    "................",
    "....KKKKKKKK....",
    "...KWWWWWWWWK...",
    "..KWWWWWWWWWWK..",
    "..KWWWWWWWWWWK..",
    "..KWKKKWWKKKWK..",
    "..KWKKKWWKKKWK..",
    "..KsWKKWWKKWsK..",
    "...KsWWKKWWsK...",
    "....KWWWWWWK....",
    "....KWKWKWKK....",
    ".....KKKKKK.....",
    "................",
    "................",
    "................",
    "................",
  ], { K: "#17140f", W: "#f1ede0", s: "#9d9686" });
  // глаза с зелёным светом
  img.set(5, 6, "#7dff4f"); img.set(10, 6, "#7dff4f");
  // «+»
  img.rect(10, 11, 5, 1, K); img.rect(10, 15, 5, 1, K);
  img.rect(9, 12, 1, 3, K); img.rect(15, 12, 1, 3, K);
  img.rect(10, 12, 5, 3, "#0f3a22");
  img.rect(11, 13, 3, 1, "#7dff4f"); img.rect(12, 12, 1, 3, "#7dff4f");
});

// 6. Перегрузка — кровь из носа
gui("overload", (img) => {
  img.grid([
    "................",
    ".......KK.......",
    "......KRRK......",
    "......KRRK......",
    ".....KRRRRK.....",
    ".....KRWRRK.....",
    "....KRWRRRRK....",
    "....KRWRRRRK....",
    "...KRRRRRRRRK...",
    "...KRRRRRRrRK...",
    "...KRRRRRRrrK...",
    "...KRRRRRrrrK...",
    "....KRRRRrrK....",
    ".....KRRrrK.....",
    "......KKKK......",
    "................",
  ], { K: "#26060a", R: "#ff3b30", r: "#a3171a", W: "#ffd0c8" });
  // трещины киберпсихоза
  img.set(2, 3, "#33ffee"); img.set(1, 4, "#33ffee"); img.set(13, 2, "#33ffee"); img.set(14, 3, "#33ffee");
  img.set(14, 11, "#7dff4f"); img.set(13, 12, "#7dff4f");
});

/* ================= СПИНА (64x64) =================
   Модель в «удвоенных» единицах (ставится с scale 0.5) — 1 текстель = 1/32 блока.
   Расположение боксов (u,v) и размеры (w,h,d) должны совпадать с SandevistanBackModel.java:
     neck   8x3x2 @ (0,0)    segment 6x4x3 @ (0,6)   connector 3x1x2 @ (0,14)
     wing  12x2x2 @ (0,18)   bolt    2x2x1 @ (0,23)  ball      3x2x3 @ (0,27)       */
const C = {
  base: "#2b2e34", hi: "#555b66", lo: "#14161a", edge: "#6a707b", ridge: "#3b3f47",
  blk: "#0c0d0f", plate: "#8a8f99", plateHi: "#c4c8d0", plateLo: "#5c616b", bolt: "#4a4e57", boltHi: "#9aa0ab",
};
const back = new Img(64, 64);
const glow = new Img(64, 64);

function paintBox(img, u, v, w, h, d, col) {
  const face = (x, y, fw, fh, c, hiRow = true) => {
    img.rect(x, y, fw, fh, c.base);
    if (fh > 1 && hiRow) img.rect(x, y, fw, 1, c.hi);
    if (fh > 2) img.rect(x, y + fh - 1, fw, 1, c.lo);
  };
  img.rect(u + d, v, w, d, col.hi); // верх
  img.rect(u + d + w, v, w, d, col.lo); // низ
  face(u, v + d, d, h, col); // бок
  face(u + d, v + d, w, h, col); // перед
  face(u + d + w, v + d, d, h, col); // бок
  face(u + 2 * d + w, v + d, w, h, col); // зад (видна на спине)
}
const metal = { base: C.base, hi: C.hi, lo: C.lo };
const plate = { base: C.plate, hi: C.plateHi, lo: C.plateLo };
const bolt = { base: C.bolt, hi: C.boltHi, lo: C.lo };

paintBox(back, 0, 0, 8, 3, 2, plate); // шея
paintBox(back, 0, 6, 6, 4, 3, metal); // позвонок
paintBox(back, 0, 14, 3, 1, 2, { base: "#1b1d22", hi: "#2b2e34", lo: C.blk }); // соединитель
paintBox(back, 0, 18, 12, 2, 2, { base: "#34383f", hi: "#4a4f58", lo: C.lo }); // крылья
paintBox(back, 0, 23, 2, 2, 1, bolt); // болт
paintBox(back, 0, 27, 3, 2, 3, metal); // шар

// задняя грань шеи (12..19, 2..4)
back.rect(12, 2, 8, 3, C.plate);
back.rect(12, 2, 8, 1, C.plateHi);
back.rect(12, 4, 8, 1, C.plateLo);
back.rect(14, 3, 4, 1, C.blk);
back.rect(12, 3, 1, 1, C.plateLo); back.rect(19, 3, 1, 1, C.plateLo);
glow.set(15, 3, "#7dff4f"); glow.set(16, 3, "#7dff4f");

// задняя грань позвонка (12..17, 9..12)
back.grid([
  "eHHHHe",
  "dbrrbd",
  "dsSSsd",
  "kddddk",
], { e: C.edge, H: C.hi, d: "#1c1e23", b: C.base, r: C.ridge, s: "#16181b", S: C.blk, k: C.blk }, 12, 9);
glow.set(14, 11, "#7dff4f"); glow.set(15, 11, "#7dff4f");
glow.set(14, 10, hex("#7dff4f", 90)); glow.set(15, 10, hex("#7dff4f", 90));

// задняя грань соединителя (7..9, 16)
back.rect(7, 16, 3, 1, "#0f1013");

// задняя грань крыла (16..27, 20..21)
back.rect(16, 20, 12, 1, "#4a4f58");
back.rect(16, 21, 12, 1, "#1b1d22");
back.rect(19, 20, 6, 1, "#5a606b");

// задняя грань болта (4..5, 24..25)
back.rect(4, 24, 2, 2, C.bolt);
back.set(4, 24, "#b5bbc6");
back.set(5, 25, C.lo);

// задняя грань шара (9..11, 30..31)
back.rect(9, 30, 3, 2, "#23262c");
back.set(9, 30, C.hi); back.set(10, 30, C.hi); back.set(11, 30, C.hi);
glow.set(10, 31, "#7dff4f");

// боковые грани позвонка (x 0..2 и 9..11, y 9..12): тонкий свет сбоку
glow.set(1, 11, hex("#7dff4f", 140));
glow.set(10, 11, hex("#7dff4f", 140));

back.save("entity/sandevistan_back.png");
glow.save("entity/sandevistan_back_glow.png");

/* ================= ПРЕВЬЮ-ЛИСТ ДЛЯ ОТЛАДКИ ================= */
console.log("Готово.");

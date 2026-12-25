// Piksel çizimleri ve yazı tipini üretir: node tools/art.js
// Karakterler bu uygulamaya özgüdür: Alaz (çatıların kızıl kahramanı) ve Zümrüt Han (kara taştan kale beyi).
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const RES = path.join(__dirname, '../app/src/main/res');
const OUT = path.join(RES, 'drawable-nodpi'), FONT = path.join(RES, 'font');
fs.mkdirSync(OUT, { recursive: true }); fs.mkdirSync(FONT, { recursive: true });

// ---- tuval ve PNG ----
const rgb = h => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16));
class Img {
  constructor(w, h) { this.w = w; this.h = h; this.d = Buffer.alloc(w * h * 4); }
  px(x, y, c) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 4, [r, g, b] = rgb(c); this.d[i] = r; this.d[i + 1] = g; this.d[i + 2] = b; this.d[i + 3] = 255; }
  rect(x, y, w, h, c) { for (let j = y; j < y + h; j++) for (let i = x; i < x + w; i++) this.px(i, j, c); }
  draw(o, dx, dy, s = 1) { for (let y = 0; y < o.h * s; y++) for (let x = 0; x < o.w * s; x++) { const i = ((y / s | 0) * o.w + (x / s | 0)) * 4; if (o.d[i + 3] && x + dx >= 0 && x + dx < this.w && y + dy >= 0 && y + dy < this.h) o.d.copy(this.d, ((y + dy) * this.w + x + dx) * 4, i, i + 4); } }
  png() {
    const chunk = (t, b) => { const o = Buffer.alloc(b.length + 12); o.writeUInt32BE(b.length); o.write(t, 4, 'latin1'); b.copy(o, 8); o.writeUInt32BE(zlib.crc32(o.subarray(4, b.length + 8)) >>> 0, b.length + 8); return o; };
    const raw = Buffer.alloc((this.w * 4 + 1) * this.h);
    for (let y = 0; y < this.h; y++) this.d.copy(raw, y * (this.w * 4 + 1) + 1, y * this.w * 4, (y + 1) * this.w * 4);
    const h = Buffer.alloc(13); h.writeUInt32BE(this.w); h.writeUInt32BE(this.h, 4); h[8] = 8; h[9] = 6;
    return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', h), chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]);
  }
}
const save = (n, i) => fs.writeFileSync(path.join(OUT, n + '.png'), i.png());
let seed = 7; const rnd = n => (seed = (Math.imul(seed, 1103515245) + 12345) & 0x7fffffff, (seed >> 8) % n);

// ---- karakterler: sol yarı çizilir, sağ yarı aynalanır ----
const PAL = { k: '#120D1C', r: '#E0364A', R: '#9C1F38', d: '#2C2638', y: '#FFD257', Y: '#C08A2A', s: '#4F4966', S: '#7F789C', g: '#2FBF7A', G: '#A6F7C0' };
function sprite(half, w, extra = [], pal = PAL) {
  const n = half[0].length, im = new Img(w, half.length), ox = (w - n * 2) / 2;
  extra.forEach(([x, y, row]) => [...row].forEach((c, i) => c != '.' && im.px(x + i, y, pal[c])));
  half.forEach((r, y) => { if (r.length != n) throw Error(`satır ${y}: ${r.length} != ${n}`); [...r + [...r].reverse().join('')].forEach((c, x) => c != '.' && im.px(ox + x, y, pal[c])); });
  return im;
}
const HERO = [
  '....kkkkkk', '...kRrrrrr', '..kRrrrrry', '..krrrrrry', '.kRrrrrrry', '.krrrkkkkk', '.krrkddddd', '.krkyydddd', '.krkyYyydd', '.krkdyyyyy',
  '.kRrkddyyd', '..kRrkdddd', '...kRrkkkk', '....kkkkkk', '..kkdddddd', '.kRrkddddd', 'kRrrkrrrry', 'krrkrrrryy', 'krrkrryydd', 'kRrkyydddr', '.kddkddrrr',
  '.kddkYyyyy', '.kkkrrrrrr', '...krrrkkk', '...kRrrk..', '...krrrk..', '...kdddk..', '..kkkkkk..'];
const hero = sprite(HERO, 30, [ // rüzgârda iki uçlu uzun atkı
  [0, 11, '.kkkkkk'], [0, 12, 'kyyyyyyk'], [0, 13, '.kkYyyyyk'], [0, 14, 'kkkkyyyk'], [0, 15, 'kyyyYkk'], [0, 16, '.kkkk']]);
const BOSS = [
  '............k', '......k....kG', '.....kGk...kg', '..k..kgk..kGg', '.kGk.kggk.kgg', '.kggkkggkkkgg', '..kkkkkkkkkkk', '..kSsssssssss', '..kssssssssss', '..kskkkssssss',
  '..ksskGGkksss', '..ksssksGGkss', '..kdssssssssg', '...kdsskkkkkk', '...kddkgkgkgk', '....kddkkkkkk', '.kkkkkddddddd', 'kSSsskkkkkkkk', 'kSsgsskSsssgg', 'ksssgskssssgG',
  'kssskksssgsgG', 'kdskgkdssssgg', 'kdsskkddsssss', 'ksgssk.kddddd', 'kssssk.kssddd', 'kdddk.kSssskk', '.kkkk.kssssk.', '......kkkkkk.'];
const boss = sprite(BOSS, 26);
const off = { ...PAL, g: '#34473F', G: '#4C6358', s: '#3E394C', S: '#565066', d: '#2A2634' };
const down = new Img(26, 28); // devrilmiş: ocağı sönük, öne çökmüş
{ const f = sprite(BOSS.filter((_, i) => ![0, 1, 2, 3, 4, 5, 8, 16, 19, 20, 22, 23, 24].includes(i)), 26, [], off); down.draw(f, 0, 28 - f.h); }
const crowned = new Img(30, 28); crowned.draw(hero, 0, 0); // Han'ın tacını kazanmış Alaz
for (let y = 0; y < 3; y++) crowned.d.fill(0, y * 120, (y + 1) * 120);
crowned.draw(sprite(['.k....k', 'kyk..ky', 'kyykkyy', 'kyyyyyy', 'kYGYYrY', 'kkkkkkk'], 14), 8, 0); save('hero_crown', crowned);
save('hero', hero); save('boss', boss); save('boss_down', down);

save('ic_protein', sprite(['...kkk', '...kdd', '.kkkkk', '.kRrrr', '.kkkkk', '.kSSSS', '.kSSSS', '.kSyyy', '.kSyyy', '.kSyyy', '..kyyy', '..kyyy', '..kYYY', '..kkkk'], 12));
save('ic_kreatin', sprite(['.kkkkk', '.kdddd', '.kdddd', 'kkkkkk', 'kSSSSS', 'kSSSSS', 'kggggg', 'kgGGgg', 'kgGGgg', 'kggggg', 'kSSSSS', 'kSSSSS', 'ksssss', 'kkkkkk'], 12));

// ---- alevler: 5 kademe, 2 kare ----
const FLAME = [[
  '......a.....', '.....aa.....', '.....aaa....', '....aaaa....', '.a..aaaaa...', '.aa.aaaaa.a.', '.aaaaabaaaa.', 'aaaaabbaaaaa', 'aaaabbbaaaaa', 'aaaabbbbaaaa', 'aaabbccbbaaa', '.aabbcccbaa.', '.aaabcccbaa.', '..aaabbbaa..', '....aaaa....'], [
  '............', '......a.....', '....aaa.....', '....aaa...a.', '...aaaa..aa.', '...aaaaa.aa.', '.a.aabaaaaa.', '.aaaabbaaaaa', 'aaaabbbaaaaa', 'aaabbbbaaaaa', 'aaabbccbbaaa', '.aabcccbbaa.', '.aabbcccbaa.', '..aaabbbaa..', '....aaaa....']];
[['#4D4466', '#3A3350', '#2C2640'], ['#2E9E68', '#6FD79B', '#D4FBE0'], ['#34D17A', '#9BF5B8', '#F0FFF4'], ['#A4E63C', '#DDFB8A', '#FBFFE6'], ['#3CE8D0', '#A8FFF0', '#FFFFFF']]
  .forEach((c, l) => FLAME.forEach((f, k) => { const i = new Img(12, 15); f.forEach((r, y) => [...r].forEach((q, x) => q != '.' && i.px(x, y, c['abc'.indexOf(q)]))); save(`flame${l}_${k}`, i); }));

// ---- arka planlar ----
function sky(im, cols, stops, H = im.h) { // renk bantları, geçişte dama deseni
  for (let y = 0; y < H; y++) { let b = 0; while (b < stops.length && y >= stops[b] * H) b++; const near = b < stops.length && stops[b] * H - y < 3; for (let x = 0; x < im.w; x++) im.px(x, y, cols[near && (x + y) % 2 ? b + 1 : b]); }
}
function stars(im, n, H, c) { for (let i = 0; i < n; i++) im.px(rnd(im.w), rnd(H), c[rnd(c.length)]); }
function moon(im, cx, cy, r, c, s) { for (let y = -r; y <= r; y++) for (let x = -r; x <= r; x++) if (x * x + y * y <= r * r + r * .6) im.px(cx + x, cy + y, (x + 2) ** 2 + (y - 1) ** 2 <= r * r * .55 || x < 1 ? c : s); }
function city(im, x0, x1, base, lo, hi, body, edge, win, dens) {
  for (let x = x0; x < x1;) {
    const w = 9 + rnd(9), h = lo + rnd(hi - lo), y = base - h; im.rect(x, y, Math.min(w, x1 - x), im.h - y, body); im.rect(x, y, Math.min(w, x1 - x), 1, edge);
    if (rnd(3) == 0) { im.rect(x + 3, y - 5, 5, 4, body); im.rect(x + 4, y - 6, 3, 1, edge); im.px(x + 3, y - 1, body); im.px(x + 7, y - 1, body); } else if (rnd(2)) im.rect(x + 2, y - 5, 1, 5, body);
    for (let j = y + 3; j < im.h - 2; j += 4) for (let i = x + 2; i < Math.min(x + w, x1) - 2; i += 3) if (rnd(100) < dens) im.rect(i, j, 1, 2, win[rnd(win.length)]);
    x += w + rnd(2);
  }
}
function tower(im, x, y, w, body, edge, win) { // mazgallı kale kulesi
  im.rect(x, y, w, im.h - y, body); im.rect(x - 1, y, w + 2, 3, body); im.rect(x - 1, y, w + 2, 1, edge);
  for (let i = x - 1; i < x + w + 1; i += 4) { im.rect(i, y - 3, 2, 3, body); im.rect(i, y - 3, 2, 1, edge); }
  for (let j = y + 7; j < im.h - 4; j += 13) { const c = x + (w >> 1); im.rect(c - 1, j + 1, 3, 4, win); im.px(c, j, win); }
  for (let k = 0; k < w * (im.h - y) / 60; k++) im.rect(x + rnd(w - 2), y + 5 + rnd(Math.max(1, im.h - y - 6)), 2, 1, edge);
}
{ const i = new Img(144, 320); sky(i, ['#161129', '#1C1536', '#261B45', '#352350', '#4A2C5A'], [.3, .45, .58, .68]); stars(i, 70, 190, ['#6A5C96', '#8E80B8', '#4A3E72']); moon(i, 112, 62, 10, '#43376B', '#372C5A');
  city(i, 0, 144, 262, 30, 70, '#251B42', '#342757', ['#3C2F60'], 40); city(i, 0, 144, 290, 10, 50, '#130E22', '#2A2046', ['#8A5A35', '#2B6A6C', '#5A4434'], 35); save('bg_city', i); }
{ const i = new Img(144, 320); sky(i, ['#0C1613', '#0F1F1A', '#142C24', '#1A3D30', '#23533E'], [.3, .45, .58, .7]); stars(i, 60, 280, ['#2F7A55', '#46B07A', '#1F4A38']);
  for (const [x, y, w] of [[6, 200, 16], [40, 178, 20], [86, 192, 16], [118, 168, 18]]) tower(i, x, y, w, '#15241F', '#24382F', '#2F8F5E'); i.rect(0, 244, 144, 76, '#15241F');
  for (const [x, y, w] of [[-4, 246, 24], [60, 236, 26], [124, 250, 24]]) tower(i, x, y, w, '#08100D', '#18281F', '#34D17A'); i.rect(0, 284, 144, 36, '#08100D'); for (let x = 0; x < 144; x += 5) i.rect(x, 281, 3, 3, '#08100D'); save('bg_castle', i); }
function duel(dim) { // solda şehir, sağda kale
  const i = new Img(132, 62), P = dim ? ['#1A1430', '#211839', '#2B1D44', '#38234C'] : ['#2A1B52', '#532A6B', '#9A3F68', '#E8784C', '#FFBE62'];
  sky(i, P, dim ? [.3, .5, .72] : [.22, .42, .62, .8]); stars(i, 16, 22, dim ? ['#4A3E72'] : ['#FFF3D0', '#C9A8E0']); if (!dim) moon(i, 62, 14, 7, '#FFF1CF', '#F2CF9A');
  const far = dim ? '#1E1636' : '#6B2F62', near = dim ? '#161029' : '#2B1A44';
  city(i, 0, 74, 54, 8, 26, far, dim ? '#271D44' : '#8A3F6C', [dim ? '#2B2048' : '#C9643F'], 25);
  for (const [x, y, w] of [[78, 26, 10], [118, 20, 12]]) tower(i, x, y, w, far, dim ? '#2A1D40' : '#8A3F5C', dim ? '#285544' : '#5BEB9A');
  city(i, 0, 66, 58, 2, 12, near, dim ? '#241A3E' : '#49306B', dim ? ['#3A2C50'] : ['#FFD866', '#35C2B0'], 45);
  i.rect(72, 46, 60, 16, dim ? '#14161F' : '#1D2A2C'); for (let x = 72; x < 132; x += 6) i.rect(x, 43, 3, 3, dim ? '#14161F' : '#1D2A2C');
  if (!dim) { i.rect(0, 54, 66, 8, '#1C1232'); i.rect(0, 54, 66, 1, '#5A3F86'); i.rect(72, 54, 60, 8, '#101A1A'); i.rect(72, 54, 60, 1, '#2F7A5A'); for (let x = 76; x < 130; x += 9) i.rect(x, 58, 5, 1, '#34D17A'); i.rect(66, 58, 6, 4, '#2FBF7A'); i.rect(66, 58, 6, 1, '#A6F7C0'); }
  return i;
}
save('duel', duel(false)); save('widget_sky', duel(true));

// ---- simge: Alaz'ın başı ----
{ const h = new Img(20, 14); for (let y = 0; y < 14; y++) for (let x = 0; x < 20; x++) { const s = (y * 30 + x + 5) * 4; if (y < 11 || x >= y - 9) hero.d.copy(h.d, (y * 20 + x) * 4, s, s + 4); } const i = new Img(432, 432); i.draw(h, 106, 139, 11); save('ic_launcher_foreground', i); save('ic_hero', h);
  const b = new Img(26, 16); boss.d.copy(b.d, 0, 0, 26 * 16 * 4); save('ic_boss', b); }

// ---- yazı tipi: satır başına 5 bit, 7 satır + 2 satır kuyruk ----
const G = {}; const def = s => s.trim().split(/\s+/).forEach(t => { const [c, h] = [[...t][0], [...t].slice(1).join('')]; G[c] = h.match(/../g).map(v => parseInt(v, 16)); });
def(`A0E11111F111111 B1E11111E11111E C0E11101010110E D1E11111111111E E1F10101E10101F F1F10101E101010 G0E11101711110E H1111111F111111 I07020202020207 J0701010101110E K11121418141211 L1010101010101F M111B1515111111 N11191915131311 O0E11111111110E P1E11111E101010 Q0E11111115120D R1E11111E141211 S0F10100E01011E T1F040404040404 U1111111111110E V11111111110A04 W11111115151B11 X11110A040A1111 Y1111110A040404 Z1F01020408101F
a00000E010F110F b10101E1111111E c00000E1110110E d01010F1111110F e00000E111F100E f03040E04040404 g00000F1111110F010E h10101E11111111 i01000101010101 ı00000101010101 j010001010101010102 k10101214181412 l02020202020201 m00001A15151515 n00001E11111111 o00000E1111110E p00001E1111111E1010 q00000F1111110F0101 r00001618101010 s00000F100E011E t04040E04040403 u0000111111110F v00001111110A04 w0000111115150A x0000110A040A11 y0000111111110F010E z00001F0204081F
00E11131519110E 1040C040404040E 20E11010204081F 31F02040201110E 402060A121F0202 51F101E0101110E 60608101E11110E 71F010204040404 80E11110E11110E 90E11110F01020C
.00000000000001 ,0000000000010102 :00000100000100 !01010101010001 ?0E110102040004 %18190204081303 /01010204081010 +000004041F0404 -0000001F000000 −0000001F000000 –0000001F000000 —0000001F000000 ×0000110A040A11 ·00000001000000 (01020202020201 )02010101010102 '01010000000000 "05050000000000 ▲0004040E0E1F1F ▼1F1F0E0E040400 →0004021F020400 ✓00010112140800 ✕0000110A040A11 …00000000000015`);
const at = {}; Object.keys(G).forEach(c => at[c] = { r: G[c], top: 0 });
const acc = (n, b, up, dn = []) => at[n] = { r: [...up, ...G[b], ...dn], top: up.length }; // up: üst işaret satırları
acc('Ö', 'O', [10, 0]); acc('Ü', 'U', [10, 0]); acc('İ', 'I', [2, 0]); acc('Ğ', 'G', [17, 14, 0]); acc('Ç', 'C', [], [4, 8]); acc('Ş', 'S', [], [4, 8]); acc('ç', 'c', [], [4, 8]); acc('ş', 's', [], [4, 8]);
const low = (n, b, a) => { const r = [...G[b]]; at[n] = a.length > 1 ? { r: [a[0], a[1], ...r.slice(1)], top: 1 } : { r: [a[0], ...r.slice(1)], top: 0 }; }; low('ö', 'o', [10]); low('ü', 'u', [10]); low('ğ', 'g', [17, 14]);
const U = 100;
function outline(rows, top) { // dolu piksellerin dış hatlarını tek parça çokgenlere çevirir
  const used = rows.reduce((a, b) => a | b, 0), hi = 31 - Math.clz32(used), lo = 31 - Math.clz32(used & -used), W = hi - lo + 1, on = (x, y) => y >= 0 && y < rows.length && x >= 0 && x < W && rows[y] >> (hi - x) & 1;
  const E = new Map(), add = (a, b) => { const k = a.join(); E.has(k) ? E.get(k).push(b) : E.set(k, [b]); };
  rows.forEach((_, y) => { for (let x = 0; x < W; x++) if (on(x, y)) { if (!on(x, y - 1)) add([x, y], [x + 1, y]); if (!on(x + 1, y)) add([x + 1, y], [x + 1, y + 1]); if (!on(x, y + 1)) add([x + 1, y + 1], [x, y + 1]); if (!on(x - 1, y)) add([x, y + 1], [x, y]); } });
  const cs = []; for (const [k] of E) while (E.get(k).length) { const s = k.split(',').map(Number), c = [s]; let p = s, d = null; do { const o = E.get(p.join()); let j = 0; if (d && o.length > 1) j = o.findIndex(q => d[0] * (q[1] - p[1]) - d[1] * (q[0] - p[0]) > 0); const q = o.splice(Math.max(j, 0), 1)[0]; d = [q[0] - p[0], q[1] - p[1]]; p = q; c.push(p); } while (p.join() != s.join()); c.pop();
    cs.push(c.filter((q, i) => { const a = c.at(i - 1), b = c[(i + 1) % c.length]; return (a[0] - q[0]) * (b[1] - q[1]) != (a[1] - q[1]) * (b[0] - q[0]); }).map(([x, y]) => [x * U + U / 2, (7 + top - y) * U])); }
  return { cs, w: W };
}
const u16 = (...v) => { const b = Buffer.alloc(v.length * 2); v.forEach((x, i) => b.writeUInt16BE(x & 0xffff, i * 2)); return b; }, u32 = v => { const b = Buffer.alloc(4); b.writeUInt32BE(v >>> 0); return b; };
const chars = Object.keys(at).sort((a, b) => a.codePointAt() - b.codePointAt()); const glyphs = [{ cs: [], adv: 400 }, { cs: [], adv: 400 }, ...chars.map(c => { const o = outline(at[c].r, at[c].top); const digit = /\d/.test(c); return { cs: digit && o.w < 5 ? o.cs.map(q => q.map(([x, y]) => [x + U, y])) : o.cs, adv: ((digit ? 5 : o.w) + 1) * U }; })];
const boxes = glyphs.map(g => { const p = g.cs.flat(); return p.length ? [Math.min(...p.map(q => q[0])), Math.min(...p.map(q => q[1])), Math.max(...p.map(q => q[0])), Math.max(...p.map(q => q[1]))] : [0, 0, 0, 0]; });
const glyf = glyphs.map((g, i) => { if (!g.cs.length) return Buffer.alloc(0); const p = g.cs.flat(); let e = -1, lx = 0, ly = 0; const b = Buffer.concat([u16(g.cs.length, ...boxes[i], ...g.cs.map(c => e += c.length), 0), Buffer.alloc(p.length, 1), u16(...p.map(q => { const d = q[0] - lx; lx = q[0]; return d; })), u16(...p.map(q => { const d = q[1] - ly; ly = q[1]; return d; }))]); return b.length % 4 ? Buffer.concat([b, Buffer.alloc(4 - b.length % 4)]) : b; });
let o = 0; const loca = Buffer.concat([u32(0), ...glyf.map(b => u32(o += b.length))]);
const map = [[32, 1], ...chars.map((c, i) => [c.codePointAt(), i + 2])].sort((a, b) => a[0] - b[0]), sg = map.length + 1, lg = Math.floor(Math.log2(sg));
const sub = Buffer.concat([u16(sg * 2, 2 << lg, lg, sg * 2 - (2 << lg), ...map.map(m => m[0]), 0xffff, 0, ...map.map(m => m[0]), 0xffff, ...map.map(m => m[1] - m[0]), 1, ...Array(sg).fill(0))]);
const cmap = Buffer.concat([u16(0, 1, 3, 1), u32(12), u16(4, sub.length + 6, 0), sub]);
const names = [[1, 'Alaz Piksel'], [2, 'Regular'], [4, 'Alaz Piksel'], [6, 'AlazPiksel']].map(([i, s]) => [i, Buffer.from(s, 'utf16le').swap16()]); let no = 0;
const name = Buffer.concat([u16(0, names.length, 6 + names.length * 12), ...names.map(([i, b]) => { const r = u16(3, 1, 0x409, i, b.length, no); no += b.length; return r; }), ...names.map(n => n[1])]);
const bb = [Math.min(...boxes.map(b => b[0])), Math.min(...boxes.map(b => b[1])), Math.max(...boxes.map(b => b[2])), Math.max(...boxes.map(b => b[3]))], maxA = Math.max(...glyphs.map(g => g.adv)), ASC = 1000, DSC = 250;
const T = { 'OS/2': Buffer.concat([u16(4, 500, 400, 5, 0, 650, 600, 0, 75, 650, 600, 0, 350, 50, 300, 0), Buffer.alloc(10), u32(1), u32(0), u32(0), u32(0), Buffer.from('ALAZ'), u16(0x40, 32, 0xffff, ASC, -DSC, 0, ASC, DSC), u32(1), u32(0), u16(500, 700, 0, 32, 2)]),
  cmap, glyf: Buffer.concat(glyf), head: Buffer.concat([u32(0x10000), u32(0x10000), u32(0), u32(0x5F0F3CF5), u16(3, 1000), Buffer.alloc(16), u16(...bb, 0, 8, 2, 1, 0)]),
  hhea: Buffer.concat([u32(0x10000), u16(ASC, -DSC, 0, maxA, 0, 0, bb[2], 1, 0, 0, 0, 0, 0, 0, 0, glyphs.length)]), hmtx: Buffer.concat(glyphs.map((g, i) => u16(g.adv, boxes[i][0]))), loca,
  maxp: Buffer.concat([u32(0x10000), u16(glyphs.length, Math.max(...glyphs.map(g => g.cs.flat().length)), Math.max(...glyphs.map(g => g.cs.length)), 0, 0, 2, 0, 0, 0, 0, 0, 0, 0, 0)]), name, post: Buffer.concat([u32(0x30000), u32(0), u16(-100, 50), u32(0), u32(0), u32(0), u32(0), u32(0)]) };
const tags = Object.keys(T).sort(), n = tags.length, l2 = Math.floor(Math.log2(n)), sum = b => { let s = 0; for (let i = 0; i < b.length; i += 4) s = (s + b.readUInt32BE(i)) >>> 0; return s; };
let off2 = 12 + n * 16; const dir = [], body = []; let headAt = 0;
for (const t of tags) { const b = Buffer.concat([T[t], Buffer.alloc((4 - T[t].length % 4) % 4)]); if (t == 'head') headAt = off2; dir.push(Buffer.from(t), u32(sum(b)), u32(off2), u32(T[t].length)); body.push(b); off2 += b.length; }
const ttf = Buffer.concat([u32(0x10000), u16(n, 16 << l2, l2, n * 16 - (16 << l2)), ...dir, ...body]); ttf.writeUInt32BE((0xB1B0AFBA - sum(ttf)) >>> 0, headAt + 8);
fs.writeFileSync(path.join(FONT, 'piksel.ttf'), ttf);

// ---- widget seçicisindeki örnek görüntüler ----
function text(str, c) { const im = new Img(200, 11); let x = 0; for (const ch of str) { if (ch == ' ') { x += 4; continue; } const { r, top } = at[ch], used = r.reduce((a, b) => a | b, 0), hi = 31 - Math.clz32(used), lo = 31 - Math.clz32(used & -used); r.forEach((v, y) => { for (let b = hi; b >= lo; b--) if (v >> b & 1) im.px(x + hi - b, y - top + 2, c); }); x += hi - lo + 2; } const o = new Img((x - 1) * 6, 66); o.draw(im, 0, 0, 6); return o; }
save('w_prev_streak', text('12', '#FBF1DC')); save('w_prev_start', text('A başlat', '#FFFFFF'));
{ const g = new Img(150, 30); g.draw(hero, 0, 2); g.draw(boss, 124, 2); ['#D92F43', '#2FBF7A', '#F5CB4B', '#9A86EA'].forEach((c, i) => [6, 8, 10, 12, 12, 10, 8, 6, 4, 2].forEach((n, y) => g.rect(36 + i * 16 + (12 - n) / 2, 11 + y, n, 1, c))); ['h......hm......h', 'mm.....mm.....mm', 'hm....hmmm....hm', 'hmm...hmmm...hmm', 'hmmm.hmmmmm.hmmm', 'hmmmmmmmmmmmmmmm', 'ssssssssssssssss', 'ssssssssssssssss', 'ssssssssssssssss', '.hhhhhhhhhhhhhh.', '.mmmmmmmmmmmmmm.'].forEach((q, y) => [...q].forEach((c, i) => c != '.' && g.px(102 + i, 9 + y, { h: '#FFE9AB', m: '#FFD257', s: '#C08A2A' }[c]))); ['#D92F43', '#2FBF7A', '#F5CB4B', '#9A86EA'].forEach((c, i) => g.rect(103 + i * 4, 16, 2, 2, c)); const o = new Img(750, 150); o.draw(g, 0, 0, 5); save('w_preview_trail', o); }
module.exports = { Img };

// Önizlemedeki resim ve yazı tipini günceller: node tools/onizleme.js <onizleme.html>
const fs = require('fs'), path = require('path'), R = path.join(__dirname, '../app/src/main/res/'), f = process.argv[2];
const b = p => fs.readFileSync(R + p).toString('base64');
const A = Object.fromEntries(fs.readdirSync(R + 'drawable-nodpi').filter(n => !/^(w_|ic_launcher)/.test(n)).map(n => [n.slice(0, -4), 'data:image/png;base64,' + b('drawable-nodpi/' + n)]));
fs.writeFileSync(f, fs.readFileSync(f, 'utf8').replace(/\/\*FONT\*\/.*?\/\*\/FONT\*\//s, () => `/*FONT*/@font-face{font-family:Vasak;src:url(data:font/ttf;base64,${b('font/piksel.ttf')})}/*/FONT*/`).replace(/\/\*ART\*\/.*?\/\*\/ART\*\//s, () => `/*ART*/const A=${JSON.stringify(A)};/*/ART*/`));

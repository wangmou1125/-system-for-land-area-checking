// 下载地块范围附近的高德卫星切片（AutoNavi style=6，GCJ-02），供系统离线使用
const fs = require('fs');
const path = require('path');

const bbox = { minLng: 121.1739, minLat: 42.2636, maxLng: 121.2058, maxLat: 42.2823 };
const pad = 0.008;
// 每级向外多下 3 圈，保证缩小到 z13/14 时大屏视口周围也有切片，避免 404 空白
const ring = 3;
const zooms = [13, 14, 15, 16, 17, 18];
const outRoot = path.resolve(__dirname, '../frontend/public/tiles');

const lng2x = (lng, z) => Math.floor(((lng + 180) / 360) * Math.pow(2, z));
const lat2y = (lat, z) => {
  const r = (lat * Math.PI) / 180;
  return Math.floor(((1 - Math.log(Math.tan(r) + 1 / Math.cos(r)) / Math.PI) / 2) * Math.pow(2, z));
};

const tasks = [];
for (const z of zooms) {
  const x1 = lng2x(bbox.minLng - pad, z) - ring, x2 = lng2x(bbox.maxLng + pad, z) + ring;
  const y1 = lat2y(bbox.maxLat + pad, z) - ring, y2 = lat2y(bbox.minLat - pad, z) + ring;
  for (let x = x1; x <= x2; x++) for (let y = y1; y <= y2; y++) tasks.push({ z, x, y });
}
console.log(`tiles: ${tasks.length}`);

const download = async (t) => {
  const dir = path.join(outRoot, String(t.z), String(t.x));
  const file = path.join(dir, `${t.y}.jpg`);
  if (fs.existsSync(file) && fs.statSync(file).size > 1000) return 'skip';
  fs.mkdirSync(dir, { recursive: true });
  const url = `https://webst01.is.autonavi.com/appmaptile?style=6&x=${t.x}&y=${t.y}&z=${t.z}`;
  for (let i = 0; i < 4; i++) {
    try {
      const res = await fetch(url, { headers: { 'User-Agent': 'Mozilla/5.0', Referer: 'https://www.amap.com/' } });
      if (!res.ok) throw new Error('HTTP ' + res.status);
      const buf = Buffer.from(await res.arrayBuffer());
      if (buf.length < 500) throw new Error('empty tile');
      fs.writeFileSync(file, buf);
      return 'ok';
    } catch (e) {
      if (i === 3) return 'fail ' + url + ' ' + e.message;
      await new Promise((r) => setTimeout(r, 1200));
    }
  }
};

(async () => {
  let i = 0, ok = 0, fail = 0;
  const workers = Array.from({ length: 5 }, async () => {
    while (i < tasks.length) {
      const t = tasks[i++];
      const r = await download(t);
      if (r.startsWith('fail')) { fail++; console.log(r); } else ok++;
      if ((ok + fail) % 50 === 0) console.log(`progress ${ok + fail}/${tasks.length}`);
      await new Promise((r2) => setTimeout(r2, 120));
    }
  });
  await Promise.all(workers);
  console.log(`done ok=${ok} fail=${fail}`);
})();

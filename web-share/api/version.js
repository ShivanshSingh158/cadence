const fs = require('fs');
const path = require('path');

function readManifest() {
  const filePath = path.join(process.cwd(), 'updates', 'latest.json');
  const raw = fs.readFileSync(filePath, 'utf8');
  return JSON.parse(raw);
}

module.exports = (req, res) => {
  res.setHeader('Content-Type', 'application/json; charset=utf-8');
  res.setHeader('Access-Control-Allow-Origin', '*');
  res.setHeader('Cache-Control', 'public, max-age=60, s-maxage=120, stale-while-revalidate=300');

  if (req.method === 'OPTIONS') {
    res.setHeader('Access-Control-Allow-Methods', 'GET, OPTIONS');
    res.status(204).end();
    return;
  }

  try {
    const manifest = readManifest();
    res.status(200).json(manifest);
  } catch (err) {
    res.status(500).json({ error: 'Unable to load version manifest' });
  }
};

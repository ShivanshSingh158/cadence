const fs = require('node:fs');
const path = require('node:path');

module.exports = async (req, res) => {
  res.setHeader('Content-Type', 'application/json; charset=utf-8');
  res.setHeader('Access-Control-Allow-Origin', '*');
  res.setHeader('Cache-Control', 'public, s-maxage=60, stale-while-revalidate=300');

  try {
    const filePath = path.join(process.cwd(), 'config', 'remote_v1.json');
    const raw = fs.readFileSync(filePath, 'utf8');
    const parsed = JSON.parse(raw);
    return res.status(200).send(JSON.stringify(parsed));
  } catch (err) {
    return res.status(200).send(
      JSON.stringify({
        configVersion: 1,
        podcasts: {
          minEpisodeDurationSec: 300,
          maxCreatorEpisodes: 12,
          preferRealChannelFeed: true,
        },
        features: {
          enableSpotifyRecommendations: true,
          enableLosslessAddons: true,
          enableKiloTranslation: true,
          enableMixTransitions: true,
          screenOffVolumeKeysDefault: false,
        },
      })
    );
  }
};

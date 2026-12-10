const http = require('http');
const { STUDIO_CATALOG, executeStudioTask } = require('./studioFeatures');

const PORT = Number(process.env.PORT || 8787);

function sendJson(res, statusCode, data) {
  res.writeHead(statusCode, {
    'Content-Type': 'application/json; charset=utf-8',
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
    'Access-Control-Allow-Headers': 'Content-Type'
  });
  res.end(JSON.stringify(data));
}

const server = http.createServer((req, res) => {
  if (req.method === 'OPTIONS') {
    sendJson(res, 204, {});
    return;
  }

  if (req.method === 'GET' && req.url === '/api/health') {
    sendJson(res, 200, { ok: true, service: 'VibeReel Creative & Architecture Server', port: PORT });
    return;
  }

  if (req.method === 'GET' && req.url === '/api/studio/features') {
    sendJson(res, 200, { features: STUDIO_CATALOG });
    return;
  }

  if (req.method === 'POST' && req.url === '/api/studio/run') {
    let body = '';
    req.on('data', (chunk) => {
      body += chunk;
      if (body.length > 1024 * 1024) {
        req.destroy();
      }
    });
    req.on('end', () => {
      try {
        const parsed = JSON.parse(body || '{}');
        const result = executeStudioTask(parsed.toolId, parsed.payload || {});
        sendJson(res, 200, { ok: true, result });
      } catch (err) {
        sendJson(res, 400, { ok: false, error: err.message || 'Invalid studio request' });
      }
    });
    return;
  }

  sendJson(res, 404, { ok: false, error: 'Not found' });
});

server.listen(PORT, '0.0.0.0', () => {
  console.log(`VibeReel Studio Server running on http://0.0.0.0:${PORT}`);
});

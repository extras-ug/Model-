const http = require('http');
const fs = require('fs');
const path = require('path');
const { STUDIO_CATALOG, executeStudioTask } = require('./studioFeatures');
const {
  ELEMENTS,
  MOLECULE_PRESETS,
  analyzeMolecule,
  buildMolV2000,
  runAiScienceAssistant,
  applyEditableFunction,
  simulateLogicCircuit,
  generateIotFirmware,
  generateApiSchema
} = require('./elijahScienceAiLogic');

const PORT = Number(process.env.PORT || 8787);
const OUTPUT_DIR = path.join(__dirname, 'output');
if (!fs.existsSync(OUTPUT_DIR)) {
  fs.mkdirSync(OUTPUT_DIR, { recursive: true });
}

function sendJson(res, statusCode, data) {
  res.writeHead(statusCode, {
    'Content-Type': 'application/json; charset=utf-8',
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
    'Access-Control-Allow-Headers': 'Content-Type'
  });
  res.end(JSON.stringify(data));
}

function readJsonBody(req, onDone) {
  let body = '';
  req.on('data', (chunk) => {
    body += chunk;
    if (body.length > 2 * 1024 * 1024) {
      req.destroy();
    }
  });
  req.on('end', () => {
    try {
      onDone(null, JSON.parse(body || '{}'));
    } catch (err) {
      onDone(err);
    }
  });
}

const MIME_MAP = {
  '.pdf': 'application/pdf',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.svg': 'image/svg+xml',
  '.wav': 'audio/wav',
  '.mol': 'chemical/x-mdl-molfile',
  '.json': 'application/json'
};

const server = http.createServer((req, res) => {
  if (req.method === 'OPTIONS') {
    sendJson(res, 204, {});
    return;
  }

  if (req.method === 'GET' && req.url === '/api/health') {
    sendJson(res, 200, { ok: true, service: 'Elijah Creative, Science & AI Server', port: PORT });
    return;
  }

  // --- Studio Routes ---
  if (req.method === 'GET' && req.url === '/api/studio/features') {
    sendJson(res, 200, { features: STUDIO_CATALOG });
    return;
  }

  if (req.method === 'GET' && req.url.startsWith('/api/studio/files/')) {
    const rawName = decodeURIComponent(req.url.replace('/api/studio/files/', '')).replace(/[^a-zA-Z0-9._-]/g, '');
    const targetPath = path.join(OUTPUT_DIR, rawName);
    if (!rawName || !fs.existsSync(targetPath)) {
      sendJson(res, 404, { ok: false, error: 'File not found' });
      return;
    }
    const ext = path.extname(rawName).toLowerCase();
    res.writeHead(200, {
      'Content-Type': MIME_MAP[ext] || 'application/octet-stream',
      'Access-Control-Allow-Origin': '*'
    });
    fs.createReadStream(targetPath).pipe(res);
    return;
  }

  if (req.method === 'POST' && req.url === '/api/studio/run') {
    readJsonBody(req, (err, parsed) => {
      if (err) return sendJson(res, 400, { ok: false, error: err.message });
      try {
        const result = executeStudioTask(parsed.toolId, parsed.payload || {});
        if (result.fileBuffer && result.fileName) {
          fs.writeFileSync(path.join(OUTPUT_DIR, result.fileName), result.fileBuffer);
        }
        const responseResult = { ...result };
        delete responseResult.fileBuffer;
        responseResult.downloadUrl = `http://${req.headers.host || `localhost:${PORT}`}/api/studio/files/${encodeURIComponent(result.fileName)}`;
        sendJson(res, 200, { ok: true, result: responseResult });
      } catch (e) {
        sendJson(res, 400, { ok: false, error: e.message || 'Invalid studio request' });
      }
    });
    return;
  }

  // --- Elijah Science, AI & Molecule Editing Routes ---
  if (req.method === 'GET' && req.url === '/api/elijah/science/presets') {
    sendJson(res, 200, {
      ok: true,
      elements: Object.values(ELEMENTS),
      presets: Object.values(MOLECULE_PRESETS)
    });
    return;
  }

  if (req.method === 'POST' && req.url === '/api/elijah/science/analyze') {
    readJsonBody(req, (err, parsed) => {
      if (err) return sendJson(res, 400, { ok: false, error: err.message });
      try {
        const analysis = analyzeMolecule(parsed.molecule || {});
        const molV2000 = buildMolV2000(parsed.molecule || {});
        sendJson(res, 200, { ok: true, analysis, molV2000 });
      } catch (e) {
        sendJson(res, 400, { ok: false, error: e.message });
      }
    });
    return;
  }

  if (req.method === 'POST' && req.url === '/api/elijah/science/ai') {
    readJsonBody(req, (err, parsed) => {
      if (err) return sendJson(res, 400, { ok: false, error: err.message });
      try {
        const result = runAiScienceAssistant({
          prompt: parsed.prompt || '',
          molecule: parsed.molecule || null,
          domain: parsed.domain || 'Chemistry'
        });
        sendJson(res, 200, { ok: true, result });
      } catch (e) {
        sendJson(res, 400, { ok: false, error: e.message });
      }
    });
    return;
  }

  if (req.method === 'POST' && req.url === '/api/elijah/science/mutate') {
    readJsonBody(req, (err, parsed) => {
      if (err) return sendJson(res, 400, { ok: false, error: err.message });
      try {
        const result = applyEditableFunction(parsed.molecule || {}, parsed.params || parsed);
        sendJson(res, 200, { ok: true, result });
      } catch (e) {
        sendJson(res, 400, { ok: false, error: e.message });
      }
    });
    return;
  }

  if (req.method === 'POST' && req.url === '/api/elijah/science/export-mol') {
    readJsonBody(req, (err, parsed) => {
      if (err) return sendJson(res, 400, { ok: false, error: err.message });
      try {
        const mol = parsed.molecule || MOLECULE_PRESETS.caffeine;
        const molText = buildMolV2000(mol);
        const safeName = String(mol.name || 'molecule').toLowerCase().replace(/[^a-z0-9]+/g, '_') || 'molecule';
        const fileName = `${safeName}_${Date.now()}.mol`;
        fs.writeFileSync(path.join(OUTPUT_DIR, fileName), molText, 'utf8');
        sendJson(res, 200, {
          ok: true,
          fileName,
          molV2000: molText,
          downloadUrl: `http://${req.headers.host || `localhost:${PORT}`}/api/studio/files/${encodeURIComponent(fileName)}`
        });
      } catch (e) {
        sendJson(res, 400, { ok: false, error: e.message });
      }
    });
    return;
  }

  if (req.method === 'POST' && req.url === '/api/elijah/tech/evaluate') {
    readJsonBody(req, (err, parsed) => {
      if (err) return sendJson(res, 400, { ok: false, error: err.message });
      try {
        const toolType = String(parsed.toolType || 'LOGIC_CIRCUIT');
        const params = parsed.params || {};
        const result = toolType === 'IOT_FIRMWARE'
          ? generateIotFirmware(params)
          : toolType === 'API_SCHEMA'
            ? generateApiSchema(params)
            : simulateLogicCircuit(params);
        sendJson(res, 200, { ok: true, result });
      } catch (e) {
        sendJson(res, 400, { ok: false, error: e.message });
      }
    });
    return;
  }

  sendJson(res, 404, { ok: false, error: 'Not found' });
});

server.listen(PORT, '0.0.0.0', () => {
  console.log(`Elijah Studio & Science Server running on http://0.0.0.0:${PORT}`);
});

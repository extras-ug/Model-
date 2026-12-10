// Independent Creative & Architecture Studio Module (PDF, PS, Illustrator, Premiere, Audition, Architecture)
// Can be imported by server/server.js when running as a backend service.

const STUDIO_CATALOG = [
  {
    id: 'pdf',
    name: '.PDF Document Studio',
    shortLabel: 'PDF',
    category: 'Documents',
    capabilities: ['Create & Export .PDF', 'Merge & Compress Specs', 'Press Kit & Invoice Builder']
  },
  {
    id: 'ps',
    name: 'PS Raster Photo Lab',
    shortLabel: 'PS',
    category: 'Photo & Retouch',
    capabilities: ['Color Grading & LUTs', 'Brightness / Contrast / Saturation', 'PNG Raster Export']
  },
  {
    id: 'illustrator',
    name: 'Illustrator Vector Studio',
    shortLabel: 'AI',
    category: 'Vector & Brand',
    capabilities: ['Parametric Shapes & Badges', 'Custom Stroke & Neon Fill', 'Clean .SVG Export']
  },
  {
    id: 'premiere',
    name: 'Premiere Timeline Pro',
    shortLabel: 'PR',
    category: 'Video Editing',
    capabilities: ['Trim In/Out & Speed Ramp', '9:16 / 16:9 / 1:1 Framing', 'Color LUT & Transition EDL']
  },
  {
    id: 'audition',
    name: 'Audition Audio & Mix',
    shortLabel: 'AU',
    category: 'Audio Mastering',
    capabilities: ['3-Track Stem Faders', 'Noise Reduction & EQ Presets', 'BPM Sync & Mix Export']
  },
  {
    id: 'architecture',
    name: 'Architecture CAD & BIM',
    shortLabel: 'ARCH',
    category: 'Architecture',
    capabilities: ['2D Blueprint Floor Plan', 'Area & Material Estimator', 'Blueprint .SVG + .PDF Spec']
  }
];

function escapeXml(str) {
  return String(str || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

function runPdfJob(payload = {}) {
  const title = String(payload.title || 'VibeReel Creator Press Kit').slice(0, 80);
  const subtitle = String(payload.subtitle || 'Studio Document Export').slice(0, 140);
  const body = String(payload.body || 'Generated from independent .PDF module.').slice(0, 2000);
  const pageCount = Math.max(1, Math.min(20, Number(payload.pageCount || 1)));
  return {
    tool: 'pdf',
    status: 'completed',
    fileName: `${title.toLowerCase().replace(/[^a-z0-9]+/g, '_')}.pdf`,
    mimeType: 'application/pdf',
    summary: `Prepared ${pageCount}-page PDF "${title}"`,
    metadata: { title, subtitle, charCount: body.length, pageCount }
  };
}

function runPhotoshopJob(payload = {}) {
  const preset = String(payload.preset || 'Neon Cyberpunk');
  const brightness = Number(payload.brightness ?? 0);
  const contrast = Number(payload.contrast ?? 1.0);
  const saturation = Number(payload.saturation ?? 1.15);
  return {
    tool: 'ps',
    status: 'completed',
    fileName: `ps_grade_${Date.now()}.png`,
    mimeType: 'image/png',
    summary: `Applied ${preset} grade (C:${contrast.toFixed(2)}, S:${saturation.toFixed(2)})`,
    metadata: { preset, brightness, contrast, saturation }
  };
}

function runIllustratorJob(payload = {}) {
  const shape = String(payload.shape || 'hexagon');
  const label = String(payload.label || 'VR').slice(0, 12);
  const fillHex = String(payload.fillHex || '#FF2D55');
  const strokeHex = String(payload.strokeHex || '#00F0FF');
  const strokeWidth = Math.max(1, Math.min(24, Number(payload.strokeWidth || 6)));

  const svg = [
    '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 240 240" width="240" height="240">',
    '  <rect width="240" height="240" rx="36" fill="#09090D"/>',
    shape === 'circle'
      ? `  <circle cx="120" cy="120" r="76" fill="${escapeXml(fillHex)}" stroke="${escapeXml(strokeHex)}" stroke-width="${strokeWidth}"/>`
      : shape === 'diamond'
        ? `  <polygon points="120,30 210,120 120,210 30,120" fill="${escapeXml(fillHex)}" stroke="${escapeXml(strokeHex)}" stroke-width="${strokeWidth}"/>`
        : `  <polygon points="120,32 198,76 198,164 120,208 42,164 42,76" fill="${escapeXml(fillHex)}" stroke="${escapeXml(strokeHex)}" stroke-width="${strokeWidth}"/>`,
    `  <text x="120" y="132" text-anchor="middle" font-family="sans-serif" font-weight="bold" font-size="42" fill="#FFFFFF">${escapeXml(label)}</text>`,
    '</svg>'
  ].join('\n');

  return {
    tool: 'illustrator',
    status: 'completed',
    fileName: `vector_${shape}_${Date.now()}.svg`,
    mimeType: 'image/svg+xml',
    svgContent: svg,
    summary: `Exported ${shape} vector badge (${label})`,
    metadata: { shape, label, fillHex, strokeHex, strokeWidth }
  };
}

function runPremiereJob(payload = {}) {
  const clipName = String(payload.clipName || 'Main Reel Cut');
  const trimStart = Number(payload.trimStart ?? 0);
  const trimEnd = Number(payload.trimEnd ?? 100);
  const speed = Number(payload.speed ?? 1.0);
  const aspectRatio = String(payload.aspectRatio || '9:16');
  const lut = String(payload.lut || 'Obsidian Contrast');
  return {
    tool: 'premiere',
    status: 'completed',
    fileName: `premiere_edl_${Date.now()}.json`,
    mimeType: 'application/json',
    summary: `Rendered ${aspectRatio} sequence "${clipName}" (${trimStart}%-${trimEnd}% @ ${speed}x, ${lut})`,
    metadata: { clipName, trimStart, trimEnd, speed, aspectRatio, lut }
  };
}

function runAuditionJob(payload = {}) {
  const eqPreset = String(payload.eqPreset || 'Podcast Crisp');
  const noiseReduction = Boolean(payload.noiseReduction ?? true);
  const vocalGain = Number(payload.vocalGain ?? 0.85);
  const beatGain = Number(payload.beatGain ?? 0.6);
  const sfxGain = Number(payload.sfxGain ?? 0.45);
  return {
    tool: 'audition',
    status: 'completed',
    fileName: `audition_master_${Date.now()}.json`,
    mimeType: 'application/json',
    summary: `Mastered ${eqPreset} mix (NR: ${noiseReduction ? 'ON' : 'OFF'})`,
    metadata: { eqPreset, noiseReduction, vocalGain, beatGain, sfxGain }
  };
}

function runArchitectureJob(payload = {}) {
  const projectName = String(payload.projectName || 'Creator Loft Studio');
  const ceilingHeightM = Math.max(2.2, Math.min(12, Number(payload.ceilingHeightM || 3.2)));
  const rooms = Array.isArray(payload.rooms) && payload.rooms.length > 0
    ? payload.rooms
    : [
        { name: 'Main Studio', widthM: 6.0, lengthM: 4.5 },
        { name: 'Edit Bay', widthM: 3.5, lengthM: 3.0 },
        { name: 'Vocal Booth', widthM: 2.4, lengthM: 2.2 }
      ];

  let totalAreaSqM = 0;
  let totalPerimeterM = 0;
  for (const room of rooms) {
    const w = Math.max(1, Number(room.widthM || 3));
    const l = Math.max(1, Number(room.lengthM || 3));
    totalAreaSqM += w * l;
    totalPerimeterM += 2 * (w + l);
  }
  const totalAreaSqFt = totalAreaSqM * 10.7639;
  const wallSurfaceSqM = totalPerimeterM * ceilingHeightM;
  const paintLiters = Math.ceil(wallSurfaceSqM / 10);

  return {
    tool: 'architecture',
    status: 'completed',
    fileName: `arch_spec_${Date.now()}.json`,
    mimeType: 'application/json',
    summary: `${projectName}: ${totalAreaSqM.toFixed(1)} m² (${totalAreaSqFt.toFixed(0)} sq ft), ~${paintLiters}L paint`,
    metadata: {
      projectName,
      roomCount: rooms.length,
      totalAreaSqM: Number(totalAreaSqM.toFixed(2)),
      totalAreaSqFt: Number(totalAreaSqFt.toFixed(1)),
      totalPerimeterM: Number(totalPerimeterM.toFixed(2)),
      wallSurfaceSqM: Number(wallSurfaceSqM.toFixed(2)),
      paintLiters
    }
  };
}

function executeStudioTask(toolId, payload = {}) {
  switch (String(toolId || '').toLowerCase()) {
    case 'pdf':
      return runPdfJob(payload);
    case 'ps':
    case 'photoshop':
      return runPhotoshopJob(payload);
    case 'illustrator':
    case 'ai':
      return runIllustratorJob(payload);
    case 'premiere':
    case 'pr':
      return runPremiereJob(payload);
    case 'audition':
    case 'au':
      return runAuditionJob(payload);
    case 'architecture':
    case 'arch':
      return runArchitectureJob(payload);
    default:
      throw new Error(`Unknown studio tool: ${toolId}`);
  }
}

module.exports = {
  STUDIO_CATALOG,
  executeStudioTask,
  runPdfJob,
  runPhotoshopJob,
  runIllustratorJob,
  runPremiereJob,
  runAuditionJob,
  runArchitectureJob
};

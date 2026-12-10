// Independent AI, Science & Chemistry Molecule Editing Logic Module
// Imported by server/server.js to execute molecular graph analysis, validation,
// .MOL V2000 / .SVG export, periodic table data, and AI synthesis/science reasoning.

const ELEMENTS = {
  H:  { symbol: 'H',  name: 'Hydrogen',   atomicNumber: 1,  mass: 1.008,  valence: 1, en: 2.20, color: '#E2E8F0', category: 'Nonmetal' },
  C:  { symbol: 'C',  name: 'Carbon',     atomicNumber: 6,  mass: 12.011, valence: 4, en: 2.55, color: '#64748B', category: 'Nonmetal' },
  N:  { symbol: 'N',  name: 'Nitrogen',   atomicNumber: 7,  mass: 14.007, valence: 3, en: 3.04, color: '#38BDF8', category: 'Nonmetal' },
  O:  { symbol: 'O',  name: 'Oxygen',     atomicNumber: 8,  mass: 15.999, valence: 2, en: 3.44, color: '#FF2D55', category: 'Nonmetal' },
  F:  { symbol: 'F',  name: 'Fluorine',   atomicNumber: 9,  mass: 18.998, valence: 1, en: 3.98, color: '#10B981', category: 'Halogen' },
  P:  { symbol: 'P',  name: 'Phosphorus', atomicNumber: 15, mass: 30.974, valence: 3, en: 2.19, color: '#F59E0B', category: 'Nonmetal' },
  S:  { symbol: 'S',  name: 'Sulfur',     atomicNumber: 16, mass: 32.06,  valence: 2, en: 2.58, color: '#FACC15', category: 'Nonmetal' },
  Cl: { symbol: 'Cl', name: 'Chlorine',   atomicNumber: 17, mass: 35.45,  valence: 1, en: 3.16, color: '#22C55E', category: 'Halogen' },
  Br: { symbol: 'Br', name: 'Bromine',    atomicNumber: 35, mass: 79.904, valence: 1, en: 2.96, color: '#B91C1C', category: 'Halogen' }
};

const MOLECULE_PRESETS = {
  ethanol: {
    id: 'ethanol',
    name: 'Ethanol',
    iupac: 'Ethanol (Ethyl Alcohol)',
    description: 'Polar protic solvent and biofuel; hydroxyl group enables hydrogen bonding.',
    atoms: [
      { id: 'a1', element: 'C', x: 0.28, y: 0.54 },
      { id: 'a2', element: 'C', x: 0.46, y: 0.44 },
      { id: 'a3', element: 'O', x: 0.64, y: 0.54 },
      { id: 'a4', element: 'H', x: 0.78, y: 0.45 }
    ],
    bonds: [
      { id: 'b1', fromId: 'a1', toId: 'a2', order: 1 },
      { id: 'b2', fromId: 'a2', toId: 'a3', order: 1 },
      { id: 'b3', fromId: 'a3', toId: 'a4', order: 1 }
    ]
  },
  benzene: {
    id: 'benzene',
    name: 'Benzene',
    iupac: 'Cyclohexa-1,3,5-triene (Benzene)',
    description: 'Prototypical conjugated 6-pi-electron aromatic hydrocarbon ring.',
    atoms: [
      { id: 'a1', element: 'C', x: 0.50, y: 0.25 },
      { id: 'a2', element: 'C', x: 0.68, y: 0.37 },
      { id: 'a3', element: 'C', x: 0.68, y: 0.60 },
      { id: 'a4', element: 'C', x: 0.50, y: 0.72 },
      { id: 'a5', element: 'C', x: 0.32, y: 0.60 },
      { id: 'a6', element: 'C', x: 0.32, y: 0.37 }
    ],
    bonds: [
      { id: 'b1', fromId: 'a1', toId: 'a2', order: 2 },
      { id: 'b2', fromId: 'a2', toId: 'a3', order: 1 },
      { id: 'b3', fromId: 'a3', toId: 'a4', order: 2 },
      { id: 'b4', fromId: 'a4', toId: 'a5', order: 1 },
      { id: 'b5', fromId: 'a5', toId: 'a6', order: 2 },
      { id: 'b6', fromId: 'a6', toId: 'a1', order: 1 }
    ]
  },
  aspirin: {
    id: 'aspirin',
    name: 'Aspirin',
    iupac: '2-Acetoxybenzoic Acid',
    description: 'Non-steroidal anti-inflammatory drug containing carboxylic acid and ester moieties.',
    atoms: [
      { id: 'a1', element: 'C', x: 0.42, y: 0.32 },
      { id: 'a2', element: 'C', x: 0.56, y: 0.40 },
      { id: 'a3', element: 'C', x: 0.56, y: 0.58 },
      { id: 'a4', element: 'C', x: 0.42, y: 0.66 },
      { id: 'a5', element: 'C', x: 0.28, y: 0.58 },
      { id: 'a6', element: 'C', x: 0.28, y: 0.40 },
      { id: 'a7', element: 'C', x: 0.42, y: 0.16 },
      { id: 'a8', element: 'O', x: 0.28, y: 0.08 },
      { id: 'a9', element: 'O', x: 0.56, y: 0.08 },
      { id: 'a10', element: 'O', x: 0.72, y: 0.32 },
      { id: 'a11', element: 'C', x: 0.84, y: 0.44 },
      { id: 'a12', element: 'O', x: 0.84, y: 0.60 },
      { id: 'a13', element: 'C', x: 0.94, y: 0.32 }
    ],
    bonds: [
      { id: 'b1', fromId: 'a1', toId: 'a2', order: 2 },
      { id: 'b2', fromId: 'a2', toId: 'a3', order: 1 },
      { id: 'b3', fromId: 'a3', toId: 'a4', order: 2 },
      { id: 'b4', fromId: 'a4', toId: 'a5', order: 1 },
      { id: 'b5', fromId: 'a5', toId: 'a6', order: 2 },
      { id: 'b6', fromId: 'a6', toId: 'a1', order: 1 },
      { id: 'b7', fromId: 'a1', toId: 'a7', order: 1 },
      { id: 'b8', fromId: 'a7', toId: 'a8', order: 2 },
      { id: 'b9', fromId: 'a7', toId: 'a9', order: 1 },
      { id: 'b10', fromId: 'a2', toId: 'a10', order: 1 },
      { id: 'b11', fromId: 'a10', toId: 'a11', order: 1 },
      { id: 'b12', fromId: 'a11', toId: 'a12', order: 2 },
      { id: 'b13', fromId: 'a11', toId: 'a13', order: 1 }
    ]
  },
  caffeine: {
    id: 'caffeine',
    name: 'Caffeine',
    iupac: '1,3,7-Trimethylpurine-2,6-dione',
    description: 'Central nervous system stimulant alkaloid of the methylxanthine class.',
    atoms: [
      { id: 'a1', element: 'N', x: 0.30, y: 0.38 },
      { id: 'a2', element: 'C', x: 0.30, y: 0.56 },
      { id: 'a3', element: 'N', x: 0.44, y: 0.66 },
      { id: 'a4', element: 'C', x: 0.58, y: 0.56 },
      { id: 'a5', element: 'C', x: 0.58, y: 0.38 },
      { id: 'a6', element: 'C', x: 0.44, y: 0.28 },
      { id: 'a7', element: 'N', x: 0.74, y: 0.34 },
      { id: 'a8', element: 'C', x: 0.82, y: 0.47 },
      { id: 'a9', element: 'N', x: 0.74, y: 0.60 },
      { id: 'a10', element: 'O', x: 0.16, y: 0.64 },
      { id: 'a11', element: 'O', x: 0.44, y: 0.13 },
      { id: 'a12', element: 'C', x: 0.16, y: 0.30 },
      { id: 'a13', element: 'C', x: 0.44, y: 0.82 },
      { id: 'a14', element: 'C', x: 0.78, y: 0.18 }
    ],
    bonds: [
      { id: 'b1', fromId: 'a1', toId: 'a2', order: 1 },
      { id: 'b2', fromId: 'a2', toId: 'a3', order: 1 },
      { id: 'b3', fromId: 'a3', toId: 'a4', order: 1 },
      { id: 'b4', fromId: 'a4', toId: 'a5', order: 2 },
      { id: 'b5', fromId: 'a5', toId: 'a6', order: 1 },
      { id: 'b6', fromId: 'a6', toId: 'a1', order: 1 },
      { id: 'b7', fromId: 'a5', toId: 'a7', order: 1 },
      { id: 'b8', fromId: 'a7', toId: 'a8', order: 1 },
      { id: 'b9', fromId: 'a8', toId: 'a9', order: 2 },
      { id: 'b10', fromId: 'a9', toId: 'a4', order: 1 },
      { id: 'b11', fromId: 'a2', toId: 'a10', order: 2 },
      { id: 'b12', fromId: 'a6', toId: 'a11', order: 2 },
      { id: 'b13', fromId: 'a1', toId: 'a12', order: 1 },
      { id: 'b14', fromId: 'a3', toId: 'a13', order: 1 },
      { id: 'b15', fromId: 'a7', toId: 'a14', order: 1 }
    ]
  },
  dopamine: {
    id: 'dopamine',
    name: 'Dopamine',
    iupac: '4-(2-Aminoethyl)benzene-1,2-diol',
    description: 'Catecholamine neurotransmitter with a catechol ring and primary ethylamine tail.',
    atoms: [
      { id: 'a1', element: 'C', x: 0.34, y: 0.32 },
      { id: 'a2', element: 'C', x: 0.48, y: 0.40 },
      { id: 'a3', element: 'C', x: 0.48, y: 0.58 },
      { id: 'a4', element: 'C', x: 0.34, y: 0.66 },
      { id: 'a5', element: 'C', x: 0.20, y: 0.58 },
      { id: 'a6', element: 'C', x: 0.20, y: 0.40 },
      { id: 'a7', element: 'O', x: 0.10, y: 0.30 },
      { id: 'a8', element: 'O', x: 0.10, y: 0.68 },
      { id: 'a9', element: 'C', x: 0.63, y: 0.50 },
      { id: 'a10', element: 'C', x: 0.76, y: 0.40 },
      { id: 'a11', element: 'N', x: 0.89, y: 0.50 }
    ],
    bonds: [
      { id: 'b1', fromId: 'a1', toId: 'a2', order: 2 },
      { id: 'b2', fromId: 'a2', toId: 'a3', order: 1 },
      { id: 'b3', fromId: 'a3', toId: 'a4', order: 2 },
      { id: 'b4', fromId: 'a4', toId: 'a5', order: 1 },
      { id: 'b5', fromId: 'a5', toId: 'a6', order: 2 },
      { id: 'b6', fromId: 'a6', toId: 'a1', order: 1 },
      { id: 'b7', fromId: 'a6', toId: 'a7', order: 1 },
      { id: 'b8', fromId: 'a5', toId: 'a8', order: 1 },
      { id: 'b9', fromId: 'a3', toId: 'a9', order: 1 },
      { id: 'b10', fromId: 'a9', toId: 'a10', order: 1 },
      { id: 'b11', fromId: 'a10', toId: 'a11', order: 1 }
    ]
  },
  water: {
    id: 'water',
    name: 'Water',
    iupac: 'Oxidane (H2O)',
    description: 'Bent 104.5 degree sp3 molecule with strong dipole moment and hydrogen bonding.',
    atoms: [
      { id: 'a1', element: 'O', x: 0.50, y: 0.42 },
      { id: 'a2', element: 'H', x: 0.34, y: 0.58 },
      { id: 'a3', element: 'H', x: 0.66, y: 0.58 }
    ],
    bonds: [
      { id: 'b1', fromId: 'a1', toId: 'a2', order: 1 },
      { id: 'b2', fromId: 'a1', toId: 'a3', order: 1 }
    ]
  }
};

function analyzeMolecule(molecule = {}) {
  const atoms = Array.isArray(molecule.atoms) ? molecule.atoms : [];
  const bonds = Array.isArray(molecule.bonds) ? molecule.bonds : [];
  const atomMap = new Map(atoms.map((a) => [a.id, a]));

  const explicitBondSum = {};
  for (const a of atoms) explicitBondSum[a.id] = 0;

  let validBonds = 0;
  for (const b of bonds) {
    if (atomMap.has(b.fromId) && atomMap.has(b.toId) && b.fromId !== b.toId) {
      const order = Math.max(1, Math.min(3, Number(b.order || 1)));
      explicitBondSum[b.fromId] = (explicitBondSum[b.fromId] || 0) + order;
      explicitBondSum[b.toId] = (explicitBondSum[b.toId] || 0) + order;
      validBonds++;
    }
  }

  const elementCounts = {};
  const warnings = [];
  const atomDiagnostics = {};
  let totalImplicitH = 0;
  let tpsa = 0;

  for (const a of atoms) {
    const info = ELEMENTS[a.element] || ELEMENTS.C;
    elementCounts[info.symbol] = (elementCounts[info.symbol] || 0) + 1;

    const usedValence = explicitBondSum[a.id] || 0;
    let implicitH = 0;
    if (usedValence > info.valence) {
      warnings.push(`${info.symbol} (${a.id}) exceeds max valence (${usedValence}/${info.valence})`);
    } else if (info.symbol !== 'H') {
      implicitH = Math.max(0, info.valence - usedValence);
      totalImplicitH += implicitH;
    }

    if (info.symbol === 'O') tpsa += usedValence <= 1 ? 20.23 : 9.23;
    if (info.symbol === 'N') tpsa += usedValence <= 1 ? 26.02 : (usedValence === 2 ? 12.03 : 3.24);
    if (info.symbol === 'S') tpsa += 25.3;

    atomDiagnostics[a.id] = {
      usedValence,
      maxValence: info.valence,
      implicitHydrogens: implicitH,
      overValence: usedValence > info.valence
    };
  }

  if (totalImplicitH > 0) {
    elementCounts.H = (elementCounts.H || 0) + totalImplicitH;
  }

  // Hill system formula ordering
  const formulaParts = [];
  if (elementCounts.C) {
    formulaParts.push(`C${elementCounts.C > 1 ? elementCounts.C : ''}`);
    if (elementCounts.H) {
      formulaParts.push(`H${elementCounts.H > 1 ? elementCounts.H : ''}`);
    }
  }
  const restKeys = Object.keys(elementCounts)
    .filter((k) => (!elementCounts.C ? true : k !== 'C' && k !== 'H'))
    .sort();
  for (const k of restKeys) {
    formulaParts.push(`${k}${elementCounts[k] > 1 ? elementCounts[k] : ''}`);
  }
  const formula = formulaParts.join('') || 'Empty';

  let molarMass = 0;
  for (const [el, count] of Object.entries(elementCounts)) {
    const info = ELEMENTS[el];
    if (info) molarMass += info.mass * count;
  }

  const cCount = elementCounts.C || 0;
  const hCount = elementCounts.H || 0;
  const nCount = elementCounts.N || 0;
  const halCount = (elementCounts.F || 0) + (elementCounts.Cl || 0) + (elementCounts.Br || 0);
  const dbe = atoms.length > 0 ? Math.max(0, cCount + 1 - (hCount + halCount - nCount) / 2) : 0;

  return {
    name: String(molecule.name || 'Custom Molecule'),
    formula,
    molarMass: Number(molarMass.toFixed(3)),
    heavyAtomCount: atoms.filter((a) => a.element !== 'H').length,
    totalAtomCount: atoms.length + totalImplicitH,
    explicitBondCount: validBonds,
    degreeOfUnsaturation: Number(dbe.toFixed(1)),
    tpsaEstimate: Number(tpsa.toFixed(2)),
    isValenceValid: warnings.length === 0 && atoms.length > 0,
    warnings,
    atomDiagnostics
  };
}

function buildMolV2000(molecule = {}) {
  const atoms = Array.isArray(molecule.atoms) ? molecule.atoms : [];
  const bonds = Array.isArray(molecule.bonds) ? molecule.bonds : [];
  const indexMap = new Map(atoms.map((a, idx) => [a.id, idx + 1]));
  const name = String(molecule.name || 'Elijah_Molecule');

  const lines = [
    name,
    '  ElijahChemistry2D',
    '  Generated by Elijah AI & Science Server',
    `${String(atoms.length).padStart(3, ' ')}${String(bonds.length).padStart(3, ' ')}  0  0  0  0  0  0  0  0999 V2000`
  ];
  for (const a of atoms) {
    const x = ((a.x - 0.5) * 10).toFixed(4).padStart(10, ' ');
    const y = ((0.5 - a.y) * 10).toFixed(4).padStart(10, ' ');
    const z = '    0.0000';
    const el = String(a.element || 'C').padEnd(3, ' ');
    lines.push(`${x}${y}${z} ${el} 0  0  0  0  0  0  0  0  0  0  0  0`);
  }
  for (const b of bonds) {
    const i1 = indexMap.get(b.fromId);
    const i2 = indexMap.get(b.toId);
    if (i1 && i2) {
      const ord = Math.max(1, Math.min(3, Number(b.order || 1)));
      lines.push(`${String(i1).padStart(3, ' ')}${String(i2).padStart(3, ' ')}${String(ord).padStart(3, ' ')}  0  0  0  0`);
    }
  }
  lines.push('M  END');
  return lines.join('\n');
}

function runAiScienceAssistant({ prompt = '', molecule = null, domain = 'Chemistry' }) {
  const q = String(prompt || '').trim();
  const lower = q.toLowerCase();
  let working = molecule && Array.isArray(molecule.atoms)
    ? JSON.parse(JSON.stringify(molecule))
    : JSON.parse(JSON.stringify(MOLECULE_PRESETS.caffeine));

  let actionSummary = '';
  let explanation = '';

  // Interactive molecule commands
  if (lower.includes('aspirin')) {
    working = JSON.parse(JSON.stringify(MOLECULE_PRESETS.aspirin));
    actionSummary = 'Loaded Aspirin (2-acetoxybenzoic acid) graph.';
  } else if (lower.includes('caffeine')) {
    working = JSON.parse(JSON.stringify(MOLECULE_PRESETS.caffeine));
    actionSummary = 'Loaded Caffeine methylxanthine scaffold.';
  } else if (lower.includes('benzene')) {
    working = JSON.parse(JSON.stringify(MOLECULE_PRESETS.benzene));
    actionSummary = 'Loaded Benzene aromatic ring.';
  } else if (lower.includes('dopamine')) {
    working = JSON.parse(JSON.stringify(MOLECULE_PRESETS.dopamine));
    actionSummary = 'Loaded Dopamine catecholamine structure.';
  } else if (lower.includes('ethanol')) {
    working = JSON.parse(JSON.stringify(MOLECULE_PRESETS.ethanol));
    actionSummary = 'Loaded Ethanol molecule.';
  } else if (lower.includes('water') || lower.includes('h2o')) {
    working = JSON.parse(JSON.stringify(MOLECULE_PRESETS.water));
    actionSummary = 'Loaded Water (H2O) molecule.';
  } else if (lower.includes('hydroxyl') || lower.includes('add oh') || lower.includes('-oh') || /\badd\b.*\boh\b/.test(lower)) {
    const anchor = working.atoms[working.atoms.length - 1] || { id: 'a1', x: 0.5, y: 0.5 };
    const oxId = `a_${Date.now()}_o`;
    const hId = `a_${Date.now()}_h`;
    working.atoms.push(
      { id: oxId, element: 'O', x: Math.min(0.9, anchor.x + 0.12), y: Math.max(0.12, anchor.y - 0.10) },
      { id: hId, element: 'H', x: Math.min(0.94, anchor.x + 0.21), y: Math.max(0.12, anchor.y - 0.04) }
    );
    working.bonds.push(
      { id: `b_${Date.now()}_1`, fromId: anchor.id, toId: oxId, order: 1 },
      { id: `b_${Date.now()}_2`, fromId: oxId, toId: hId, order: 1 }
    );
    actionSummary = 'Appended polar hydroxyl (-OH) functional group to scaffold.';
  } else if (lower.includes('amine') || lower.includes('nh2') || lower.includes('nitrogen')) {
    const anchor = working.atoms[working.atoms.length - 1] || { id: 'a1', x: 0.5, y: 0.5 };
    const nId = `a_${Date.now()}_n`;
    working.atoms.push({ id: nId, element: 'N', x: Math.min(0.9, anchor.x + 0.12), y: Math.min(0.88, anchor.y + 0.10) });
    working.bonds.push({ id: `b_${Date.now()}_n`, fromId: anchor.id, toId: nId, order: 1 });
    actionSummary = 'Attached nucleophilic primary amine (-NH2) substituent.';
  } else if (lower.includes('carbonyl') || lower.includes('oxidize') || lower.includes('c=o')) {
    const anchor = working.atoms[0] || { id: 'a1', x: 0.5, y: 0.5 };
    const oxId = `a_${Date.now()}_co`;
    working.atoms.push({ id: oxId, element: 'O', x: anchor.x, y: Math.max(0.1, anchor.y - 0.16) });
    working.bonds.push({ id: `b_${Date.now()}_co`, fromId: anchor.id, toId: oxId, order: 2 });
    actionSummary = 'Formed C=O carbonyl double bond substituent.';
  } else if (lower.includes('methyl') || lower.includes('ch3')) {
    const anchor = working.atoms[working.atoms.length - 1] || { id: 'a1', x: 0.5, y: 0.5 };
    const cId = `a_${Date.now()}_ch3`;
    working.atoms.push({ id: cId, element: 'C', x: Math.min(0.92, anchor.x + 0.12), y: Math.max(0.12, anchor.y - 0.08) });
    working.bonds.push({ id: `b_${Date.now()}_ch3`, fromId: anchor.id, toId: cId, order: 1 });
    actionSummary = 'Attached methyl (-CH3) carbon group.';
  } else {
    const replaceMatch = lower.match(/replace\s+([a-z]{1,2})\s+(?:with|->|to)\s+([a-z]{1,2})/i);
    if (replaceMatch) {
      const fromKey = Object.keys(ELEMENTS).find((k) => k.toLowerCase() === replaceMatch[1].toLowerCase());
      const toKey = Object.keys(ELEMENTS).find((k) => k.toLowerCase() === replaceMatch[2].toLowerCase());
      if (fromKey && toKey) {
        const mutated = applyEditableFunction(working, { action: 'bulkReplace', fromElement: fromKey, toElement: toKey });
        working = mutated.molecule;
        actionSummary = mutated.actionSummary;
      }
    }
  }

  const analysis = analyzeMolecule(working);

  if (domain === 'Physics' || lower.includes('quantum') || lower.includes('energy') || lower.includes('thermodynamic')) {
    explanation = `${analysis.name} (${analysis.formula}, ${analysis.molarMass} g/mol): Quantum & thermodynamic profile shows ${analysis.degreeOfUnsaturation} degrees of unsaturation (pi/ring delocalization) and TPSA ${analysis.tpsaEstimate} A^2. Higher conjugation narrows the HOMO-LUMO optical gap.`;
  } else if (domain === 'Biology' || lower.includes('bio') || lower.includes('drug') || lower.includes('lipinski')) {
    const lipinskiPass = analysis.molarMass <= 500 && analysis.tpsaEstimate <= 140;
    explanation = `Biochemistry Screening for ${analysis.name} (${analysis.formula}): Molar Mass ${analysis.molarMass} g/mol (<= 500 Da), Polar Surface Area ${analysis.tpsaEstimate} A^2 (<= 140 A^2). Drug-likeness Lipinski membrane permeability: ${lipinskiPass ? 'PASSES' : 'EXCEEDS THRESHOLD'}.`;
  } else {
    const hBondNote = analysis.tpsaEstimate > 40
      ? 'Strong polar surface area supports hydrogen bonding and aqueous solubility.'
      : 'Low TPSA favors lipophilic membrane solubility and nonpolar solvent affinity.';
    explanation = `${actionSummary ? actionSummary + ' ' : ''}Molecular Analysis of ${analysis.name} (${analysis.formula}): Exact Molar Mass = ${analysis.molarMass} g/mol, Unsaturation (DBE) = ${analysis.degreeOfUnsaturation}, Heavy Atoms = ${analysis.heavyAtomCount}, Valence Status = ${analysis.isValenceValid ? 'All Octets Satisfied' : analysis.warnings.join('; ')}. ${hBondNote}`;
  }

  return {
    domain,
    prompt: q,
    actionSummary: actionSummary || `Evaluated ${analysis.formula}`,
    explanation,
    molecule: working,
    analysis,
    molV2000: buildMolV2000(working)
  };
}

function applyEditableFunction(molecule = {}, params = {}) {
  const working = molecule && Array.isArray(molecule.atoms)
    ? JSON.parse(JSON.stringify(molecule))
    : JSON.parse(JSON.stringify(MOLECULE_PRESETS.ethanol));
  const action = String(params.action || '').trim();
  let actionSummary = '';

  if (action === 'replaceAtom') {
    const atomId = String(params.atomId || '');
    const toEl = ELEMENTS[params.toElement] ? params.toElement : 'C';
    let oldEl = null;
    working.atoms = working.atoms.map((a) => {
      if (a.id === atomId) {
        oldEl = a.element;
        return { ...a, element: toEl };
      }
      return a;
    });
    actionSummary = oldEl ? `Replaced ${oldEl} atom with ${toEl}.` : `No matching atom for replacement.`;
  } else if (action === 'removeAtom') {
    const atomId = String(params.atomId || '');
    const target = working.atoms.find((a) => a.id === atomId);
    working.atoms = working.atoms.filter((a) => a.id !== atomId);
    working.bonds = (working.bonds || []).filter((b) => b.fromId !== atomId && b.toId !== atomId);
    actionSummary = target ? `Removed ${target.element} atom and attached bonds.` : `No matching atom removed.`;
  } else if (action === 'bulkReplace') {
    const fromEl = ELEMENTS[params.fromElement] ? params.fromElement : 'C';
    const toEl = ELEMENTS[params.toElement] ? params.toElement : 'N';
    let count = 0;
    working.atoms = working.atoms.map((a) => {
      if (a.element === fromEl) {
        count += 1;
        return { ...a, element: toEl };
      }
      return a;
    });
    actionSummary = `Replaced ${count} ${fromEl} atom(s) with ${toEl}.`;
  } else if (action === 'removeElement') {
    const el = ELEMENTS[params.element] ? params.element : 'H';
    const removeIds = new Set(working.atoms.filter((a) => a.element === el).map((a) => a.id));
    working.atoms = working.atoms.filter((a) => !removeIds.has(a.id));
    working.bonds = (working.bonds || []).filter((b) => !removeIds.has(b.fromId) && !removeIds.has(b.toId));
    actionSummary = `Removed ${removeIds.size} ${el} atom(s).`;
  } else if (action === 'addGroup') {
    const groupKey = String(params.groupKey || 'oh').toLowerCase();
    const anchor = working.atoms.find((a) => a.id === params.anchorAtomId)
      || working.atoms[working.atoms.length - 1]
      || { id: 'a1', x: 0.5, y: 0.5 };
    const ts = Date.now();
    if (groupKey === 'oh') {
      const oId = `a_${ts}_o`;
      const hId = `a_${ts}_h`;
      working.atoms.push(
        { id: oId, element: 'O', x: Math.min(0.92, anchor.x + 0.12), y: Math.max(0.10, anchor.y - 0.10) },
        { id: hId, element: 'H', x: Math.min(0.94, anchor.x + 0.21), y: Math.max(0.10, anchor.y - 0.04) }
      );
      working.bonds.push(
        { id: `b_${ts}_1`, fromId: anchor.id, toId: oId, order: 1 },
        { id: `b_${ts}_2`, fromId: oId, toId: hId, order: 1 }
      );
      actionSummary = 'Grafted Hydroxyl (-OH) functional group.';
    } else if (groupKey === 'nh2') {
      const nId = `a_${ts}_n`;
      working.atoms.push({ id: nId, element: 'N', x: Math.min(0.92, anchor.x + 0.12), y: Math.min(0.88, anchor.y + 0.10) });
      working.bonds.push({ id: `b_${ts}_n`, fromId: anchor.id, toId: nId, order: 1 });
      actionSummary = 'Grafted Amine (-NH2) functional group.';
    } else if (groupKey === 'co') {
      const oId = `a_${ts}_co`;
      working.atoms.push({ id: oId, element: 'O', x: anchor.x, y: Math.max(0.10, anchor.y - 0.16) });
      working.bonds.push({ id: `b_${ts}_co`, fromId: anchor.id, toId: oId, order: 2 });
      actionSummary = 'Formed Carbonyl (=O) group.';
    } else if (groupKey === 'ch3') {
      const cId = `a_${ts}_c`;
      working.atoms.push({ id: cId, element: 'C', x: Math.min(0.92, anchor.x + 0.12), y: Math.max(0.10, anchor.y - 0.08) });
      working.bonds.push({ id: `b_${ts}_c`, fromId: anchor.id, toId: cId, order: 1 });
      actionSummary = 'Attached Methyl (-CH3) substituent.';
    } else if (groupKey === 'f' || groupKey === 'cl') {
      const hal = groupKey === 'f' ? 'F' : 'Cl';
      const hId = `a_${ts}_hal`;
      working.atoms.push({ id: hId, element: hal, x: Math.min(0.92, anchor.x + 0.11), y: Math.min(0.90, anchor.y + 0.11) });
      working.bonds.push({ id: `b_${ts}_hal`, fromId: anchor.id, toId: hId, order: 1 });
      actionSummary = `Attached ${hal} halogen atom.`;
    }
  } else if (action === 'rename') {
    working.name = String(params.name || working.name || 'Custom Molecule').trim().slice(0, 60) || 'Custom Molecule';
    actionSummary = `Renamed molecule to ${working.name}.`;
  }

  const analysis = analyzeMolecule(working);
  return {
    actionSummary: actionSummary || `Updated ${analysis.formula}`,
    molecule: working,
    analysis,
    molV2000: buildMolV2000(working)
  };
}

function evaluateLogicGate(gate, a, b) {
  switch (String(gate || 'AND').toUpperCase()) {
    case 'AND': return Boolean(a && b);
    case 'OR': return Boolean(a || b);
    case 'XOR': return Boolean(a !== b);
    case 'NAND': return !(a && b);
    case 'NOR': return !(a || b);
    default: return Boolean(a && b);
  }
}

function simulateLogicCircuit(params = {}) {
  const gate1 = String(params.gate1 || 'XOR').toUpperCase();
  const gate2 = String(params.gate2 || 'AND').toUpperCase();
  const inA = Boolean(params.inA);
  const inB = Boolean(params.inB);
  const inC = Boolean(params.inC);
  const stage1 = evaluateLogicGate(gate1, inA, inB);
  const outY = evaluateLogicGate(gate2, stage1, inC);

  const truthTable = [];
  for (const a of [false, true]) {
    for (const b of [false, true]) {
      for (const c of [false, true]) {
        const s1 = evaluateLogicGate(gate1, a, b);
        const y = evaluateLogicGate(gate2, s1, c);
        truthTable.push({ a, b, c, stage1: s1, y });
      }
    }
  }

  const verilogOp = (g, x, y) => {
    switch (g) {
      case 'AND': return `(${x} & ${y})`;
      case 'OR': return `(${x} | ${y})`;
      case 'XOR': return `(${x} ^ ${y})`;
      case 'NAND': return `~(${x} & ${y})`;
      case 'NOR': return `~(${x} | ${y})`;
      default: return `(${x} & ${y})`;
    }
  };
  const rtlCode = [
    '// Synthesizable Elijah Logic Pipeline',
    'module elijah_logic_core(input logic a, input logic b, input logic c, output logic y);',
    `  logic stage1;`,
    `  assign stage1 = ${verilogOp(gate1, 'a', 'b')}; // ${gate1}`,
    `  assign y      = ${verilogOp(gate2, 'stage1', 'c')}; // ${gate2}`,
    'endmodule'
  ].join('\n');

  return {
    toolType: 'LOGIC_CIRCUIT',
    gate1,
    gate2,
    stage1Output: stage1,
    finalOutput: outY,
    truthTable,
    generatedArtifact: rtlCode,
    summary: `(${gate1}(A,B) -> ${gate2}(Stage1,C)) = ${outY ? 'HIGH (1)' : 'LOW (0)'}`
  };
}

function generateIotFirmware(params = {}) {
  const board = String(params.board || 'ESP32-S3');
  const sensor = String(params.sensor || 'BME280 Environmental');
  const pin = String(params.pin || 'GPIO_14');
  const intervalMs = Math.max(100, Math.min(60000, Number(params.intervalMs || 2000)));
  const code = [
    `// Elijah IoT Target: ${board} | Sensor: ${sensor}`,
    '#include <Arduino.h>',
    `#define SENSOR_PIN ${pin.replace(/[^A-Za-z0-9_]/g, '_')}`,
    `const unsigned long TELEMETRY_MS = ${intervalMs};`,
    '',
    'void setup() {',
    '  Serial.begin(115200);',
    '  pinMode(SENSOR_PIN, INPUT);',
    `  Serial.println("Elijah ${board} initialized (${sensor})");`,
    '}',
    '',
    'void loop() {',
    '  int raw = analogRead(SENSOR_PIN);',
    `  Serial.printf("{\\"board\\":\\"${board}\\",\\"sensor\\":\\"${sensor}\\",\\"raw\\":%d}\\n", raw);`,
    '  delay(TELEMETRY_MS);',
    '}'
  ].join('\n');
  return {
    toolType: 'IOT_FIRMWARE',
    board,
    sensor,
    pin,
    intervalMs,
    generatedArtifact: code,
    summary: `${board} firmware on ${pin} @ ${intervalMs}ms for ${sensor}`
  };
}

function generateApiSchema(params = {}) {
  const resource = String(params.resourceName || 'MoleculeAnalysis').replace(/[^A-Za-z0-9_]/g, '') || 'Resource';
  const endpoint = String(params.endpointPath || `/api/v1/${resource.toLowerCase()}`);
  const method = String(params.httpMethod || 'POST').toUpperCase();
  const rawFields = String(params.fieldsCsv || 'id:string, formula:string, molarMass:number, verified:boolean');
  const fields = rawFields.split(',').map((s) => s.trim()).filter(Boolean);
  const props = {};
  const required = [];
  for (const f of fields) {
    const [fname, ftypeRaw] = f.split(':').map((x) => x.trim());
    if (!fname) continue;
    const ftype = ['string', 'number', 'integer', 'boolean', 'array', 'object'].includes(ftypeRaw) ? ftypeRaw : 'string';
    props[fname] = { type: ftype };
    required.push(fname);
  }
  const spec = {
    openapi: '3.1.0',
    endpoint,
    method,
    schema: {
      title: resource,
      type: 'object',
      required,
      properties: props
    }
  };
  return {
    toolType: 'API_SCHEMA',
    resource,
    endpoint,
    method,
    generatedArtifact: JSON.stringify(spec, null, 2),
    summary: `${method} ${endpoint} (${required.length} typed fields)`
  };
}

module.exports = {
  ELEMENTS,
  MOLECULE_PRESETS,
  analyzeMolecule,
  buildMolV2000,
  runAiScienceAssistant,
  applyEditableFunction,
  simulateLogicCircuit,
  generateIotFirmware,
  generateApiSchema
};


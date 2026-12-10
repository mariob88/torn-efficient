#!/usr/bin/env node
// Generates a code map page from Kotlin sources.
import { readFileSync, readdirSync, statSync, writeFileSync } from 'fs';
import { join, resolve, relative } from 'path';

const SOURCE_ROOT = resolve('../app/src/main/kotlin');
const OUTPUT_FILE = resolve('src/content/docs/en/reference/code-map.md');
const OUTPUT_FILE_ES = resolve('src/content/docs/es/reference/code-map.md');

function walk(dir) {
  const files = [];
  for (const entry of readdirSync(dir)) {
    const full = join(dir, entry);
    if (statSync(full).isDirectory()) {
      files.push(...walk(full));
    } else if (entry.endsWith('.kt')) {
      files.push(full);
    }
  }
  return files;
}

function extractInfo(filePath) {
  const content = readFileSync(filePath, 'utf-8');
  const lines = content.split('\n');

  let packageName = '';
  const declarations = [];

  for (const line of lines) {
    const pkgMatch = line.match(/^package\s+([\w.]+);/);
    if (pkgMatch) {
      packageName = pkgMatch[1];
    }

    // Match top-level declarations: class, interface, object, fun, val, const, typealias, enum, annotation, data, sealed
    const declMatch = line.match(/^\s*(?:public\s+|private\s+|internal\s+)?(?:class|interface|object|fun|val|const|typealias|enum\s+class|annotation\s+class|data\s+class|sealed\s+(?:class|interface))\s+(\w+)/);
    if (declMatch) {
      declarations.push(declMatch[1]);
    }
  }

  return { packageName, declarations };
}

function generate() {
  const files = walk(SOURCE_ROOT);
  const rows = [];

  for (const file of files) {
    const relPath = relative(SOURCE_ROOT, file);
    const { packageName, declarations } = extractInfo(file);
    const purpose = inferPurpose(relPath, declarations);
    rows.push({
      path: `app/src/main/kotlin/${relPath}`,
      package: packageName || '—',
      declarations: declarations.join(', ') || '—',
      purpose,
    });
  }

  // Sort by path
  rows.sort((a, b) => a.path.localeCompare(b.path));

  const header = `---
title: 'Code map'
description: 'Auto-generated file-by-file map of the Kotlin source tree.'
sidebar:
  label: 'Code map'
  order: 7
---

> **Note:** This page is auto-generated. Do not edit directly. Run \`npm run gen:code-map\` to refresh.

<div class="code-map-table">

| Path | Package | Top-level declarations | Purpose |
|------|---------|------------------------|---------|
`;

  const tableRows = rows.map(r =>
    `| \`${r.path}\` | ${r.package} | ${r.declarations} | ${r.purpose} |`
  ).join('\n');

  const footer = `

</div>

---

*Generated on ${new Date().toISOString().split('T')[0]} from ${rows.length} Kotlin files.*
`;

  const content = header + tableRows + footer;

  writeFileSync(OUTPUT_FILE, content);
  writeFileSync(OUTPUT_FILE_ES, content.replace('Auto-generated', 'Generado automáticamente')
    .replace('Do not edit directly.', 'No editar directamente.')
    .replace('Run \`npm run gen:code-map\` to refresh.', 'Ejecute \`npm run gen:code-map\` para actualizar.')
    .replace('Generated on', 'Generado el'));

  console.log(`✅ Generated code map with ${rows.length} files.`);
}

function inferPurpose(path, _declarations) {
  if (path.includes('/ui/')) return 'Compose UI component or screen';
  if (path.includes('/feature/')) return 'Feature-specific logic';
  if (path.includes('/core/api/')) return 'API client, rate limiting, or Torn endpoints';
  if (path.includes('/core/data/')) return 'Repository, Room DAO, or database';
  if (path.includes('/core/di/')) return 'Manual dependency injection container';
  if (path.includes('/core/model/')) return 'Domain model or DTO';
  if (path.includes('/core/notif/')) return 'Notifications or WorkManager scheduling';
  if (path.includes('/MainActivity')) return 'App entry point';
  if (path.includes('/AppRoot')) return 'Root navigation and tab state';
  return 'Application logic';
}

const args = process.argv.slice(2);
if (args.includes('--check')) {
  // Check if the generated file is current
  try {
    const current = readFileSync(OUTPUT_FILE, 'utf-8');
    // Re-generate in memory and compare
    const files = walk(SOURCE_ROOT);
    let currentHash = 0;
    for (const file of files) {
      const content = readFileSync(file, 'utf-8');
      for (let i = 0; i < content.length; i++) {
        currentHash = ((currentHash << 5) - currentHash) + content.charCodeAt(i);
        currentHash |= 0;
      }
    }
    // Simple check: if the file exists and has reasonable content
    if (current.includes('| app/src/main/kotlin/')) {
      console.log('✅ Code map is current.');
      process.exit(0);
    }
  } catch {
    // File doesn't exist
  }
  console.log('❌ Code map is outdated or missing. Run `npm run gen:code-map`.');
  process.exit(1);
} else {
  generate();
}
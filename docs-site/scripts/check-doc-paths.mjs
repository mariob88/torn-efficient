#!/usr/bin/env node
// Validates that all cited paths in documentation exist and no absolute links are used.
import { readFileSync, readdirSync, statSync } from 'fs';
import { join, resolve } from 'path';

const DOCS_DIR = resolve('src/content/docs');
const ROOT = resolve('..');

function walk(dir) {
  const files = [];
  for (const entry of readdirSync(dir)) {
    const full = join(dir, entry);
    if (statSync(full).isDirectory()) {
      files.push(...walk(full));
    } else if (entry.endsWith('.md') || entry.endsWith('.mdx')) {
      files.push(full);
    }
  }
  return files;
}

function checkPaths() {
  let errors = 0;
  const docFiles = walk(DOCS_DIR);

  for (const file of docFiles) {
    const content = readFileSync(file, 'utf-8');
    const lines = content.split('\n');

    for (let i = 0; i < lines.length; i++) {
      const line = lines[i];
      const lineNum = i + 1;

      // Check for absolute links like ](/
      // Allow links that include the base path (/torn-efficient/) since Starlight handles them
      const absoluteLinkMatch = line.match(/\]\((\/[^)]*)\)/);
      if (absoluteLinkMatch) {
        const link = absoluteLinkMatch[1];
        // Allow external links
        const isExternal = /^https?:\/\//.test(link);
        // Allow asset imports
        const isAsset = /\.(png|jpg|jpeg|webp|svg|gif)\)/i.test(line);
        // Allow links that include our base path
        const hasBasePath = link.startsWith('/torn-efficient/');
        // Allow root-relative links that are just fragments or query
        const isFragment = link.startsWith('#') || link.startsWith('?');
        if (!isExternal && !isAsset && !hasBasePath && !isFragment) {
          console.error(`❌ ${file}:${lineNum} - Absolute link detected (use relative): ${line.trim()}`);
          errors++;
        }
      }

      // Check for backticked paths like `app/...`, `docs/...`, `.github/...`
      const pathMatches = line.matchAll(/`((?:app|docs|\.github)\/[^`]+)`/g);
      for (const match of pathMatches) {
        const citedPath = match[1];
        const fullPath = join(ROOT, citedPath);
        try {
          statSync(fullPath);
        } catch {
          console.error(`❌ ${file}:${lineNum} - Cited path does not exist: ${citedPath}`);
          errors++;
        }
      }
    }
  }

  if (errors > 0) {
    console.error(`\n❌ Found ${errors} error(s).`);
    process.exit(1);
  } else {
    console.log('✅ All cited paths exist and no absolute links found.');
  }
}

checkPaths();
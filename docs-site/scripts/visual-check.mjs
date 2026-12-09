#!/usr/bin/env node
// Visual verification script for docs-site
// Runs headless browser checks on the built site (dist/)
// Usage: npm run build && npm run preview -- --port 4321 & sleep 3 && npm run visual-check

import { chromium } from 'playwright';

const BASE_URL = 'http://localhost:4321';
const PAGES_TO_CHECK = [
  { path: '/en/', name: 'English Home' },
  { path: '/es/', name: 'Spanish Home' },
  { path: '/en/getting-started/requirements/', name: 'EN Requirements' },
  { path: '/es/getting-started/requirements/', name: 'ES Requirements' },
  { path: '/en/architecture/overview/', name: 'EN Architecture' },
  { path: '/es/architecture/overview/', name: 'ES Architecture' },
  { path: '/en/reference/api-client/', name: 'EN API Client' },
  { path: '/es/reference/api-client/', name: 'ES API Client' },
  { path: '/en/project/roadmap/', name: 'EN Roadmap' },
  { path: '/es/project/roadmap/', name: 'ES Roadmap' },
  { path: '/en/user-guide/status-tab/', name: 'EN Status Tab' },
  { path: '/es/user-guide/status-tab/', name: 'ES Status Tab' },
  { path: '/en/contributing/git-flow/', name: 'EN Git Flow' },
  { path: '/es/contributing/git-flow/', name: 'ES Git Flow' },
  { path: '/en/development/local-setup/', name: 'EN Local Setup' },
  { path: '/es/development/local-setup/', name: 'ES Local Setup' },
];

async function runChecks() {
  console.log('🔍 Starting visual verification...\n');

  const browser = await chromium.launch({ headless: true });
  const page = await browser.newPage();
  const errors = [];
  const warnings = [];

  for (const { path, name } of PAGES_TO_CHECK) {
    const url = `${BASE_URL}${path}`;
    try {
      console.log(`  Checking ${name} (${url})...`);
      await page.goto(url, { waitUntil: 'networkidle', timeout: 15000 });

      // 1. Check page title is not default Starlight
      const title = await page.title();
      if (title.includes('Welcome to Starlight')) {
        errors.push(`${name}: Page title is "Welcome to Starlight" (default template not overridden)`);
      }

      // 2. Check for console errors
      const consoleErrors = [];
      page.on('console', msg => {
        if (msg.type() === 'error') consoleErrors.push(msg.text());
      });

      // 3. Check for NeonCard icons showing [object Object]
      if (path === '/en/' || path === '/es/') {
        const iconTexts = await page.$$eval('[class*="neon-card-icon"]', els =>
          els.map(el => el.textContent.trim())
        );
        for (const text of iconTexts) {
          if (text.includes('[object Object]')) {
            errors.push(`${name}: NeonCard icon shows "[object Object]" instead of SVG`);
          }
        }
      }

      // 4. Check for broken images
      const brokenImages = await page.$$eval('img', imgs =>
        imgs.filter(img => !img.complete || img.naturalWidth === 0).map(img => img.src)
      );
      if (brokenImages.length > 0) {
        warnings.push(`${name}: Broken images: ${brokenImages.join(', ')}`);
      }

      // 5. Check page has content (not empty)
      const bodyText = await page.textContent('body');
      if (!bodyText || bodyText.trim().length < 100) {
        warnings.push(`${name}: Page appears empty or minimal content`);
      }

      if (consoleErrors.length > 0) {
        warnings.push(`${name}: Console errors: ${consoleErrors.join('; ')}`);
      }

      console.log(`    ✅ ${name} OK`);
    } catch (err) {
      errors.push(`${name}: ${err.message}`);
      console.log(`    ❌ ${name} FAILED: ${err.message}`);
    }
  }

  await browser.close();

  console.log('\n📊 Summary:');
  console.log(`  Pages checked: ${PAGES_TO_CHECK.length}`);
  console.log(`  Errors: ${errors.length}`);
  console.log(`  Warnings: ${warnings.length}`);

  if (errors.length > 0) {
    console.log('\n❌ ERRORS:');
    errors.forEach(e => console.log(`  - ${e}`));
  }
  if (warnings.length > 0) {
    console.log('\n⚠️  WARNINGS:');
    warnings.forEach(w => console.log(`  - ${w}`));
  }

  if (errors.length > 0) {
    process.exit(1);
  }
  console.log('\n✅ All visual checks passed!');
}

runChecks().catch(err => {
  console.error('❌ Fatal error:', err);
  process.exit(1);
});
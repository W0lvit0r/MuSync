#!/usr/bin/env node

/**
 * Fetch and snapshot Open5e SRD 5.1 spells (srd-2014 document key).
 *
 * Paginates through the API following `next` links, collects raw spell objects,
 * verifies count === 319 and all records have `key` and `name`, writes to JSON.
 */

import fs from 'fs';
import path from 'path';

const OUTPUT_FILE = 'curation/spells/source/open5e-srd-2014-spells.json';
const EXPECTED_COUNT = 319;
const BASE_URL = 'https://api.open5e.com/v2/spells/?document__key=srd-2014&limit=500';

async function fetchAllSpells() {
  const allSpells = [];
  let nextUrl = BASE_URL;
  let pageCount = 0;

  while (nextUrl) {
    pageCount++;
    console.log(`Fetching page ${pageCount}...`);

    try {
      const response = await fetch(nextUrl);
      if (!response.ok) {
        throw new Error(`HTTP ${response.status}: ${response.statusText}`);
      }

      const data = await response.json();

      // Collect raw result objects unmodified
      if (data.results && Array.isArray(data.results)) {
        allSpells.push(...data.results);
      }

      // Follow next link
      nextUrl = data.next || null;
    } catch (error) {
      console.error(`Error fetching ${nextUrl}: ${error.message}`);
      process.exit(1);
    }
  }

  return allSpells;
}

function validateSpells(spells) {
  // Verify count
  if (spells.length !== EXPECTED_COUNT) {
    console.error(`ERROR: Expected ${EXPECTED_COUNT} spells, got ${spells.length}`);
    process.exit(1);
  }

  // Verify every record has key and name
  for (let i = 0; i < spells.length; i++) {
    const spell = spells[i];
    if (!spell.key || typeof spell.key !== 'string') {
      console.error(`ERROR: Spell at index ${i} missing or invalid 'key' field`);
      process.exit(1);
    }
    if (!spell.name || typeof spell.name !== 'string') {
      console.error(`ERROR: Spell at index ${i} missing or invalid 'name' field`);
      process.exit(1);
    }
  }

  console.log(`Validated: all ${spells.length} spells have 'key' and 'name' fields`);
}

async function main() {
  try {
    console.log('Fetching Open5e SRD spells...');
    const spells = await fetchAllSpells();

    console.log(`Fetched ${spells.length} total spells`);

    // Validate
    validateSpells(spells);

    // Ensure output directory exists
    const outputDir = path.dirname(OUTPUT_FILE);
    if (!fs.existsSync(outputDir)) {
      fs.mkdirSync(outputDir, { recursive: true });
      console.log(`Created directory: ${outputDir}`);
    }

    // Write pretty-printed JSON
    fs.writeFileSync(OUTPUT_FILE, JSON.stringify(spells, null, 2) + '\n');

    const stats = fs.statSync(OUTPUT_FILE);
    const sizeKB = (stats.size / 1024).toFixed(2);
    const sizeMB = (stats.size / (1024 * 1024)).toFixed(2);

    console.log(`Wrote ${spells.length} spells to ${OUTPUT_FILE}`);
    console.log(`File size: ${stats.size} bytes (${sizeKB} KB, ${sizeMB} MB)`);

  } catch (error) {
    console.error(`Fatal error: ${error.message}`);
    process.exit(1);
  }
}

main();

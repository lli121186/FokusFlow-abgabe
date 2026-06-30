#!/usr/bin/env node
const fs = require('fs');
const path = require('path');

const src = path.join(__dirname, '..', 'proxy.conf.json');
const dest = path.join(__dirname, '..', 'proxy.conf.generated.json');

function main() {
  if (!fs.existsSync(src)) {
    console.error('proxy.conf.json not found');
    process.exit(1);
  }

  const data = JSON.parse(fs.readFileSync(src, 'utf8'));
  const token = process.env.GITHUB_TOKEN || '';

  if (token) {
    // For each proxy entry, add headers with X-Github-Token
    Object.keys(data).forEach((key) => {
      if (!data[key].headers) data[key].headers = {};
      data[key].headers['X-Github-Token'] = token;
    });
    console.log('Injected X-Github-Token into proxy configuration');
  } else {
    console.log('No GITHUB_TOKEN found — generating proxy without token header');
  }

  fs.writeFileSync(dest, JSON.stringify(data, null, 2));
  console.log('Wrote', dest);
}

main();

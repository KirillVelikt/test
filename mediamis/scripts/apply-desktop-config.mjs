import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const mediamisRoot = path.resolve(here, '..');
const configPath = path.join(mediamisRoot, 'mediamis-config.json');
const packagePath = path.join(mediamisRoot, 'desktop', 'package.json');

const config = JSON.parse(fs.readFileSync(configPath, 'utf8'));
const packageJson = JSON.parse(fs.readFileSync(packagePath, 'utf8'));

packageJson.version = config.app.version;
packageJson.build = packageJson.build || {};
packageJson.build.appId = config.desktop.app_id;
packageJson.build.productName = config.desktop.product_name;

fs.writeFileSync(packagePath, JSON.stringify(packageJson, null, 2) + '\n', 'utf8');
console.log('Electron package metadata applied from mediamis/mediamis-config.json');

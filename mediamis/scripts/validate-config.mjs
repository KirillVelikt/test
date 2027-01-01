import fs from 'node:fs';
import path from 'node:path';

const configPath = path.resolve(process.argv[2] || 'mediamis/mediamis-config.json');

function fail(message) {
  console.error('MediaMIS config error: ' + message);
  process.exit(1);
}

let config;
try {
  config = JSON.parse(fs.readFileSync(configPath, 'utf8'));
} catch (error) {
  fail('cannot read or parse ' + configPath + ': ' + error.message);
}

function object(value, label) {
  if (!value || typeof value !== 'object' || Array.isArray(value)) fail(label + ' must be a JSON object.');
  return value;
}
function string(value, label) {
  if (typeof value !== 'string' || value.trim() === '') fail(label + ' must be a non-empty string.');
  return value.trim();
}
function integer(value, label, min = 1) {
  if (!Number.isInteger(value) || value < min) fail(label + ' must be an integer >= ' + min + '.');
  return value;
}

object(config, 'root');
if (config.schema_version !== 1) fail('schema_version must equal 1.');

const app = object(config.app, 'app');
string(app.name, 'app.name');
if (!/^\d+\.\d+\.\d+([+-][A-Za-z0-9.-]+)?$/.test(string(app.version, 'app.version'))) {
  fail('app.version must use semantic version format, for example 7.2.0.');
}

const server = object(config.server, 'server');
const appUrlText = string(server.app_url, 'server.app_url');
let appUrl;
try { appUrl = new URL(appUrlText); } catch { fail('server.app_url is not a valid URL.'); }
if (appUrl.protocol !== 'https:' || !appUrl.pathname.endsWith('/app.php') || appUrl.username || appUrl.password) {
  fail('server.app_url must be HTTPS, end in /app.php and contain no embedded credentials.');
}
if (string(server.allowed_origin, 'server.allowed_origin') !== appUrl.origin) {
  fail('server.allowed_origin must match ' + appUrl.origin + '.');
}

const android = object(config.android, 'android');
if (!/^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+$/.test(string(android.application_id, 'android.application_id'))) {
  fail('android.application_id is not a valid package ID.');
}
integer(android.version_code, 'android.version_code');
const minSdk = integer(android.min_sdk, 'android.min_sdk', 21);
const targetSdk = integer(android.target_sdk, 'android.target_sdk', minSdk);
if (minSdk > targetSdk) fail('android.min_sdk cannot exceed android.target_sdk.');

const desktop = object(config.desktop, 'desktop');
if (!/^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+$/.test(string(desktop.app_id, 'desktop.app_id'))) {
  fail('desktop.app_id is not a valid application ID.');
}
string(desktop.product_name, 'desktop.product_name');
for (const key of ['window_width', 'window_height', 'min_width', 'min_height']) {
  integer(desktop[key], 'desktop.' + key, 320);
}
if (desktop.min_width > desktop.window_width || desktop.min_height > desktop.window_height) {
  fail('desktop minimum window size cannot exceed the initial window size.');
}

const database = object(config.database, 'database');
if (database.connection_mode !== 'server_side_only' || database.credentials_in_client !== false) {
  fail('Database access must remain server-side. Do not put database credentials in client config.');
}
string(database.configured_on, 'database.configured_on');

const push = object(config.push, 'push');
for (const key of ['android_fcm_enabled', 'web_push_enabled']) {
  if (typeof push[key] !== 'boolean') fail('push.' + key + ' must be boolean.');
}

const forbiddenKey = /(password|secret|private.?key|db.?user|db.?name|database.?user|database.?name|service.?account|api.?token|turn.?credential)/i;
function scanForSecrets(value, location = 'root') {
  if (!value || typeof value !== 'object') return;
  for (const [key, child] of Object.entries(value)) {
    if (forbiddenKey.test(key)) fail('forbidden sensitive field "' + location + '.' + key + '". Secrets do not belong in this file.');
    scanForSecrets(child, location + '.' + key);
  }
}
scanForSecrets(config);

console.log('MediaMIS config OK: ' + config.app.version + ' -> ' + appUrl.origin);

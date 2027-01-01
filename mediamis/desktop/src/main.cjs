'use strict';
const { app, BrowserWindow, Tray, Menu, nativeImage, Notification, ipcMain, shell, session } = require('electron');
const fs = require('node:fs');
const path = require('node:path');

const ROOT = path.resolve(__dirname, '..');
const configPath = path.join(ROOT, 'config.json');
const defaultConfig = { appUrl: 'https://mediamis.ru/app.php', minimizeToTrayOnClose: true, startMinimized: false };
let config = defaultConfig;
try {
  config = { ...defaultConfig, ...JSON.parse(fs.readFileSync(configPath, 'utf8')) };
} catch (error) {
  console.warn('Using default MediaMIS desktop config:', error.message);
}
let mainWindow = null;
let tray = null;
let isQuitting = false;
const parsedAppUrl = new URL(config.appUrl);
if (parsedAppUrl.protocol !== 'https:' || !parsedAppUrl.pathname.endsWith('/app.php')) {
  throw new Error('config.json appUrl must be an HTTPS URL ending in /app.php');
}
const allowedOrigin = parsedAppUrl.origin;
const iconPath = path.join(ROOT, 'assets', 'icon.png');

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1440, height: 920, minWidth: 820, minHeight: 620,
    show: !config.startMinimized, backgroundColor: '#0b1536',
    title: 'MediaMIS', icon: iconPath,
    webPreferences: {
      preload: path.join(__dirname, 'preload.cjs'),
      contextIsolation: true, nodeIntegration: false, sandbox: true,
      webSecurity: true, allowRunningInsecureContent: false
    }
  });
  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    try {
      const u = new URL(url);
      if (u.protocol === 'https:') shell.openExternal(u.href);
    } catch (error) {
      console.warn('Blocked malformed external URL:', error.message);
    }
    return { action: 'deny' };
  });
  mainWindow.webContents.on('will-navigate', (event, url) => {
    try {
      if (new URL(url).origin !== allowedOrigin) event.preventDefault();
    } catch {
      event.preventDefault();
    }
  });
  mainWindow.on('close', (event) => {
    if (!isQuitting && config.minimizeToTrayOnClose && tray) {
      event.preventDefault();
      mainWindow.hide();
    }
  });
  mainWindow.on('closed', () => { mainWindow = null; });
  mainWindow.loadURL(config.appUrl);
  mainWindow.once('ready-to-show', () => {
    if (!config.startMinimized) mainWindow?.show();
  });
}

function showWindow(callId = '') {
  if (!mainWindow) createWindow();
  if (mainWindow.isMinimized()) mainWindow.restore();
  mainWindow.show();
  mainWindow.focus();
  if (callId && /^[a-f0-9]{32}$/.test(callId)) {
    const u = new URL(config.appUrl);
    u.searchParams.set('call', callId);
    if (mainWindow.webContents.getURL().startsWith(allowedOrigin)) mainWindow.webContents.loadURL(u.href);
  }
}

function createTray() {
  const icon = nativeImage.createFromPath(iconPath);
  tray = new Tray(icon.isEmpty() ? nativeImage.createEmpty() : icon);
  tray.setToolTip('MediaMIS Messenger');
  tray.setContextMenu(Menu.buildFromTemplate([
    { label: 'Открыть MediaMIS', click: () => showWindow() },
    { type: 'separator' },
    { label: 'Выйти', click: () => { isQuitting = true; app.quit(); } }
  ]));
  tray.on('double-click', () => showWindow());
}

app.whenReady().then(() => {
  session.defaultSession.setPermissionRequestHandler((webContents, permission, callback, details) => {
    let origin = '';
    try { origin = new URL(details.requestingUrl || webContents.getURL()).origin; }
    catch (error) { console.warn('Invalid permission origin:', error.message); }
    const allowed = origin === allowedOrigin &&
      ['media', 'notifications', 'fullscreen', 'clipboard-sanitized-write'].includes(permission);
    callback(allowed);
  });
  session.defaultSession.setPermissionCheckHandler((webContents, permission, origin) => {
    let parsed = '';
    try { parsed = new URL(origin).origin; }
    catch (error) { console.warn('Invalid permission-check origin:', error.message); }
    return parsed === allowedOrigin &&
      ['media', 'notifications', 'fullscreen', 'clipboard-sanitized-write'].includes(permission);
  });
  createWindow();
  createTray();
  app.on('activate', () => showWindow());
});

ipcMain.on('mediamis:incoming-call', (event, payload) => {
  let senderOrigin = '';
  try { senderOrigin = new URL(event.senderFrame?.url || '').origin; }
  catch (error) { console.warn('Invalid notification sender origin:', error.message); }
  if (senderOrigin !== allowedOrigin) return;
  const id = String(payload?.id || '');
  if (!/^[a-f0-9]{32}$/.test(id)) return;
  const name = String(payload?.name || 'Входящий звонок').slice(0, 100);
  if (Notification.isSupported()) {
    const notification = new Notification({
      title: 'Входящий звонок в MediaMIS',
      body: name + ' звонит вам',
      silent: false,
      icon: iconPath
    });
    notification.on('click', () => showWindow(id));
    notification.show();
  }
  if (mainWindow && !mainWindow.isVisible()) mainWindow.flashFrame(true);
});

app.on('before-quit', () => { isQuitting = true; });
app.on('window-all-closed', () => {
  if (process.platform !== 'darwin' && !tray) app.quit();
});

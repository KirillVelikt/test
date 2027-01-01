'use strict';
const { app, BrowserWindow, Tray, Menu, nativeImage, Notification, ipcMain, shell, session } = require('electron');
const fs = require('node:fs');
const path = require('node:path');

const ROOT = path.resolve(__dirname, '..');
const configPath = app.isPackaged
  ? path.join(process.resourcesPath, 'mediamis-config.json')
  : path.resolve(ROOT, '..', 'mediamis-config.json');

let appConfig;
try {
  appConfig = JSON.parse(fs.readFileSync(configPath, 'utf8'));
} catch (error) {
  throw new Error('MediaMIS configuration is missing or invalid. Expected mediamis/mediamis-config.json. ' + error.message);
}

const appUrl = String(appConfig?.server?.app_url || '');
let parsedAppUrl;
try {
  parsedAppUrl = new URL(appUrl);
} catch {
  throw new Error('server.app_url in mediamis-config.json must be a valid URL.');
}
if (parsedAppUrl.protocol !== 'https:' || !parsedAppUrl.pathname.endsWith('/app.php') ||
    parsedAppUrl.username || parsedAppUrl.password) {
  throw new Error('server.app_url must be an HTTPS URL ending in /app.php and contain no credentials.');
}
const allowedOrigin = parsedAppUrl.origin;
if (String(appConfig?.server?.allowed_origin || '') !== allowedOrigin) {
  throw new Error('server.allowed_origin must exactly match the origin of server.app_url.');
}

const desktopConfig = appConfig.desktop || {};
const productName = String(appConfig?.app?.name || 'MediaMIS Messenger');
const minimizeToTrayOnClose = desktopConfig.minimize_to_tray_on_close !== false;
const startMinimized = desktopConfig.start_minimized === true;
const iconPath = path.join(ROOT, 'assets', 'icon.png');

app.setName(productName);

let mainWindow = null;
let tray = null;
let isQuitting = false;

function createWindow() {
  mainWindow = new BrowserWindow({
    width: Number(desktopConfig.window_width) || 1440,
    height: Number(desktopConfig.window_height) || 920,
    minWidth: Number(desktopConfig.min_width) || 820,
    minHeight: Number(desktopConfig.min_height) || 620,
    show: !startMinimized,
    backgroundColor: '#0b1536',
    title: productName,
    icon: iconPath,
    webPreferences: {
      preload: path.join(__dirname, 'preload.cjs'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      webSecurity: true,
      allowRunningInsecureContent: false
    }
  });

  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    try {
      const externalUrl = new URL(url);
      if (externalUrl.protocol === 'https:') shell.openExternal(externalUrl.href);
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
    if (!isQuitting && minimizeToTrayOnClose && tray) {
      event.preventDefault();
      mainWindow.hide();
    }
  });
  mainWindow.on('closed', () => { mainWindow = null; });
  mainWindow.loadURL(appUrl);
  mainWindow.once('ready-to-show', () => {
    if (!startMinimized) mainWindow?.show();
  });
}

function showWindow(callId = '') {
  if (!mainWindow) createWindow();
  if (mainWindow.isMinimized()) mainWindow.restore();
  mainWindow.show();
  mainWindow.focus();

  if (callId && /^[a-f0-9]{32}$/.test(callId)) {
    const targetUrl = new URL('calls.php', appUrl);
    targetUrl.searchParams.set('call', callId);
    if (mainWindow.webContents.getURL().startsWith(allowedOrigin)) {
      mainWindow.webContents.loadURL(targetUrl.href);
    }
  }
}

function createTray() {
  const icon = nativeImage.createFromPath(iconPath);
  tray = new Tray(icon.isEmpty() ? nativeImage.createEmpty() : icon);
  tray.setToolTip(productName);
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
    try {
      origin = new URL(details.requestingUrl || webContents.getURL()).origin;
    } catch (error) {
      console.warn('Invalid permission origin:', error.message);
    }
    callback(origin === allowedOrigin &&
      ['media', 'notifications', 'fullscreen', 'clipboard-sanitized-write'].includes(permission));
  });

  session.defaultSession.setPermissionCheckHandler((webContents, permission, origin) => {
    let parsedOrigin = '';
    try {
      parsedOrigin = new URL(origin).origin;
    } catch (error) {
      console.warn('Invalid permission-check origin:', error.message);
    }
    return parsedOrigin === allowedOrigin &&
      ['media', 'notifications', 'fullscreen', 'clipboard-sanitized-write'].includes(permission);
  });

  createWindow();
  createTray();
  app.on('activate', () => showWindow());
});

ipcMain.on('mediamis:incoming-call', (event, payload) => {
  let senderOrigin = '';
  try {
    senderOrigin = new URL(event.senderFrame?.url || '').origin;
  } catch (error) {
    console.warn('Invalid notification sender origin:', error.message);
  }
  if (senderOrigin !== allowedOrigin) return;

  const id = String(payload?.id || '');
  if (!/^[a-f0-9]{32}$/.test(id)) return;
  const callerName = String(payload?.name || 'Входящий звонок').slice(0, 100);

  if (Notification.isSupported()) {
    const notification = new Notification({
      title: 'Входящий звонок в MediaMIS',
      body: callerName + ' звонит вам',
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

const { app, BrowserWindow, shell, Menu, ipcMain } = require('electron');
const path = require('path');
const fs = require('fs');
const { pathToFileURL } = require('url');

const APP_HTML_PATH = path.join(__dirname, 'src', 'index.html');
const APP_FILE_URL = pathToFileURL(APP_HTML_PATH).href;
const ICON_PATH = path.join(__dirname, 'assets', 'icon.ico');

let mainWindow = null;
let isQuitting = false;
let cleanupInProgress = false;

// Ensure only a single instance of the app runs at a time.
const gotTheLock = app.requestSingleInstanceLock();
if (!gotTheLock) {
  app.quit();
} else {
  app.on('second-instance', () => {
    if (mainWindow) {
      if (mainWindow.isMinimized()) mainWindow.restore();
      if (!mainWindow.isVisible()) mainWindow.show();
      mainWindow.focus();
    }
  });
}

function isExternalHttpUrl(rawUrl) {
  try {
    const parsed = new URL(rawUrl);
    return parsed.protocol === 'https:' || parsed.protocol === 'http:';
  } catch {
    return false;
  }
}

function isAppDocumentUrl(rawUrl) {
  if (!rawUrl) return false;
  try {
    const target = rawUrl.split('#')[0].split('?')[0];
    return target.toLowerCase() === APP_FILE_URL.toLowerCase();
  } catch {
    return false;
  }
}

function isAllowedPrintUrl(rawUrl) {
  if (!rawUrl) return false;
  return rawUrl === 'about:blank' || rawUrl.startsWith('data:text/html');
}

function openExternalSafely(rawUrl) {
  if (isExternalHttpUrl(rawUrl)) {
    shell.openExternal(rawUrl).catch(() => {});
  }
}

// Minimal read-only IPC handler restricted to our local app document.
ipcMain.handle('app:get-version', (event) => {
  const senderUrl = event?.senderFrame?.url || '';
  if (senderUrl && !isAppDocumentUrl(senderUrl)) {
    return '';
  }
  return app.getVersion();
});

function createWindow() {
  const windowOptions = {
    width: 1320,
    height: 860,
    minWidth: 1100,
    minHeight: 720,
    title: 'AccuDesk — Smart Business. Simple Accounting.',
    backgroundColor: '#0B2545',
    autoHideMenuBar: true,
    show: false,
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      webSecurity: true,
      allowRunningInsecureContent: false,
    },
  };

  // Optional custom window icon when assets/icon.ico is present.
  if (fs.existsSync(ICON_PATH)) {
    windowOptions.icon = ICON_PATH;
  }

  mainWindow = new BrowserWindow(windowOptions);

  mainWindow.once('ready-to-show', () => {
    if (mainWindow && !mainWindow.isDestroyed()) {
      mainWindow.show();
    }
  });

  // Fallback show timer in case a slow network resource delays ready-to-show.
  const showFallbackTimer = setTimeout(() => {
    if (mainWindow && !mainWindow.isDestroyed() && !mainWindow.isVisible()) {
      mainWindow.show();
    }
  }, 3000);

  mainWindow.loadFile(APP_HTML_PATH);

  // Block unauthorized popups; open external http/https links in the system browser.
  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    if (isExternalHttpUrl(url)) {
      openExternalSafely(url);
    }
    return { action: 'deny' };
  });

  // Block unauthorized top-level navigation inside the app window.
  mainWindow.webContents.on('will-navigate', (event, targetUrl) => {
    if (!isAppDocumentUrl(targetUrl) && !isAllowedPrintUrl(targetUrl)) {
      event.preventDefault();
      if (isExternalHttpUrl(targetUrl)) {
        openExternalSafely(targetUrl);
      }
    }
  });

  // Allow hidden iframe print documents (about:blank / data:text/html), block external subframes.
  mainWindow.webContents.on('will-frame-navigate', (event) => {
    if (event.isMainFrame) return;
    if (!isAppDocumentUrl(event.url) && !isAllowedPrintUrl(event.url)) {
      event.preventDefault();
    }
  });

  // Disallow embedding <webview> tags.
  mainWindow.webContents.on('will-attach-webview', (event) => {
    event.preventDefault();
  });

  // Clean quit hook so Firebase onDisconnect / presence cleanup runs before exit without hanging.
  mainWindow.on('close', (event) => {
    if (isQuitting || !mainWindow || mainWindow.isDestroyed()) {
      return;
    }
    event.preventDefault();
    if (cleanupInProgress) {
      return;
    }
    cleanupInProgress = true;

    const finishClose = () => {
      isQuitting = true;
      clearTimeout(showFallbackTimer);
      if (mainWindow && !mainWindow.isDestroyed()) {
        mainWindow.destroy();
      }
      app.quit();
    };

    const guardTimer = setTimeout(finishClose, 650);
    mainWindow.webContents
      .executeJavaScript(
        'typeof window.__cleanupBeforeQuit === "function" ? Promise.resolve(window.__cleanupBeforeQuit()) : Promise.resolve()',
        true
      )
      .catch(() => {})
      .finally(() => {
        clearTimeout(guardTimer);
        finishClose();
      });
  });

  mainWindow.on('closed', () => {
    clearTimeout(showFallbackTimer);
    mainWindow = null;
  });

  const menu = Menu.buildFromTemplate([
    {
      label: 'File',
      submenu: [
        {
          label: 'Print Current View',
          accelerator: 'CmdOrCtrl+P',
          click: () => {
            if (mainWindow && !mainWindow.isDestroyed()) {
              mainWindow.webContents.print({ silent: false, printBackground: true, pageSize: 'A4' });
            }
          },
        },
        { type: 'separator' },
        { role: 'quit' },
      ],
    },
    {
      label: 'View',
      submenu: [
        { role: 'reload' },
        { role: 'resetZoom' },
        { role: 'zoomIn' },
        { role: 'zoomOut' },
        { role: 'togglefullscreen' },
      ],
    },
  ]);
  Menu.setApplicationMenu(menu);
}

app.on('before-quit', () => {
  if (!mainWindow || mainWindow.isDestroyed()) {
    isQuitting = true;
  }
});

if (gotTheLock) {
  app.whenReady().then(() => {
    createWindow();
    app.on('activate', () => {
      if (BrowserWindow.getAllWindows().length === 0) {
        isQuitting = false;
        cleanupInProgress = false;
        createWindow();
      }
    });
  });
}

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') {
    app.quit();
  }
});

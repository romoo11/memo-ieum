const { app, BrowserWindow, globalShortcut, ipcMain, screen } = require('electron');
const fs = require('fs');
const path = require('path');

if (!app.requestSingleInstanceLock()) app.exit(); // 이미 켜져 있으면 두 번째는 바로 끝냄
let win;
const file = () => path.join(app.getPath('userData'), 'window.json');

function savedBounds() {
  try {
    const b = JSON.parse(fs.readFileSync(file(), 'utf8'));
    const a = screen.getDisplayMatching(b).workArea; // 모니터 구성이 바뀌어 화면 밖이면 기본 위치로
    if (b.x < a.x + a.width - 60 && b.x + b.width > a.x + 60 && b.y >= a.y - 10 && b.y < a.y + a.height - 60) return b;
  } catch {}
  return { width: 420, height: 640 };
}

app.whenReady().then(() => {
  win = new BrowserWindow({
    ...savedBounds(),
    frame: false,
    transparent: true,
    hasShadow: false,
    resizable: false, // 투명 창은 OS 크기 조절이 불안정해 앱의 모서리 손잡이로 조절
    maximizable: false,
    fullscreenable: false,
    webPreferences: { preload: path.join(__dirname, 'preload.js'), backgroundThrottling: false }
  });
  win.loadFile(app.isPackaged ? path.join(__dirname, 'index.html') : path.join(__dirname, '..', 'index.html'));
  win.webContents.setWindowOpenHandler(() => ({ action: 'deny' }));
  win.webContents.on('will-navigate', e => e.preventDefault()); // 메모판 밖의 페이지는 열지 않음
  win.on('close', () => fs.writeFileSync(file(), JSON.stringify(win.getBounds())));

  ipcMain.on('pin', (_, v) => { win.setAlwaysOnTop(v, 'floating'); win.setMovable(!v); });
  ipcMain.on('ignore', (_, v) => win.setIgnoreMouseEvents(v, { forward: true }));
  ipcMain.on('resize', (_, w, h) => win.setBounds({ ...win.getBounds(), width: Math.round(w), height: Math.round(h) }));
  ipcMain.on('close', () => win.close());

  // 클릭 통과 상태에서도 확실히 풀 수 있는 전역 단축키
  globalShortcut.register('CommandOrControl+Alt+L', () => win.webContents.send('toggle-lock'));
});
app.on('second-instance', () => win?.show());
app.on('window-all-closed', () => app.quit());
app.on('will-quit', () => globalShortcut.unregisterAll());

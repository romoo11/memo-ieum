// index.html의 Platform 어댑터가 찾는 window.memoHost를 제공합니다.
const { contextBridge, ipcRenderer } = require('electron');
contextBridge.exposeInMainWorld('memoHost', {
  setPinned: v => ipcRenderer.send('pin', !!v),
  setIgnoreMouse: v => ipcRenderer.send('ignore', !!v),
  resize: (w, h) => ipcRenderer.send('resize', w, h),
  close: () => ipcRenderer.send('close'),
  onUnlock: fn => ipcRenderer.on('toggle-lock', () => fn())
});

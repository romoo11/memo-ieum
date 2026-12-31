// 설치된 프로그램을 실제로 켜서 확인합니다. 사용법: node check.js <실행 파일> [화면 저장 폴더]
const { _electron } = require('playwright-core');
const assert = require('assert'), path = require('path');
const exe = path.resolve(process.argv[2]), out = path.resolve(process.argv[3] || '.');
const open = async () => {
  const app = await _electron.launch({ executablePath: exe, args: process.platform === 'linux' ? ['--no-sandbox'] : [] });
  const w = await app.firstWindow(), errors = [];
  w.on('pageerror', e => errors.push(e.message));
  await w.waitForSelector('body.native'); await w.waitForTimeout(1500);
  const state = () => app.evaluate(({ BrowserWindow }) => { const x = BrowserWindow.getAllWindows()[0]; return { top: x.isAlwaysOnTop(), b: x.getBounds(), visible: x.isVisible(), bg: x.getBackgroundColor() }; });
  return { app, w, errors, state };
};
const ok = (name, v) => { assert(v, name); console.log('통과:', name); };
(async () => {
  let { app, w, errors, state } = await open();
  ok('창이 보임', (await state()).visible);
  ok('벽돌 배경 없음, 페이지 배경 투명', await w.evaluate(() => getComputedStyle(document.getElementById('wall')).display === 'none' && getComputedStyle(document.body).backgroundColor === 'rgba(0, 0, 0, 0)'));
  await w.fill('#add input[type=text], #add input:not([type]), #add textarea', '설치 확인용 할 일'); await w.keyboard.press('Enter');
  await w.getByText('설치 확인용 할 일').first().waitFor(); ok('할 일 추가', true);
  await w.click('#bPin'); await w.waitForTimeout(400); ok('항상 위 켜기', (await state()).top);
  await w.click('#bPin'); await w.waitForTimeout(400); ok('항상 위 끄기', !(await state()).top);
  const a = (await state()).b, r = await w.locator('#size').boundingBox();
  await w.mouse.move(r.x + 12, r.y + 12); await w.mouse.down(); await w.mouse.move(r.x + 72, r.y + 32, { steps: 3 }); await w.mouse.up(); await w.waitForTimeout(400);
  ok('크기 조절', (await state()).b.width > a.width);
  await w.click('#bLock'); ok('잠금', await w.evaluate(() => !!document.querySelector('#board.locked'))); await w.click('#bLock');
  await w.screenshot({ path: path.join(out, 'app.png'), omitBackground: true });
  if (process.env.CHECK_SERVER) { // 없는 코드로 물어보기만 하므로 서버에 아무것도 저장하지 않음
    await w.click('#bSet'); await w.click('#bJoin');
    await w.fill('#joinCode', Array.from({ length: 25 }, () => '23456789ABCDEFGH'[Math.random() * 16 | 0]).join('')); await w.click('#joinF button');
    await w.getByText('이 코드의 목록이 없습니다').waitFor({ timeout: 20000 }); ok('동기화 서버 응답', true);
  }
  ok('오류 없음 ' + errors.join(' | '), !errors.length); await app.close();
  ({ app, w } = await open()); ok('다시 켜도 할 일이 남음', await w.getByText('설치 확인용 할 일').count() > 0); await app.close();
})().catch(e => { console.error(e); process.exit(1); });

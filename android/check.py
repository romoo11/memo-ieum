# 가상 안드로이드에 실제 설치 파일을 넣고 앱과 위젯을 눌러 확인합니다. 사용법: python3 check.py <apk>
import base64, re, subprocess, sys, time, random, json
import xml.etree.ElementTree as ET
PK = 'io.github.romoo11.memoieum'
def adb(*a, raw=False, ok=True):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=120)
    if ok and r.returncode: raise SystemExit(f'adb {a}: {r.stderr.decode()} {r.stdout.decode()}')
    return r.stdout if raw else r.stdout.decode(errors='replace')
def sh(c, **k): return adb('shell', c, **k)
def nodes():
    why = ''
    for _ in range(6):
        why = sh('rm -f /sdcard/u.xml; uiautomator dump /sdcard/u.xml 2>&1; echo; cat /sdcard/u.xml 2>/dev/null', ok=False)
        i = why.find('<?xml')
        try: return list(ET.fromstring(why[i:].strip().encode()).iter('node')) if i >= 0 else 1 / 0
        except (ET.ParseError, ZeroDivisionError): time.sleep(2)
    print('화면 읽기 실패:', why[:300], flush=True); return []
def label(n): return (n.get('text') or '') + '|' + (n.get('content-desc') or '')
def find(t, wait=25, pick=None):
    end = time.time() + wait
    while True:
        all_ = nodes()
        slow = [label(n) for n in all_ if "isn't responding" in label(n)]
        if slow:                                                            # 느린 가상 기기의 다른 앱 안내창만 닫음. 메모판이면 실패
            if '메모판' in slow[0]: shot('fail'); raise SystemExit('실패: 메모판이 응답하지 않음')
            print('가상 기기 안내창 닫기:', slow[0], flush=True)
            for n in all_:
                if label(n).startswith('Wait|'): sh('input tap %d %d' % mid(n))
            time.sleep(3); end += 10; continue
        m = [n for n in all_ if re.search(t, label(n)) and (not pick or pick(n))]
        if m: return m[0]
        if time.time() > end: return None
        time.sleep(1)
def mid(n): a = list(map(int, re.findall(r'\d+', n.get('bounds')))); return (a[0] + a[2]) // 2, (a[1] + a[3]) // 2
def box(low=False):                                                       # 글 적는 칸 (low: 가장 아래 칸)
    m = sorted((mid(n)[::-1] for n in nodes() if 'EditText' in n.get('class')))
    if not m: ok('글 적는 칸', False)
    y, x = m[-1 if low else 0]; sh(f'input tap {x} {y}'); time.sleep(1.5)
def tap(t, **k):
    n = find(t, **k)
    if n is None: shot('fail'); print([label(x) for x in nodes()]); raise SystemExit('못 찾음: ' + t)
    sh('input tap %d %d' % mid(n)); time.sleep(1.2)
def shot(name):
    open(name + '.png', 'wb').write(adb('exec-out', 'screencap -p', raw=True))
    subprocess.run(['convert', name + '.png', '-resize', '400x', '-quality', '62', name + '.jpg'], check=True)
    print(f'SHOT {name} ' + base64.b64encode(open(name + '.jpg', 'rb').read()).decode())
def ok(name, v):
    if not v: shot('fail'); print([label(x) for x in nodes()]); print(sh('logcat -d *:S chromium:V AndroidRuntime:E AppWidget:W RemoteViews:W', ok=False)[-5000:]); raise SystemExit('실패: ' + name)
    print('통과:', name, flush=True)
def open_app(): sh(f'am start -W -n {PK}/.MainActivity'); time.sleep(2)
page = 0                                                                   # 위젯이 놓인 홈 화면 쪽 (첫 쪽에 자리가 없으면 다음 쪽에 놓임)
def side(): sh(f'input swipe {w[0]*85//100} {w[1]*45//100} {w[0]*12//100} {w[1]*45//100} 150'); time.sleep(1.2)
def home(rest=2):
    sh('input keyevent HOME'); time.sleep(rest)
    for _ in range(page): side()

sh('settings put global window_animation_scale 0; settings put global transition_animation_scale 0; settings put secure immersive_mode_confirmations confirmed')
adb('install', '-r', sys.argv[1]); sh('logcat -c')
open_app(); time.sleep(6); shot('start')
if int(sh('getprop ro.build.version.sdk')) < 31:                          # 웹 부품이 오래된 휴대폰: 빈 화면 대신 안내가 나와야 함
    ok('오래된 휴대폰에는 업데이트 안내', find('업데이트가 필요합니다') is not None); sys.exit()
ok('앱이 열림', find('화분에 물 주기', wait=60) is not None); time.sleep(2); shot('app')
ok('바탕화면이 비치는 창', re.search(r'SHOW_WALLPAPER', sh(f'dumpsys window windows | grep -A25 {PK}/')) is not None)
box(); sh('input text milk'); sh('input keyevent ENTER'); time.sleep(3); shot('typing')
row = lambda n: 'EditText' not in n.get('class')
ok('엔터로 할 일 추가', find(r'^milk', pick=row, wait=8) is not None)
ok('추가한 뒤 입력칸이 비워짐', not any('EditText' in n.get('class') and 'milk' in label(n) for n in nodes()))
sh('input keyevent BACK') if 'mInputShown=true' in sh('dumpsys input_method') else None
tap(r'^설정\||\|설정$')
w = list(map(int, re.findall(r'\d+', sh('wm size'))))
def scroll_to(t):                                                          # 설정 창을 올려 버튼이 화면 안에 들어오게 함
    for _ in range(25):
        for n in nodes():
            x1, y1, x2, y2 = map(int, re.findall(r'\d+', n.get('bounds')))
            if 'Button' in n.get('class') and re.search(t, label(n)) and y2 - y1 > 60 and w[1] * .48 < y1 and y2 < w[1] * .93: return
        sh(f'input swipe {w[0]//2} {w[1]*88//100} {w[0]//2} {w[1]*76//100} 400'); time.sleep(.8)
    ok('설정에서 찾기: ' + t, False)
scroll_to('홈 화면에 위젯 추가')
tap('홈 화면에 위젯 추가', pick=lambda n: 'Button' in n.get('class'))
shot('pin')
tap(r'(?i)^add( automatically| to home screen)?\|', wait=20); time.sleep(3)
home()
print('위젯 등록:', len(re.findall(r'provider=.*memoieum', sh('dumpsys appwidget'))), flush=True)
while find(r'할 일 \d+개', wait=12) is None and page < 2: side(); page += 1
print('위젯이 놓인 쪽:', page + 1, flush=True)
ok('위젯이 홈 화면에 보임', find(r'할 일 \d+개', wait=10) is not None); ok('위젯에 방금 적은 할 일', find(r'^milk') is not None); shot('widget')
n0 = int(re.search(r'할 일 (\d+)개', label(find(r'할 일 \d+개')))[1])
at = 'input tap %d %d' % mid(find(r'^milk'))
sh(at); time.sleep(1.5); pic = adb('exec-out', 'screencap -p', raw=True); sh(at); time.sleep(25)      # 사람처럼 바로 다시 누름
open('tapped.png', 'wb').write(pic)
ok('다시 누르면 취소', find(r'^milk', wait=3) is not None and find(r'할 일 %d개' % n0, wait=3) is not None); shot('undone')
tap(r'^milk')
end = time.time() + 75
while find(r'^milk', wait=0) is not None and time.time() < end: time.sleep(2)
ok('위젯에서 완료 (앱을 열지 않고)', find(r'할 일 %d개' % (n0 - 1), wait=5) is not None); shot('widget-done')
tap('할 일 추가', pick=lambda n: True); time.sleep(3)
ok('위젯 + 로 입력칸 열림', 'mInputShown=true' in sh('dumpsys input_method')); sh('input text bread'); sh('input keyevent ENTER'); time.sleep(2); home()
ok('적은 할 일이 위젯에 바로 보임', find(r'^bread', wait=10) is not None)
for i in range(4):                                                         # 홈으로 돌아오는 순간 갱신이 빠지지 않는지 되풀이
    tap('할 일 추가', pick=lambda n: True); time.sleep(2); sh(f'input text again{i}'); sh('input keyevent ENTER'); time.sleep(.3 + i * .4); home(.8 if page else 0)
    ok(f'되풀이 {i + 1}: 위젯에 바로 보임', find(rf'^again{i}', wait=12) is not None)
sh(f'am force-stop {PK}'); open_app()
ok('껐다 켜도 남음', find(r'^bread', wait=40, pick=row) is not None)
tap(r'^설정\||\|설정$')
scroll_to('연결 코드 입력')
tap('연결 코드 입력'); time.sleep(1)
if 'mInputShown=true' not in sh('dumpsys input_method'): box(low=True)
sh('input text ' + ''.join(random.choice('23456789ABCDEFGH') for _ in range(25))); sh('input keyevent ENTER')   # 없는 코드라 서버에는 아무것도 저장되지 않음
ok('동기화 서버 응답', find('이 코드의 목록이 없습니다', wait=25) is not None)
ok('앱이 멈춘 기록 없음', 'FATAL EXCEPTION' not in '\n'.join(l for l in sh('logcat -d -b crash', ok=False).splitlines() if True) or PK not in sh('logcat -d -b crash', ok=False))

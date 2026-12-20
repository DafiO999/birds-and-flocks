#!/usr/bin/env python3
"""Project-scoped Xvfb controller for Linux/WSL. Never uses host input."""
import base64
from collections import deque
import fcntl
import hashlib
import json
import os
from pathlib import Path
import re
import secrets
import signal
import subprocess as sp
import sys
import time

PROJECT = Path(base64.b64decode(sys.argv[1]).decode()).resolve()
ACTION = sys.argv[2]
ARGS = json.loads(base64.b64decode(sys.argv[3]).decode())
ART = PROJECT / '.minecraft-qa'
CONFIG = json.loads((ART / 'native-config.json').read_text()) if (ART / 'native-config.json').exists() else {}
BASE = Path(CONFIG.get('infrastructureBase', Path.home() / '.local/share/witchcraft-qa' / hashlib.sha256(str(PROJECT).encode()).hexdigest()[:16]))
BASE.mkdir(parents=True, exist_ok=True, mode=0o700)
ART.mkdir(exist_ok=True)
SHOTS = ART / 'screenshots'
SHOTS.mkdir(exist_ok=True)
MIRROR = Path(CONFIG.get('mirror', BASE / 'project'))
AUTH = BASE / 'Xauthority'
DISPLAY = ':99'
# Optional larger virtual screen, e.g. "screen": "1600x900" for mod page screenshots.
SCREEN = CONFIG.get('screen', '1280x720')
WIDTH, HEIGHT = map(int, SCREEN.split('x'))
ENV = dict(os.environ)
for name in ('DISPLAY', 'WAYLAND_DISPLAY', 'XAUTHORITY', 'PULSE_SERVER', 'JAVA_TOOL_OPTIONS', '_JAVA_OPTIONS', 'JDK_JAVA_OPTIONS', 'GALLIUM_DRIVER', 'LIBGL_ALWAYS_SOFTWARE'):
    ENV.pop(name, None)
ENV.update(DISPLAY=DISPLAY, XAUTHORITY=str(AUTH), GDK_BACKEND='x11', SDL_VIDEODRIVER='x11',
           ALSOFT_DRIVERS='null', XDG_RUNTIME_DIR=str(BASE / 'runtime'),
           GRADLE_USER_HOME=str(Path.home() / '.gradle'), QA_PROJECT=str(PROJECT))
Path(ENV['XDG_RUNTIME_DIR']).mkdir(exist_ok=True, mode=0o700)
# Explicit Linux toolchain: Windows PATH and java.exe can never supply the client.
LOCAL_TOOLS = Path(CONFIG.get('toolsRoot', ART / 'tools'))
ENV['PATH'] = os.pathsep.join((str(LOCAL_TOOLS / 'usr/bin'), '/usr/local/sbin',
                             '/usr/local/bin', '/usr/sbin', '/usr/bin', '/sbin', '/bin'))
local_java = LOCAL_TOOLS / 'usr/lib/jvm/java-21-openjdk'
ENV['JAVA_HOME'] = str(CONFIG.get('javaHome', local_java if (local_java / 'bin/javac').exists()
                       else Path('/usr/bin/javac').resolve().parent.parent))
ENV['PATH'] = ENV['JAVA_HOME'] + '/bin:' + ENV['PATH']
if (LOCAL_TOOLS / 'usr/lib').exists():
    ENV['LD_LIBRARY_PATH'] = str(LOCAL_TOOLS / 'usr/lib')
    ENV['XDG_DATA_DIRS'] = str(LOCAL_TOOLS / 'usr/share') + ':/usr/local/share:/usr/share'
    ENV['XDG_CONFIG_DIRS'] = str(LOCAL_TOOLS / 'etc/xdg') + ':/etc/xdg'
if 'microsoft' not in Path('/proc/sys/kernel/osrelease').read_text().lower():
    ENV['GRADLE_USER_HOME'] = str(BASE / 'gradle')
if (BASE / 'renderer.json').exists():
    ENV.update(json.loads((BASE / 'renderer.json').read_text()))

def run(argv, **kw):
    return sp.run([str(a) for a in argv], env=ENV, check=True, **kw)

def output(argv):
    return run(argv, stdout=sp.PIPE, stderr=sp.PIPE, text=True).stdout.strip()

def identity(pid):
    try:
        # Fields after the closing comm parenthesis start with field 3 (state).
        fields = Path(f'/proc/{pid}/stat').read_text().rsplit(')', 1)[1].split()
        return None if fields[0] == 'Z' else fields[19]
    except (FileNotFoundError, ProcessLookupError):
        return None

def record(name, proc):
    (BASE / (name + '.json')).write_text(json.dumps({'pid': proc.pid, 'birth': identity(proc.pid)}))

def managed(name):
    try:
        data = json.loads((BASE / (name + '.json')).read_text())
        return data['pid'] if data['birth'] and identity(data['pid']) == data['birth'] else None
    except (FileNotFoundError, ValueError):
        return None

def background(name, argv, cwd=None):
    with (ART / (name + '.log')).open('w') as log:
        proc = sp.Popen([str(a) for a in argv], cwd=cwd, env=ENV, stdin=sp.DEVNULL,
                        stdout=log, stderr=sp.STDOUT, start_new_session=True)
    record(name, proc)
    return proc.pid

def display_ready():
    return managed('xvfb') and sp.run(['xdpyinfo'], env=ENV, stdout=sp.DEVNULL, stderr=sp.DEVNULL).returncode == 0

def require_display():
    if not display_ready():
        raise RuntimeError('Managed :99 is unavailable. Run start/doctor; no host-display fallback is allowed.')

def start():
    if display_ready():
        print(f'Reusing managed Xvfb :99 ({SCREEN}).')
        return
    if Path('/tmp/.X11-unix/X99').exists() or Path('/tmp/.X99-lock').exists():
        raise RuntimeError(':99 is occupied or has a stale lock. Inspect its owner; refusing to reuse/kill an unrelated display.')
    AUTH.touch(mode=0o600, exist_ok=True)
    run(['xauth', '-f', AUTH, 'add', DISPLAY, '.', secrets.token_hex(16)])
    background('xvfb', ['Xvfb', DISPLAY, '-screen', '0', SCREEN + 'x24', '-nolisten', 'tcp',
                        '-auth', AUTH, '-noreset', '+extension', 'GLX', '+extension', 'RANDR'])
    for _ in range(100):
        if display_ready():
            background('openbox', ['openbox', '--sm-disable'])
            print(f'Started authenticated Xvfb :99 ({SCREEN}); TCP disabled.')
            return
        time.sleep(.1)
    raise RuntimeError('Xvfb did not start; inspect .minecraft-qa/xvfb.log.')

def doctor(mode='auto'):
    if mode not in ('auto', 'software'):
        raise ValueError('doctor accepts auto or software.')
    require_display()
    lines = ['Display: :99, Xvfb only, Wayland unset', 'GPU device /dev/dxg: ' + str(Path('/dev/dxg').exists()),
             'WSL GPU libraries: ' + str(Path('/usr/lib/wsl/lib').exists()),
             run(['java', '-version'], stdout=sp.PIPE, stderr=sp.STDOUT, text=True).stdout.strip()]
    # Probe natural Mesa, then WSL's GPU-backed D3D12 driver before software fallback.
    probe_env = dict(ENV)
    probe_env.pop('LIBGL_ALWAYS_SOFTWARE', None)
    probe_env.pop('GALLIUM_DRIVER', None)
    result = sp.run(['glxinfo', '-B'], env=probe_env, capture_output=True, text=True)
    lines += ['Automatic renderer probe:', result.stdout, result.stderr]
    selection = {}
    if Path('/dev/dxg').exists():
        gpu_env = dict(probe_env, GALLIUM_DRIVER='d3d12')
        try:
            gpu = sp.run(['glxinfo', '-B'], env=gpu_env, capture_output=True, text=True, timeout=20)
            lines += ['Explicit WSL GPU probe:', gpu.stdout, gpu.stderr]
            gpu_version = re.search(r'OpenGL core profile version string:\s*(\d+)\.(\d+)', gpu.stdout)
            if not gpu.returncode and gpu_version and tuple(map(int, gpu_version.groups())) >= (3, 2) and 'Accelerated: yes' in gpu.stdout:
                result = gpu
                selection = {'GALLIUM_DRIVER': 'd3d12'}
        except sp.TimeoutExpired:
            lines += ['D3D12 probe timed out; using compatible automatic/software renderer.']
    match = re.search(r'OpenGL core profile version string:\s*(\d+)\.(\d+)', result.stdout)
    if mode == 'software' or result.returncode or not match or tuple(map(int, match.groups())) < (3, 2):
        selection = {'LIBGL_ALWAYS_SOFTWARE': '1', 'GALLIUM_DRIVER': 'llvmpipe'}
        ENV.update(selection)
        lines += ['Software fallback:', output(['glxinfo', '-B'])]
    else:
        ENV.pop('LIBGL_ALWAYS_SOFTWARE', None)
        ENV.pop('GALLIUM_DRIVER', None)
        ENV.update(selection)
    (BASE / 'renderer.json').write_text(json.dumps(selection))
    lines += ['Selected renderer environment: ' + json.dumps(selection)]
    report = '\n'.join(lines)
    (ART / 'opengl.txt').write_text(report)
    print(report)
    final = output(['glxinfo', '-B'])
    version = re.search(r'OpenGL core profile version string:\s*(\d+)\.(\d+)', final)
    if not version or tuple(map(int, version.groups())) < (3, 2):
        raise RuntimeError('OpenGL 3.2 core is required. Inspect opengl.txt; keep input isolation while repairing Mesa.')

def sync():
    if managed('client') or client_pids():
        raise RuntimeError('Close the running client before syncing/building; reuse it for interactions meanwhile.')
    MIRROR.mkdir(exist_ok=True)
    assert MIRROR.resolve().is_relative_to(BASE.resolve()) and MIRROR != PROJECT
    excludes = ['.git/', '.gradle/', 'build/', 'run/', 'run-*/', '.minecraft-qa/', '.idea/']
    run(['rsync', '-a', '--delete', *['--exclude=' + x for x in excludes], str(PROJECT) + '/', str(MIRROR) + '/'])
    # A Windows checkout can have CRLF wrapper scripts. Only normalize the Linux copy.
    for relative in ('gradlew', 'ports/universal/gradlew'):
        wrapper = MIRROR / relative
        if wrapper.is_file():
            wrapper.write_bytes(wrapper.read_bytes().replace(b'\r\n', b'\n'))
    print('Synced sources into ' + str(MIRROR))

def gradle_args(args):
    # Run existing project tasks with Linux caches, natives, build and game directories.
    homes = ['-Porg.gradle.java.installations.paths=' + ','.join(CONFIG['javaHomes'])] if CONFIG.get('javaHomes') else []
    project_dir = args[args.index('--project-dir') + 1] if '--project-dir' in args else None
    wrapper = 'ports/universal/gradlew' if project_dir == 'ports/universal' else 'gradlew'
    return ['bash', wrapper, '--no-daemon', '--console=plain', '--max-workers=2', *homes, *args]

def launch():
    require_display()
    if managed('client'):
        print('Reusing client process ' + str(managed('client')))
        return
    if not (BASE / 'renderer.json').exists():
        doctor()
    sync()
    run_dirs = ['run']
    if '--project-dir' in ARGS:
        target = (MIRROR / ARGS[ARGS.index('--project-dir') + 1]).resolve()
        if not target.is_relative_to(MIRROR.resolve()):
            raise RuntimeError('The selected Gradle project must stay inside the source mirror.')
        run_dirs.append(str((target / 'run').relative_to(MIRROR)))
    for run_dir in run_dirs:
        folder = MIRROR / run_dir
        folder.mkdir(parents=True, exist_ok=True)
        options = folder / 'options.txt'
        if not options.exists():
            options.write_text('overrideWidth:1280\noverrideHeight:720\nfullscreen:true\nmaxFps:30\nrenderDistance:4\nsimulationDistance:5\nguiScale:2\nrawMouseInput:false\npauseOnLostFocus:false\nonboardAccessibility:false\nskipMultiplayerWarning:true\n')
    task_args = ARGS or ['runClient']
    task = task_args[0]
    if task not in ('runClient', 'runClientQaHost', 'runClientQaGuest', 'runSorblandsTestWorld', ':particlefxlib:runClient'):
        raise ValueError('launch accepts an existing Gradle client task followed by Gradle arguments.')
    background('client', gradle_args(task_args), cwd=MIRROR)
    (BASE / 'client-task').write_text(task)
    print('Client starting on :99. Log: ' + str(ART / 'client.log'))

def client_pids():
    found = []
    for entry in Path('/proc').iterdir():
        if not entry.name.isdigit():
            continue
        try:
            if entry.stat().st_uid != os.getuid() or entry.joinpath('comm').read_text().strip() != 'java':
                continue
            environ = dict(pair.split(b'=', 1) for pair in entry.joinpath('environ').read_bytes().split(b'\0') if b'=' in pair)
            if environ.get(b'QA_PROJECT') == str(PROJECT).encode() and environ.get(b'DISPLAY') == b':99':
                found.append(int(entry.name))
        except (OSError, ValueError):
            continue
    return found

def process_evidence():
    evidence = []
    for pid in client_pids():
        try:
            environ = dict(pair.split(b'=', 1) for pair in Path(f'/proc/{pid}/environ').read_bytes().split(b'\0') if b'=' in pair)
            fields = ('DISPLAY', 'WAYLAND_DISPLAY', 'XAUTHORITY', 'GALLIUM_DRIVER', 'QA_PROJECT')
            evidence.append({'pid': pid, 'cwd': os.readlink(f'/proc/{pid}/cwd'),
                             'environment': {key: environ.get(key.encode(), b'').decode() for key in fields}})
        except OSError:
            continue
    return evidence

def window(required=True):
    require_display()
    windows = sp.run(['xdotool', 'search', '--onlyvisible', '--class', 'Minecraft'], env=ENV, capture_output=True, text=True)
    for wid in reversed(windows.stdout.split()):
        if output(['xdotool', 'getwindowpid', wid]) in [str(p) for p in client_pids()]:
            return wid
    if required:
        raise RuntimeError('No visible Minecraft window on managed :99 yet. Run wait and inspect client.log.')

def focus():
    wid = window()
    run(['xdotool', 'windowactivate', '--sync', wid])
    run(['xdotool', 'windowfocus', '--sync', wid])
    return wid

def terminate(name, seconds=10):
    pid = managed(name)
    if not pid:
        return
    os.killpg(pid, signal.SIGTERM)
    deadline = time.monotonic() + seconds
    while managed(name) and time.monotonic() < deadline:
        time.sleep(.2)
    if managed(name):
        os.killpg(pid, signal.SIGKILL)

def close():
    orphaned = not managed('client') and bool(client_pids())
    if not orphaned and display_ready() and window(False):
        focus()
        # GLFW receives a normal close request through the virtual WM.
        run(['xdotool', 'key', '--clearmodifiers', 'alt+F4'])
    deadline = time.monotonic() + (0 if orphaned else 45)
    while (managed('client') or client_pids()) and time.monotonic() < deadline:
        time.sleep(.25)
    remaining = client_pids()
    if remaining or managed('client'):
        print('Graceful close timed out; sending TERM to project-tagged Linux processes.')
        for pid in remaining:
            os.kill(pid, signal.SIGTERM)
        terminate('client')
        deadline = time.monotonic() + 10
        while client_pids() and time.monotonic() < deadline:
            time.sleep(.25)
        # A crashed integrated server can spin in chunk unloading after TERM.
        # Revalidate project/display ownership before escalating orphaned JVMs.
        remaining = client_pids()
        if remaining:
            print('Crashed project JVMs ignored TERM; sending KILL to validated project processes.')
            for pid in remaining:
                try:
                    os.kill(pid, signal.SIGKILL)
                except ProcessLookupError:
                    pass
            time.sleep(.5)
    if client_pids():
        raise RuntimeError('Project JVMs still alive; inspect status before stopping display.')
    print('Client stopped. No unrelated processes were targeted.')

def main():
    if ACTION == 'start':
        start()
    elif ACTION == 'doctor':
        doctor(ARGS[0] if ARGS else 'auto')
    elif ACTION == 'sync':
        sync()
    elif ACTION == 'build':
        sync()
        run(gradle_args(ARGS or ['build']), cwd=MIRROR)
    elif ACTION == 'launch':
        launch()
    elif ACTION == 'wait':
        deadline = time.monotonic() + float(ARGS[0] if ARGS else 60)
        while time.monotonic() < deadline:
            if window(False):
                focus()
                print('Minecraft window ready on :99: ' + window())
                return
            if not managed('client'):
                raise RuntimeError('Client exited; inspect .minecraft-qa/client.log.')
            time.sleep(.5)
        raise RuntimeError('No Minecraft window yet; inspect client.log and retry wait.')
    elif ACTION == 'status':
        if ARGS == ['brief']:
            ready = bool(display_ready())
            print(json.dumps({'display': DISPLAY, 'ready': ready,
                              'client': bool(managed('client')), 'jvms': len(client_pids()),
                              'window': bool(window(False)) if ready else False}, separators=(',', ':')))
            return
        print(json.dumps({'display': DISPLAY, 'xvfb': managed('xvfb'), 'openbox': managed('openbox'),
                          'launcher': managed('client'), 'java': client_pids(), 'processes': process_evidence(),
                          'window': window(False) if display_ready() else None,
                          'mirror': str(MIRROR), 'screenshots': str(SHOTS)}, indent=2))
    elif ACTION == 'logs':
        count = max(1, min(int(ARGS[0] if ARGS else 12), 50))
        name = ARGS[1] if len(ARGS) > 1 else 'client'
        if name not in ('client', 'build', 'xvfb', 'openbox'):
            raise ValueError('logs accepts a line count and client/build/xvfb/openbox.')
        path = ART / (name + '.log')
        if not path.exists():
            print('No ' + name + '.log yet.')
            return
        with path.open(errors='replace') as log:
            for line in deque(log, maxlen=count):
                line = line.rstrip('\r\n')
                print(line if len(line) <= 240 else line[:237] + '...')
    elif ACTION == 'shot':
        require_display()
        name = ARGS[0] if ARGS else time.strftime('%Y%m%d-%H%M%S') + '.png'
        if not re.fullmatch(r'[\w .-]+\.png', name):
            raise ValueError('Screenshot name must be a plain filename ending in .png.')
        run(['scrot', '--overwrite', SHOTS / name])
        print(str(SHOTS / name))
    elif ACTION == 'record':
        require_display()
        name = ARGS[0] if ARGS else 'promo-raw.mp4'
        if not re.fullmatch(r'[\w .-]+\.mp4', name):
            raise ValueError('Recording name must be a plain filename ending in .mp4.')
        duration = max(1, min(float(ARGS[1] if len(ARGS) > 1 else 60), 300))
        if managed('recorder'):
            raise RuntimeError('This project already has an active recording.')
        folder = ART / 'promo'
        folder.mkdir(exist_ok=True)
        background('recorder', ['ffmpeg', '-hide_banner', '-loglevel', 'warning', '-y',
                   '-f', 'x11grab', '-framerate', '30', '-video_size', SCREEN,
                   '-draw_mouse', '0', '-i', DISPLAY, '-t', str(duration), '-an',
                   '-c:v', 'libx264', '-preset', 'ultrafast', '-crf', '16',
                   '-pix_fmt', 'yuv420p', str(folder / name)])
        time.sleep(1)
        if not managed('recorder'):
            raise RuntimeError('Recorder exited; inspect .minecraft-qa/recorder.log.')
        (folder / 'go').write_text(str(time.time()))
        print(str(folder / name))
    elif ACTION in ('key', 'type', 'hold', 'move', 'look', 'click'):
        focus()
        if ACTION == 'key':
            run(['xdotool', 'key', '--clearmodifiers', *ARGS])
        elif ACTION == 'type':
            run(['xdotool', 'type', '--clearmodifiers', '--delay', '5', '--', ' '.join(ARGS)])
        elif ACTION == 'hold':
            key, duration = ARGS
            duration = max(0, min(float(duration), 30))
            try:
                run(['xdotool', 'keydown', key])
                time.sleep(duration)
            finally:
                run(['xdotool', 'keyup', key])
        elif ACTION == 'move':
            x, y = map(int, ARGS)
            if not (0 <= x < WIDTH and 0 <= y < HEIGHT):
                raise ValueError(f'Coordinates must be inside the {SCREEN} virtual display.')
            run(['xdotool', 'mousemove', '--sync', x, y])
        elif ACTION == 'look':
            dx, dy = map(int, ARGS[:2])
            steps = int(ARGS[2]) if len(ARGS) > 2 else 10
            steps = max(1, min(steps, 120))
            # Raw mouse input is off in isolated options. Use small, real XTEST deltas.
            for i in range(steps):
                x = round(dx * (i + 1) / steps) - round(dx * i / steps)
                y = round(dy * (i + 1) / steps) - round(dy * i / steps)
                run(['xdotool', 'mousemove_relative', '--', x, y])
                time.sleep(.05)
        else:
            run(['xdotool', 'click', '--clearmodifiers', str(int(ARGS[0] if ARGS else 1))])
    elif ACTION == 'close':
        close()
    elif ACTION == 'stop':
        close()
        terminate('recorder')
        terminate('openbox')
        terminate('xvfb')
        print('Stopped this project virtual display.')

if __name__ == '__main__':
    # Serialize display lifecycle and source mutations across simultaneous agent calls.
    with (BASE / 'controller.lock').open('w') as lock:
        fcntl.flock(lock, fcntl.LOCK_EX)
        try:
            main()
        except (RuntimeError, ValueError, sp.CalledProcessError) as error:
            print(str(error), file=sys.stderr)
            sys.exit(1)

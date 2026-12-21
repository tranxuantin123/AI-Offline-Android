#!/usr/bin/env python3
"""A03 private chat-only gateway. Run in a separate Termux session, never in Bridge."""
import argparse
import contextlib
import getpass
import hmac
import json
import ipaddress
import selectors
import unicodedata
import urllib.parse
import os
import re
from pathlib import Path
import secrets
import signal
import shutil
import socket
import subprocess
import sys
import tempfile
import threading
import time
import urllib.error
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

GATEWAY_HOST, GATEWAY_PORT = '127.0.0.1', 18787
LLAMA_BASE = 'http://127.0.0.1:18788'
OPENAI_URL = 'https://api.openai.com/v1/responses'
MAX_BODY, MAX_REPLY = 32768, 65536
LOCAL_MAX_TOKENS = 256
MAX_STREAM_BYTES = 512 * 1024
INSTRUCTIONS = ('Bạn là trợ lý trò chuyện tiếng Việt hữu ích, tự nhiên và trung thực, trong ứng dụng A XT AI '
                'giúp lập trình trên điện thoại; "mã" thường là mã nguồn. '
                'Hiểu câu sai chính tả hoặc không dấu theo ngữ cảnh lập trình (ví dụ "sữa mã" là "sửa mã"). '
                'Không tự nhận đã hành động, truy cập thiết bị, tệp hay chạy lệnh. '
                'Nếu chưa biết, hãy nói rõ. Không yêu cầu người dùng tiết lộ mật khẩu/mã khóa.')

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None

# Fixed destinations, no environment proxies or redirect forwarding of credentials.
OPENER = urllib.request.build_opener(urllib.request.ProxyHandler({}), NoRedirect())

def send_json(url, payload, key='', timeout=100):
    if url not in (LLAMA_BASE + '/v1/chat/completions', OPENAI_URL):
        raise ValueError('destination not allowed')
    headers = {'Content-Type': 'application/json', 'Accept': 'application/json'}
    if key:
        headers['Authorization'] = 'Bearer ' + key
    request = urllib.request.Request(url, json.dumps(payload, ensure_ascii=False).encode('utf-8'), headers, method='POST')
    with OPENER.open(request, timeout=timeout) as response:
        raw = response.read(MAX_REPLY + 1)
        if len(raw) > MAX_REPLY:
            raise ValueError('upstream response too large')
        return json.loads(raw.decode('utf-8'))

def local_payload(messages, streaming=False):
    # Do not mutate or persist the control suffix in the conversation.
    local_messages = messages[:-1] + [dict(messages[-1], content=messages[-1]['content'] + '\n/no_think')]
    return {'messages': [{'role': 'system', 'content': INSTRUCTIONS + ' Trả lời trực tiếp, ngắn gọn, không trình bày suy nghĩ nội bộ.'}] + local_messages,
            'temperature': 0.7, 'max_tokens': LOCAL_MAX_TOKENS, 'stream': streaming,
            'chat_template_kwargs': {'enable_thinking': False}, 'cache_prompt': True}


def sse_content(lines):
    """Read only final-answer deltas; ignore structured reasoning fields."""
    total = 0
    for raw in lines:
        total += len(raw)
        if total > MAX_STREAM_BYTES or len(raw) > MAX_REPLY:
            raise ValueError('upstream stream too large')
        line = raw.strip()
        if not line.startswith(b'data:'):
            continue
        data = line[5:].strip()
        if data == b'[DONE]':
            return
        chunk = json.loads(data.decode('utf-8'))
        if 'error' in chunk:
            raise ValueError('upstream error')
        choices = chunk.get('choices', [])
        if choices:
            text = choices[0].get('delta', {}).get('content')
            if isinstance(text, str) and text:
                yield text
    raise ValueError('upstream stream incomplete')


def stream_local(payload, key):
    request = urllib.request.Request(LLAMA_BASE + '/v1/chat/completions',
        json.dumps(payload, ensure_ascii=False).encode('utf-8'),
        headers={'Content-Type': 'application/json', 'Accept': 'text/event-stream',
                 'Authorization': 'Bearer ' + key}, method='POST')
    with OPENER.open(request, timeout=100) as response:
        yield from sse_content(iter(lambda: response.readline(MAX_REPLY + 1), b''))


def visible_deltas(deltas):
    """Also suppress raw <think> blocks, even when tags cross chunk boundaries."""
    pending, thinking = '', False
    for delta in deltas:
        pending += delta
        while pending:
            tag = '</think>' if thinking else '<think>'
            pos = pending.find(tag)
            if pos >= 0:
                if not thinking and pos:
                    yield pending[:pos]
                pending = pending[pos + len(tag):]
                thinking = not thinking
                continue
            keep = next((n for n in range(min(len(pending), len(tag)-1), 0, -1)
                         if tag.startswith(pending[-n:])), 0)
            visible = pending[:-keep] if keep else pending
            if not thinking and visible:
                yield visible
            pending = pending[-keep:] if keep else ''
            break
    # Never display a partial reasoning marker or any unfinished reasoning.


def health(key):
    try:
        request = urllib.request.Request(LLAMA_BASE + '/health', headers={'Authorization': 'Bearer ' + key})
        with OPENER.open(request, timeout=2) as response:
            return response.status == 200
    except (OSError, ValueError, urllib.error.URLError):
        return False

def parse_messages(body):
    if not isinstance(body, dict) or set(body) != {'source', 'messages'}:
        raise ValueError('invalid request')
    source, messages = body['source'], body['messages']
    if source not in ('local', 'gpt') or not isinstance(messages, list) or not 1 <= len(messages) <= 7:
        raise ValueError('invalid source or messages')
    if source == 'gpt' and len(messages) != 1:
        raise ValueError('GPT accepts only the current user message')
    cleaned = []
    for msg in messages:
        if not isinstance(msg, dict) or set(msg) != {'role', 'content'} or msg['role'] not in ('user', 'assistant'):
            raise ValueError('invalid role')
        value = msg['content']
        if not isinstance(value, str) or not value.strip() or len(value) > 2000:
            raise ValueError('invalid message')
        cleaned.append({'role': msg['role'], 'content': value})
    if cleaned[-1]['role'] != 'user' or sum(len(m['content']) for m in cleaned) > 10000:
        raise ValueError('invalid conversation')
    return source, cleaned

def text_from_gpt(data):
    parts = []
    for item in data.get('output', []):
        if item.get('type') != 'message':
            continue
        for part in item.get('content', []):
            if part.get('type') == 'output_text' and isinstance(part.get('text'), str):
                parts.append(part['text'])
    return '\n'.join(parts).strip()

RUN_MAX_COMMAND, RUN_MAX_OUTPUT, RUN_MAX_TIMEOUT, RUN_MAX_ENV = 2000, 6000, 1800, 65536

ANSI = re.compile(r'\x1b\[[0-9;?]*[ -/]*[@-~]|\x1b\][^\x07]*\x07|\r(?!\n)')
# Variables that describe one run, not the user's session: never carried to the next command.
ENV_SKIP = re.compile(r'^declare -x (PWD|OLDPWD|SHLVL|_|A05_[A-Z_]*|TERM|COLUMNS|NO_COLOR)(=|$)')

class ShellSession:
    """What the app's terminal keeps between commands (exported variables) and the command now running."""
    def __init__(self):
        self.exports, self.proc, self.stopped = '', None, False
        self.lock = threading.Lock()

    def stop(self):
        # Like Ctrl+C: interrupt the whole process group, then kill it if it is still alive 3 s later.
        with self.lock:
            proc = self.proc
            if proc is None:
                return False
            self.stopped = True
        with contextlib.suppress(OSError):
            os.killpg(proc.pid, signal.SIGINT)
        def force():
            time.sleep(3)
            if proc.poll() is None:
                with contextlib.suppress(OSError):
                    os.killpg(proc.pid, signal.SIGKILL)
        threading.Thread(target=force, daemon=True).start()
        return True

def run_shell(command, timeout, cwd=None, session=None):
    """Run one shell command (non-interactive) from cwd; keep only the tail of its output, report the new cwd
    and carry exported variables in session."""
    session = session or ShellSession()
    start = time.monotonic()
    home = str(Path.home())
    workdir = cwd if isinstance(cwd, str) and os.path.isabs(cwd) and os.path.isdir(cwd) else home
    state = tempfile.mkdtemp(prefix='a05run')
    files = {k: os.path.join(state, k) for k in ('cwd', 'env_in', 'env_out')}
    with open(files['env_in'], 'w', encoding='utf-8') as f:
        f.write(session.exports)
    script = ('[ -s "$A05_ENV_IN" ] && . "$A05_ENV_IN"; ' + command +
              '\n__a05_rc=$?; printf %s "$PWD" > "$A05_CWD_FILE"; export -p > "$A05_ENV_OUT"; exit $__a05_rc')
    env = dict(os.environ, A05_CWD_FILE=files['cwd'], A05_ENV_IN=files['env_in'], A05_ENV_OUT=files['env_out'],
               TERM='dumb', COLUMNS='80', NO_COLOR='1')
    proc = subprocess.Popen(['bash', '-c', script], cwd=workdir, stdin=subprocess.DEVNULL, env=env,
                            stdout=subprocess.PIPE, stderr=subprocess.STDOUT, start_new_session=True)
    with session.lock:
        session.proc, session.stopped = proc, False
    buf = bytearray()
    def pump():
        for chunk in iter(lambda: proc.stdout.read(4096), b''):
            buf.extend(chunk)
            if len(buf) > 4 * RUN_MAX_OUTPUT:
                del buf[:-2 * RUN_MAX_OUTPUT]
    reader = threading.Thread(target=pump, daemon=True); reader.start()
    timed_out = False
    try:
        proc.wait(timeout=timeout)
    except subprocess.TimeoutExpired:
        timed_out = True
        with contextlib.suppress(OSError):
            os.killpg(proc.pid, signal.SIGKILL)
        proc.wait()
    with session.lock:
        session.proc, stopped = None, session.stopped
    reader.join(3)
    if not reader.is_alive():
        proc.stdout.close()
    def read(name):
        try:
            with open(files[name], encoding='utf-8', errors='replace') as f:
                return f.read()
        except OSError:
            return None
    new_cwd = (read('cwd') or '').strip() or workdir
    exported = read('env_out')
    if exported is not None:  # None when the command ended the shell itself (exit, stop): keep the old variables.
        kept = '\n'.join(l for l in exported.splitlines() if l.startswith('declare -x ') and not ENV_SKIP.match(l))
        if len(kept) <= RUN_MAX_ENV:
            session.exports = kept
    shutil.rmtree(state, ignore_errors=True)
    text = ANSI.sub('', bytes(buf).decode('utf-8', 'replace'))
    if len(text) > RUN_MAX_OUTPUT:
        text = '…(đã cắt phần đầu)\n' + text[-RUN_MAX_OUTPUT:]
    return {'ok': True, 'exit': proc.returncode, 'output': text, 'timed_out': timed_out, 'stopped': stopped,
            'ms': int((time.monotonic() - start) * 1000), 'cwd': new_cwd, 'home': home}

FS_MAX_FILE, FS_MAX_BODY, FS_MAX_ENTRIES = 1_000_000, 6_000_000, 500
FS_PATHS = ('/fs/list', '/fs/read', '/fs/write', '/fs/search', '/fs/mkdir')
FS_SKIP_DIRS = {'node_modules', 'build', 'dist', '__pycache__', 'venv', 'site-packages', 'Android', 'DCIM'}
FS_SEARCH_FILES, FS_SEARCH_HITS, FS_SEARCH_SECONDS = 3000, 40, 8.0

class FsConflict(Exception):
    pass

class LocalFiles:
    """Project files for the app: only inside the Termux home and the phone's shared storage. Every write is backed up."""
    def __init__(self, home=None, extra_roots=('/storage/emulated/0',), backup_dir=None):
        self.home = os.path.realpath(home or str(Path.home()))
        self.roots = [self.home] + [os.path.realpath(r) for r in extra_roots if os.path.isdir(r)]
        self.backup_dir = backup_dir or os.path.join(self.home, '.a03', 'backups')

    def resolve(self, path):
        if not isinstance(path, str) or not path or len(path) > 1024 or '\x00' in path:
            raise ValueError('invalid path')
        if path == '~' or path.startswith('~/'):
            path = self.home + path[1:]
        elif not os.path.isabs(path):
            path = os.path.join(self.home, path)
        real = os.path.realpath(path)
        if not any(real == r or real.startswith(r + os.sep) for r in self.roots):
            raise PermissionError('outside_root')
        return real

    @staticmethod
    def sha(data):
        import hashlib
        return hashlib.sha256(data).hexdigest()

    def list(self, body):
        path = self.resolve(body.get('path') or '~')
        if not os.path.exists(path):
            raise FileNotFoundError(path)
        if not os.path.isdir(path):
            raise NotADirectoryError(path)
        entries = []
        with os.scandir(path) as it:
            for e in it:
                with contextlib.suppress(OSError):
                    is_dir = e.is_dir()
                    entries.append({'name': e.name, 'dir': is_dir, 'size': 0 if is_dir else e.stat().st_size})
        entries.sort(key=lambda x: (not x['dir'], x['name'].lower()))
        return {'ok': True, 'path': path, 'home': self.home, 'truncated': len(entries) > FS_MAX_ENTRIES, 'entries': entries[:FS_MAX_ENTRIES]}

    def read(self, body):
        path = self.resolve(body.get('path'))
        size = os.path.getsize(path)
        if os.path.isdir(path):
            raise IsADirectoryError(path)
        if size > FS_MAX_FILE:
            return {'ok': True, 'path': path, 'size': size, 'too_large': True, 'binary': False, 'text': None, 'sha': ''}
        with open(path, 'rb') as f:
            data = f.read()
        binary = b'\x00' in data[:8000]
        text = None
        if not binary:
            try:
                text = data.decode('utf-8')
            except UnicodeDecodeError:
                binary = True
        return {'ok': True, 'path': path, 'size': size, 'too_large': False, 'binary': binary, 'text': text, 'sha': self.sha(data)}

    @staticmethod
    def fold(text):
        import unicodedata
        return ''.join(c for c in unicodedata.normalize('NFD', text.lower()) if not unicodedata.combining(c)).replace('đ', 'd')

    def search(self, body):
        """File names and text lines under a folder containing the query (case and Vietnamese marks ignored).
        Skips hidden and build folders, links, binary files and files over the read limit; bounded in files, hits and time."""
        root, query = self.resolve(body.get('path') or '~'), body.get('query')
        if not isinstance(query, str) or not 1 <= len(query.strip()) <= 200:
            raise ValueError('invalid query')
        if not os.path.exists(root):
            raise FileNotFoundError(root)
        if not os.path.isdir(root):
            raise NotADirectoryError(root)
        q = self.fold(query.strip())
        names, hits, scanned, truncated = [], [], 0, False
        deadline = time.monotonic() + FS_SEARCH_SECONDS
        for folder, dirs, files in os.walk(root):
            dirs[:] = sorted(d for d in dirs if not d.startswith('.') and d not in FS_SKIP_DIRS)
            for name in sorted(files):
                if scanned >= FS_SEARCH_FILES or time.monotonic() > deadline:
                    truncated = True
                    break
                full = os.path.join(folder, name)
                if q in self.fold(name) and len(names) < FS_SEARCH_HITS:
                    names.append(full)
                if len(hits) >= FS_SEARCH_HITS or name.startswith('.') or os.path.islink(full):
                    continue
                try:
                    if os.path.getsize(full) > FS_MAX_FILE:
                        continue
                    with open(full, 'rb') as f:
                        data = f.read()
                except OSError:
                    continue
                scanned += 1
                if b'\x00' in data[:8000]:
                    continue
                for number, line in enumerate(data.decode('utf-8', 'replace').splitlines(), 1):
                    if q in self.fold(line):
                        hits.append({'path': full, 'line': number, 'text': line.strip()[:200]})
                        if len(hits) >= FS_SEARCH_HITS:
                            break
            if truncated:
                break
        return {'ok': True, 'path': root, 'names': names, 'hits': hits, 'truncated': truncated or len(hits) >= FS_SEARCH_HITS}

    def mkdir(self, body):
        root = self.resolve(body.get('root'))
        relative = body.get('path')
        if not isinstance(relative, str) or not relative or len(relative) > 512 or os.path.isabs(relative):
            raise ValueError('invalid directory')
        parts = relative.split('/')
        if any(p in ('', '.', '..') or '\\x00' in p for p in parts):
            raise ValueError('invalid directory')
        path = os.path.join(root, *parts)
        if os.path.realpath(path) != path:
            raise PermissionError('symlink')
        if not os.path.isdir(root):
            raise NotADirectoryError(root)
        if os.path.lexists(path):
            raise FsConflict()
        try:
            os.mkdir(path, 0o700)
        except FileExistsError:
            raise FsConflict()
        return {'ok': True, 'path': path}

    def write(self, body):
        path, text, expected = self.resolve(body.get('path')), body.get('text'), body.get('sha')
        if not isinstance(text, str) or len(text) > FS_MAX_FILE or not isinstance(expected, str):
            raise ValueError('invalid write')
        if os.path.isdir(path):
            raise IsADirectoryError(path)
        exists = os.path.exists(path)
        backup = ''
        if exists:
            with open(path, 'rb') as f:
                old = f.read()
            # Written elsewhere since the app read it: do not overwrite someone else's change.
            if self.sha(old) != expected:
                raise FsConflict()
            root = next(r for r in self.roots if path == r or path.startswith(r + os.sep))
            stamp = time.strftime('%Y%m%d-%H%M%S')
            backup = os.path.join(self.backup_dir, stamp, os.path.basename(root) + path[len(root):])
            n = 1
            while os.path.exists(backup):  # two saves in the same second keep both old versions
                backup = os.path.join(self.backup_dir, stamp + '-' + str(n), os.path.basename(root) + path[len(root):]); n += 1
            os.makedirs(os.path.dirname(backup), mode=0o700, exist_ok=True)
            shutil.copy2(path, backup)
        elif expected:
            raise FsConflict()
        if not os.path.isdir(os.path.dirname(path)):
            raise FileNotFoundError(os.path.dirname(path))
        data = text.encode('utf-8')
        fd, tmp = tempfile.mkstemp(dir=os.path.dirname(path), prefix='.a05w')
        try:
            with os.fdopen(fd, 'wb') as f:
                f.write(data)
            if exists:
                with contextlib.suppress(OSError):
                    shutil.copymode(path, tmp)
            os.replace(tmp, path)
        except BaseException:
            with contextlib.suppress(OSError):
                os.unlink(tmp)
            raise
        print('A05_WRITE: ' + path + (' (sao lưu: ' + backup + ')' if backup else ' (tệp mới)'), flush=True)
        return {'ok': True, 'path': path, 'sha': self.sha(data), 'backup': backup}

class RunDisabled(Exception):
    pass

class RunBusy(Exception):
    pass


# Agent Reach v1.6.2: only public, read-only actions. No shell, browser, login,
# management commands, paid backends, attachments, history or project files.
REACH_BACKENDS = {('web', 'search'): 'exa', ('github', 'search'): 'github-api',
                  ('github', 'read'): 'github-api', ('youtube', 'search'): 'yt-dlp',
                  ('youtube', 'read'): 'yt-dlp', ('youtube', 'subtitle'): 'yt-dlp'}
REACH_ERROR_CODES = {'NEED_SETUP', 'NEED_LOGIN', 'UPSTREAM_BROKEN', 'TIMEOUT',
                     'RATE_LIMITED', 'PLATFORM_BLOCKED', 'NOT_FOUND', 'BAD_INPUT', 'BUSY'}
REACH_DEADLINE = 30
REACH_MAX_OUTPUT = 1024 * 1024

def reach_request(body):
    if not isinstance(body, dict) or set(body) != {'channel', 'action', 'target'}:
        raise ValueError('invalid reach request')
    channel, action, target = (body[k] for k in ('channel', 'action', 'target'))
    if not all(isinstance(v, str) for v in (channel, action, target)) or (channel, action) not in REACH_BACKENDS:
        raise ValueError('invalid reach action')
    if not 1 <= len(target) <= 120 or target != target.strip():
        raise ValueError('invalid reach target')
    if action == 'search':
        # Explicit short public topic, not a URL, email, code, shell argument or file.
        folded = ''.join(c for c in unicodedata.normalize('NFD', target.lower().replace('đ', 'd'))
                         if not unicodedata.combining(c))
        if (not target[0].isalnum() or any(not (c.isalnum() or unicodedata.category(c).startswith('M')
                or c in ' .+#_-') for c in target)
                or re.search(r'\b(?:password|mat khau|api[ _-]?key|token|secret|bearer|authorization|otp|cccd|private|bi mat)\b', folded)
                or any(len(word) > 32 for word in target.split())):
            raise ValueError('invalid public topic')
    elif channel == 'github':
        if not re.fullmatch(r'[A-Za-z0-9][A-Za-z0-9-]{0,38}/[A-Za-z0-9_.-]{1,80}', target) or target.split('/')[1] in ('.', '..'):
            raise ValueError('invalid public repository')
    elif not re.fullmatch(r'[A-Za-z0-9_-]{11}', target):
        raise ValueError('invalid video id')
    return channel, action, target

def reach_args(executable, channel, action, target):
    args = [str(executable), channel, action, '--backend', REACH_BACKENDS[channel, action],
            '--timeout', '20']
    if action == 'search':
        args += ['--limit', '3']
    if action == 'subtitle':
        args += ['--lang', 'vi,en,en-orig']
    return args + ['--', target]

def reach_text(value, cap):
    if not isinstance(value, str):
        return ''
    # Remote content is display-only, not commands or markup.
    return ' '.join(''.join(c if c not in '[]()<>*\x60' and not unicodedata.category(c).startswith('C')
                            else ' ' for c in value[:cap * 4]).split())[:cap]

def reach_url(value, channel):
    if not isinstance(value, str) or len(value) > 500:
        return ''
    if channel == 'youtube' and re.fullmatch(r'[A-Za-z0-9_-]{11}', value):
        return 'https://www.youtube.com/watch?v=' + value
    if any(c.isspace() or c in '[]()<>\\\x60' or unicodedata.category(c).startswith('C') for c in value):
        return ''
    try:
        u = urllib.parse.urlsplit(value)
        host = u.hostname or ''
        if u.scheme != 'https' or u.username or u.password or u.port not in (None, 443) or '.' not in host:
            return ''
        if host.endswith(('.local', '.internal', '.localhost', '.test', '.invalid')) or host == 'localhost':
            return ''
        try:
            ipaddress.ip_address(host)
            return ''
        except ValueError:
            pass
        if not re.fullmatch(r'[a-zA-Z0-9.-]+', host) or re.fullmatch(r'[0-9.]+', host):
            return ''
        if channel == 'github' and host not in ('github.com', 'www.github.com'):
            return ''
        if channel == 'youtube':
            if host in ('youtube.com', 'www.youtube.com', 'm.youtube.com') and u.path == '/watch':
                video = urllib.parse.parse_qs(u.query).get('v', [''])[0]
            elif host == 'youtu.be':
                video = u.path.strip('/')
            else:
                return ''
            return 'https://www.youtube.com/watch?v=' + video if re.fullmatch(r'[A-Za-z0-9_-]{11}', video) else ''
        # Strip query/fragment from non-video links (may carry tracking or credentials).
        return urllib.parse.urlunsplit(('https', host, u.path, '', ''))
    except ValueError:
        return ''

def reach_result(data, channel, action):
    if not isinstance(data, dict) or data.get('schema_version') != 1 or data.get('channel') != channel or data.get('action') != action:
        return {'ok': False, 'error': 'UPSTREAM_BROKEN'}
    if data.get('ok') is not True:
        error = data.get('error')
        code = error.get('code') if isinstance(error, dict) else None
        return {'ok': False, 'error': code if isinstance(code, str) and code in REACH_ERROR_CODES else 'UPSTREAM_BROKEN'}
    if data.get('backend') != REACH_BACKENDS[channel, action] or not isinstance(data.get('items'), list):
        return {'ok': False, 'error': 'UPSTREAM_BROKEN'}
    items = []
    for item in data['items'][:3]:
        if not isinstance(item, dict):
            continue
        url = reach_url(item.get('url'), channel)
        title = reach_text(item.get('title'), 110)
        extract = reach_text(item.get('text'), 2500 if action == 'subtitle' else 700)
        if url and (title or extract):
            items.append({'title': title or 'Nguồn công khai', 'url': url, 'text': extract})
    return {'ok': True, 'items': items}

def reach_environment(root, executable):
    home = root / 'home'
    tmp = home / 'tmp'
    home.mkdir(mode=0o700, parents=True, exist_ok=True)
    tmp.mkdir(mode=0o700, exist_ok=True)
    # No inherited API keys, git credentials, cookies, proxies, PYTHONPATH or browser profiles.
    return {'HOME': str(home), 'XDG_CONFIG_HOME': str(home / 'config'),
            'XDG_CACHE_HOME': str(home / 'cache'), 'XDG_STATE_HOME': str(home / 'state'),
            'XDG_DATA_HOME': str(home / 'data'), 'TMPDIR': str(tmp),
            'PATH': str(executable.parent) + os.pathsep + str(Path(sys.base_prefix) / 'bin'),
            'LANG': 'C.UTF-8', 'PYTHONUTF8': '1', 'PYTHONNOUSERSITE': '1',
            'GH_TELEMETRY': 'false', 'DO_NOT_TRACK': 'true'}

def reach_process(args, env, cwd, timeout=REACH_DEADLINE):
    # Bound wall time and output even if a child misbehaves. Kill its process group
    # on timeout, oversized output or early return, including yt-dlp subprocesses.
    process = subprocess.Popen(args, stdin=subprocess.DEVNULL, stdout=subprocess.PIPE,
                               stderr=subprocess.DEVNULL, env=env, cwd=cwd, start_new_session=True)
    deadline = time.monotonic() + timeout
    output = bytearray()
    try:
        with selectors.DefaultSelector() as sel:
            sel.register(process.stdout, selectors.EVENT_READ)
            while True:
                remaining = deadline - time.monotonic()
                if remaining <= 0 or not sel.select(remaining):
                    raise TimeoutError()
                chunk = os.read(process.stdout.fileno(), 65536)
                if not chunk:
                    break
                output.extend(chunk)
                if len(output) > REACH_MAX_OUTPUT:
                    raise ValueError('reach output too large')
        process.wait(timeout=max(0.01, deadline - time.monotonic()))
        return json.loads(output.decode('utf-8'))
    finally:
        # The group is exclusive to this request; never terminate the gateway or model.
        with contextlib.suppress(ProcessLookupError, PermissionError):
            os.killpg(process.pid, signal.SIGKILL)
        process.stdout.close()
        with contextlib.suppress(subprocess.TimeoutExpired):
            process.wait(timeout=1)

def reach_root():
    return Path.home() / '.axt-agent-reach' / 'v1.6.2'

def reach_installed():
    root = reach_root()
    executable = root / 'venv' / 'bin' / 'agent-reach'
    return (root / 'installed').is_file() and executable.is_file() and os.access(executable, os.X_OK)

def run_reach(channel, action, target):
    root = reach_root()
    executable = root / 'venv' / 'bin' / 'agent-reach'
    if not reach_installed():
        return {'ok': False, 'error': 'NEED_SETUP'}
    try:
        env = reach_environment(root, executable)
        data = reach_process(reach_args(executable, channel, action, target), env, env['HOME'])
        return reach_result(data, channel, action)
    except (TimeoutError, subprocess.TimeoutExpired):
        return {'ok': False, 'error': 'TIMEOUT'}
    except (OSError, ValueError, UnicodeError):
        return {'ok': False, 'error': 'UPSTREAM_BROKEN'}

class Gateway:
    def __init__(self, token, local_key='', local_ready=lambda: False, gpt_key='', gpt_model='gpt-6.1-terra', limit=20, transport=send_json, stream_transport=stream_local, pair_window=0, allow_run=False, runner=run_shell, reach_runner=run_reach):
        self.token, self.local_key, self.local_ready = token, local_key, local_ready
        # Auto-pairing: hand the token to the first app that asks within pair_window seconds of start, once.
        self.pair_until, self.paired = time.monotonic() + pair_window, False
        self.gpt_key, self.gpt_model, self.limit, self.transport = gpt_key, gpt_model, limit, transport
        self.stream_transport = stream_transport
        self.gpt_calls = 0
        self.lock = threading.Lock()
        self.allow_run, self.runner, self.run_lock = allow_run, runner, threading.Lock()
        self.reach_runner, self.reach_lock = reach_runner, threading.Lock()
        self.shell = ShellSession()
        self.files = LocalFiles()

    def pair(self):
        with self.lock:
            if self.paired or time.monotonic() > self.pair_until:
                return None
            self.paired = True
            return self.token

    def release_pair(self):
        # The app hung up before receiving the token: let it ask again within the window.
        with self.lock:
            self.paired = False

    def status(self):
        return {'ok': True, 'local_ready': bool(self.local_key and self.local_ready()), 'gpt_configured': bool(self.gpt_key), 'run_enabled': self.allow_run, 'reach_installed': reach_installed()}

    def run(self, body):
        # Off unless Termux started the gateway with --allow-run; the app confirms every command.
        if not self.allow_run:
            raise RunDisabled()
        command, timeout, cwd = body.get('command'), body.get('timeout', 60), body.get('cwd')
        if not isinstance(command, str) or not command.strip() or len(command) > RUN_MAX_COMMAND or '\x00' in command:
            raise ValueError('invalid command')
        if not isinstance(timeout, int) or isinstance(timeout, bool) or not 1 <= timeout <= RUN_MAX_TIMEOUT:
            raise ValueError('invalid timeout')
        if cwd is not None and (not isinstance(cwd, str) or len(cwd) > 1024 or '\x00' in cwd):
            raise ValueError('invalid cwd')
        if not self.run_lock.acquire(blocking=False):
            raise RunBusy()
        try:
            print('A05_RUN: ' + command.replace('\n', ' ; ')[:200], flush=True)
            return self.runner(command, timeout, cwd, self.shell)
        finally:
            self.run_lock.release()

    def reach(self, body):
        if not self.allow_run:
            return {'ok': False, 'error': 'RUN_DISABLED'}
        channel, action, target = reach_request(body)
        if not self.reach_lock.acquire(blocking=False):
            return {'ok': False, 'error': 'BUSY'}
        try:
            return self.reach_runner(channel, action, target)
        finally:
            self.reach_lock.release()

    def fs(self, path, body):
        # Same switch as commands: files are reachable only when Termux started the gateway with --allow-run.
        if not self.allow_run:
            raise RunDisabled()
        return {'/fs/list': self.files.list, '/fs/read': self.files.read, '/fs/write': self.files.write,
                '/fs/search': self.files.search, '/fs/mkdir': self.files.mkdir}[path](body)

    def stop_run(self):
        if not self.allow_run:
            raise RunDisabled()
        stopped = self.shell.stop()
        if stopped:
            print('A05_RUN_STOP', flush=True)
        return {'ok': True, 'stopped': stopped}

    def chat(self, body):
        source, messages = parse_messages(body)
        if not self.lock.acquire(blocking=False):
            return {'ok': False, 'error': 'busy'}
        try:
            if source == 'local':
                if not self.local_key or not self.local_ready():
                    return {'ok': False, 'error': 'local_unavailable'}
                payload = local_payload(messages)
                started = time.monotonic()
                print('A03_LOCAL_CHAT_START', flush=True)
                try:
                    data = self.transport(LLAMA_BASE + '/v1/chat/completions', payload, self.local_key)
                    text = data['choices'][0]['message']['content']
                finally:
                    print('A03_LOCAL_CHAT_END_SECONDS=%.1f' % (time.monotonic() - started), flush=True)
            else:
                if not self.gpt_key:
                    return {'ok': False, 'error': 'gpt_unconfigured'}
                if self.gpt_calls >= self.limit:
                    return {'ok': False, 'error': 'gpt_limit'}
                self.gpt_calls += 1  # Count attempts; never retry a paid request automatically.
                payload = {'model': self.gpt_model, 'instructions': INSTRUCTIONS, 'input': messages[0]['content'],
                           'store': False, 'max_output_tokens': 768, 'tools': []}
                if self.gpt_model.startswith('gpt-6'):
                    payload['reasoning'] = {'effort': 'none'}
                text = text_from_gpt(self.transport(OPENAI_URL, payload, self.gpt_key))
            if not isinstance(text, str) or not text.strip():
                return {'ok': False, 'error': 'empty_response'}
            return {'ok': True, 'text': text.strip()[:8000]}
        except (OSError, ValueError, TypeError, KeyError, IndexError, AttributeError, urllib.error.URLError):
            # Never print input, API key, upstream bodies, or stack traces with secrets.
            return {'ok': False, 'error': 'model_error'}
        finally:
            self.lock.release()

    def chat_stream(self, body, emit):
        source, messages = parse_messages(body)
        if source != 'local':
            return {'ok': False, 'error': 'invalid_request'}
        if not self.lock.acquire(blocking=False):
            return {'ok': False, 'error': 'busy'}
        started = None
        try:
            if not self.local_key or not self.local_ready():
                return {'ok': False, 'error': 'local_unavailable'}
            started = time.monotonic()
            print('A03_LOCAL_CHAT_START', flush=True)
            total = ''
            with contextlib.closing(self.stream_transport(local_payload(messages, streaming=True), self.local_key)) as chunks:
                for delta in visible_deltas(chunks):
                    delta = delta[:8000 - len(total)]
                    if not delta:
                        break
                    if not total.strip() and delta.strip():
                        print('A03_FIRST_TEXT_SECONDS=%.1f' % (time.monotonic() - started), flush=True)
                    total += delta
                    emit({'delta': delta})
                    if len(total) >= 8000:
                        break
            if not total.strip():
                return {'ok': False, 'error': 'empty_response'}
            return {'ok': True, 'text': total.strip()}
        except (OSError, ValueError, TypeError, KeyError, IndexError, AttributeError, urllib.error.URLError):
            return {'ok': False, 'error': 'model_error'}
        finally:
            if started is not None:
                print('A03_LOCAL_CHAT_END_SECONDS=%.1f' % (time.monotonic() - started), flush=True)
            self.lock.release()

def handler_for(gateway):
    class Handler(BaseHTTPRequestHandler):
        def log_message(self, *args):
            pass
        def setup(self):
            super().setup()
            self.connection.settimeout(10)
        def reply(self, code, body):
            data = json.dumps(body, ensure_ascii=False).encode('utf-8')
            self.send_response(code)
            self.send_header('Content-Type', 'application/json; charset=utf-8')
            self.send_header('Content-Length', str(len(data)))
            self.send_header('Cache-Control', 'no-store')
            self.send_header('Connection', 'close')
            self.end_headers()
            try:
                self.wfile.write(data)
                return True
            except (BrokenPipeError, ConnectionResetError):
                return False  # Client gave up (e.g. timed out); nothing to report.
        def authenticated(self):
            supplied = self.headers.get('Authorization', '')
            return (self.headers.get('Host') in ('127.0.0.1', '127.0.0.1:' + str(self.server.server_port))
                    and hmac.compare_digest(supplied, 'Bearer ' + gateway.token))
        def do_GET(self):
            if not self.authenticated():
                return self.reply(401, {'ok': False, 'error': 'unauthorized'})
            if self.path == '/status':
                return self.reply(200, gateway.status())
            return self.reply(404, {'ok': False, 'error': 'not_found'})
        def do_POST(self):
            if self.path == '/pair':
                if self.headers.get('Host') not in ('127.0.0.1', '127.0.0.1:' + str(self.server.server_port)):
                    return self.reply(401, {'ok': False, 'error': 'unauthorized'})
                token = gateway.pair()
                if not token:
                    return self.reply(403, {'ok': False, 'error': 'pair_closed'})
                if not self.reply(200, {'ok': True, 'token': token}):
                    return gateway.release_pair()
                print('A05_AUTO_PAIRED — ứng dụng đã tự ghép nối', flush=True)
                return None
            if not self.authenticated():
                return self.reply(401, {'ok': False, 'error': 'unauthorized'})
            if self.path not in ('/chat', '/chat-stream', '/run', '/run-stop', '/reach') + FS_PATHS:
                return self.reply(404, {'ok': False, 'error': 'not_found'})
            try:
                if self.headers.get('Transfer-Encoding') or self.headers.get_content_type() != 'application/json':
                    raise ValueError('invalid encoding')
                length = int(self.headers.get('Content-Length', '0'))
                if not 1 <= length <= (FS_MAX_BODY if self.path == '/fs/write' else MAX_BODY):
                    raise ValueError('invalid length')
                raw = self.rfile.read(length)
                if len(raw) != length:
                    raise ValueError('truncated')
                body = json.loads(raw.decode('utf-8'))
                if self.path == '/reach':
                    return self.reply(200, gateway.reach(body))
                if self.path in ('/run', '/run-stop') + FS_PATHS:
                    if not isinstance(body, dict):
                        raise ValueError('invalid body')
                    try:
                        if self.path in FS_PATHS:
                            return self.reply(200, gateway.fs(self.path, body))
                        return self.reply(200, gateway.run(body) if self.path == '/run' else gateway.stop_run())
                    except RunDisabled:
                        return self.reply(403, {'ok': False, 'error': 'run_disabled'})
                    except RunBusy:
                        return self.reply(409, {'ok': False, 'error': 'run_busy'})
                    except FsConflict:
                        return self.reply(409, {'ok': False, 'error': 'changed'})
                    except PermissionError:
                        return self.reply(403, {'ok': False, 'error': 'outside_root'})
                    except FileNotFoundError:
                        return self.reply(404, {'ok': False, 'error': 'no_such_path'})
                    except (IsADirectoryError, NotADirectoryError):
                        return self.reply(400, {'ok': False, 'error': 'wrong_type'})
                if self.path == '/chat-stream':
                    source, _ = parse_messages(body)
                    if source != 'local':
                        raise ValueError('local stream only')
                    self.send_response(200)
                    self.send_header('Content-Type', 'application/x-ndjson; charset=utf-8')
                    self.send_header('Cache-Control', 'no-store')
                    self.send_header('Connection', 'close')
                    self.end_headers()
                    def emit(frame):
                        self.wfile.write(json.dumps(frame, ensure_ascii=False).encode('utf-8') + b'\n')
                        self.wfile.flush()
                    try:
                        emit(gateway.chat_stream(body, emit))
                    except OSError:
                        pass  # Closed client; never dump prompt or credentials.
                else:
                    self.reply(200, gateway.chat(body))
            except (ValueError, UnicodeError, TimeoutError):
                self.reply(400, {'ok': False, 'error': 'invalid_request'})
    return Handler

def port_busy(port):
    """True when something listens on the port. Sockets left in TIME_WAIT by a stopped server do not count."""
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as probe:
        probe.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        try:
            probe.bind(('127.0.0.1', port))
            return False
        except OSError:
            return True


def leftover_models(port):
    """PIDs of this user's llama-server processes that an earlier gateway started on the port (key file in an a03-llama- folder)."""
    pids = []
    with contextlib.suppress(OSError):
        for entry in os.listdir('/proc'):
            if not entry.isdigit() or int(entry) == os.getpid():
                continue
            try:
                if os.stat('/proc/' + entry).st_uid != os.getuid():
                    continue
                with open('/proc/' + entry + '/cmdline', 'rb') as f:
                    argv = [a.decode('utf-8', 'replace') for a in f.read().split(b'\0') if a]
            except OSError:
                continue
            ours = any(os.path.basename(a).startswith('llama-server') for a in argv[:2])
            on_port = '--port' in argv and argv.index('--port') + 1 < len(argv) and argv[argv.index('--port') + 1] == str(port)
            if ours and on_port and any('a03-llama-' in a for a in argv):
                pids.append(int(entry))
    return pids


def free_model_port(port, wait=10.0):
    """Make the model port usable: stop a model server left over from an earlier gateway, then wait for the port."""
    if not port_busy(port):
        return True
    pids = leftover_models(port)
    if pids:
        print('A05_CLEANUP: dừng model cũ còn sót (pid ' + ', '.join(map(str, pids)) + ')', flush=True)
    for pid in pids:
        with contextlib.suppress(OSError):
            os.kill(pid, signal.SIGTERM)
    deadline = time.monotonic() + wait
    while time.monotonic() < deadline:
        if not port_busy(port):
            return True
        time.sleep(0.5)
    for pid in leftover_models(port):
        with contextlib.suppress(OSError):
            os.kill(pid, signal.SIGKILL)
    time.sleep(1)
    return not port_busy(port)


@contextlib.contextmanager
def local_model(args):
    if not args.model:
        yield '', lambda: False
        return
    model = Path(args.model).expanduser().resolve(strict=True)
    if not model.is_file() or model.suffix.lower() != '.gguf':
        raise ValueError('Đường dẫn phải là tệp GGUF hợp lệ.')
    executable = shutil.which(args.llama_server)
    if not executable:
        raise ValueError('Chưa có llama-server. Cần runtime llama.cpp tương thích Termux, không tự cài thêm gói.')
    # Do not start or contact a model on a port another program holds; only our own leftover model server is stopped.
    if not free_model_port(18788):
        raise ValueError('Cổng 18788 đang bị chương trình khác dùng. Đóng chương trình đó (hoặc: pkill -f llama-server) rồi chạy lại ai-on.')
    key = secrets.token_urlsafe(32)
    with tempfile.TemporaryDirectory(prefix='a03-llama-') as folder:
        keyfile = Path(folder) / 'key.txt'
        keyfile.write_text(key + '\n', encoding='utf-8'); keyfile.chmod(0o600)
        env = os.environ.copy()
        # Never pass API credentials or enable environment-provided tool/MCP/host options in the model child.
        env = {k: v for k, v in env.items() if not k.startswith(('LLAMA_', 'OPENAI_', 'GITHUB_', 'GH_'))}
        process = subprocess.Popen([executable, '--device', 'none', '-ngl', '0', '-m', str(model), '--host', '127.0.0.1', '--port', '18788',
                                    '--api-key-file', str(keyfile), '-c', str(args.context), '-t', str(args.threads)],
                                   stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
                                   env=env, cwd=folder)
        try:
            yield key, lambda: process.poll() is None and health(key)
        finally:
            if process.poll() is None:
                process.terminate()
                try:
                    process.wait(timeout=5)
                except subprocess.TimeoutExpired:
                    process.kill(); process.wait()

TOKEN_PATTERN = re.compile(r'[A-Za-z0-9_-]{24,100}')


def load_or_create_token(path, rotate=False):
    """Keep one pairing token across restarts (file mode 600) so the app stays paired."""
    path = Path(path).expanduser()
    if not rotate:
        with contextlib.suppress(OSError):
            saved = path.read_text(encoding='utf-8').strip()
            if TOKEN_PATTERN.fullmatch(saved):
                return saved
    token = secrets.token_urlsafe(32)
    path.parent.mkdir(parents=True, exist_ok=True)
    fd = os.open(str(path), os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
    with os.fdopen(fd, 'w', encoding='utf-8') as f:
        f.write(token + '\n')
    os.chmod(str(path), 0o600)
    return token


def main():
    p = argparse.ArgumentParser(description='Cổng trò chuyện A03 độc lập, chỉ loopback, không điều khiển Termux Bridge.')
    p.add_argument('--probe', action='store_true', help='Chỉ kiểm tra runtime và tìm GGUF tối đa 2 cấp trong thư mục được chỉ định')
    p.add_argument('--model-dir', default='/storage/emulated/0/Download', help='Thư mục tìm model khi dùng --probe')
    p.add_argument('--model', help='Đường dẫn tệp GGUF có sẵn')
    p.add_argument('--llama-server', default='llama-server', help='Đường dẫn llama-server đã cài')
    p.add_argument('--context', type=int, choices=(1024, 2048, 4096), default=2048)
    p.add_argument('--threads', type=int, choices=range(1,9), default=4)
    p.add_argument('--gpt', action='store_true', help='Bật GPT API có thể tính phí; nhập khóa riêng tại Termux')
    p.add_argument('--gpt-model', default='gpt-6.1-terra')
    p.add_argument('--gpt-limit', type=int, choices=range(1,101), default=20)
    p.add_argument('--token-file', default='~/.a03/pairing_token', help='Lưu mã ghép nối để khởi động lại không phải nhập lại')
    p.add_argument('--new-token', action='store_true', help='Tạo mã ghép nối mới (app phải ghép nối lại)')
    p.add_argument('--allow-run', action='store_true', help='Cho app chạy lệnh Termux (mỗi lệnh do bạn xác nhận trong app)')
    p.add_argument('--pair-window', type=int, default=120, help='Số giây đầu cho phép app tự ghép nối (0 = tắt)')
    args = p.parse_args()
    # Closing the Termux session (SIGHUP) or a kill (SIGTERM) must stop the model server too, like Ctrl+C does.
    def stop_signal(signum, frame):
        raise KeyboardInterrupt
    signal.signal(signal.SIGINT, signal.default_int_handler)
    for sig in (signal.SIGTERM, signal.SIGHUP):
        signal.signal(sig, stop_signal)
    if args.probe:
        candidates = [shutil.which(args.llama_server), str(Path.home() / 'llama.cpp/build/bin/llama-server'),
                      str(Path.home() / 'PDA_A03/llama.cpp/build/bin/llama-server')]
        runner = next((x for x in candidates if x and Path(x).is_file() and os.access(x, os.X_OK)), None)
        print('LLAMA_SERVER=' + (runner or 'NOT_FOUND'))
        root = Path(args.model_dir)
        if not root.is_dir():
            print('GGUF_DIRECTORY_UNAVAILABLE'); return 0
        models = []
        for pattern in ('*.gguf', '*/*.gguf', '*/*/*.gguf'):
            models.extend(p for p in root.glob(pattern) if p.is_file())
        print('GGUF_COUNT=' + str(len(models)))
        for model in sorted(models, key=str)[:12]:
            print('GGUF=' + str(model))
        return 0
    try:
        if args.gpt and not sys.stdin.isatty():
            raise ValueError('Cần terminal trực tiếp để nhập API key không hiện ký tự.')
        # Bind before starting a child process, so a second gateway cannot interfere with the first.
        token = load_or_create_token(args.token_file, args.new_token)
        # Reserve the port now but accept connections only once serving: requests made while the
        # API key is being typed are refused at once instead of piling up and timing out.
        server = ThreadingHTTPServer((GATEWAY_HOST, GATEWAY_PORT), BaseHTTPRequestHandler, bind_and_activate=False)
        server.server_bind()
        try:
            api_key = getpass.getpass('OpenAI API key (không hiện ký tự, chỉ giữ trong tiến trình): ').strip() if args.gpt else ''
            if args.gpt and not api_key:
                raise ValueError('Chưa có API key.')
            with local_model(args) as (local_key, ready):
                gateway = Gateway(token, local_key, ready, api_key, args.gpt_model, args.gpt_limit,
                                  pair_window=max(0, min(args.pair_window, 600)), allow_run=args.allow_run)
                server.RequestHandlerClass = handler_for(gateway)
                print('A03_GATEWAY_READY — 127.0.0.1:18787', flush=True)
                print('Mã ghép nối riêng (nhập trong A03, KHÔNG gửi vào chat): ' + token, flush=True)
                if args.pair_window > 0:
                    print('Tự ghép nối: mở app A05 trong ' + str(min(args.pair_window, 600)) + ' giây tới, không cần dán mã.', flush=True)
                print('GGUF: ' + ('đang khởi động, kiểm tra qua A03' if local_key else 'chưa cấu hình') +
                      ' | GPT: ' + ('đã cấu hình, giới hạn ' + str(args.gpt_limit) + ' lượt' if api_key else 'tắt'), flush=True)
                print('Chạy lệnh từ app: ' + ('BẬT (mỗi lệnh hiện ở đây với nhãn A05_RUN)' if args.allow_run else 'tắt (bật bằng --allow-run)'), flush=True)
                print('Giữ phiên Termux này mở. Ctrl+C chỉ dừng cổng A03 và tiến trình llama do nó tạo.', flush=True)
                server.server_activate()
                server.serve_forever()
        finally:
            server.server_close()
    except KeyboardInterrupt:
        print('\nA03_GATEWAY_STOPPED', flush=True)
    except (OSError, ValueError) as error:
        # Report a local startup issue without dumping credential-bearing state or full paths.
        print('A03_GATEWAY_NOT_READY: ' + (str(error) if isinstance(error, ValueError) else 'Cổng đã dùng hoặc không mở được tệp/runtime.'), file=sys.stderr)
        return 1
    return 0

if __name__ == '__main__':
    raise SystemExit(main())

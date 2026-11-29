#!/usr/bin/env python3
"""A03 private chat-only gateway. Run in a separate Termux session, never in Bridge."""
import argparse
import contextlib
import getpass
import hmac
import json
import os
from pathlib import Path
import secrets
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
INSTRUCTIONS = ('Bạn là trợ lý trò chuyện tiếng Việt hữu ích, tự nhiên và trung thực. '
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

class Gateway:
    def __init__(self, token, local_key='', local_ready=lambda: False, gpt_key='', gpt_model='gpt-6.1-terra', limit=20, transport=send_json):
        self.token, self.local_key, self.local_ready = token, local_key, local_ready
        self.gpt_key, self.gpt_model, self.limit, self.transport = gpt_key, gpt_model, limit, transport
        self.gpt_calls = 0
        self.lock = threading.Lock()

    def status(self):
        return {'ok': True, 'local_ready': bool(self.local_key and self.local_ready()), 'gpt_configured': bool(self.gpt_key)}

    def chat(self, body):
        source, messages = parse_messages(body)
        if not self.lock.acquire(blocking=False):
            return {'ok': False, 'error': 'busy'}
        try:
            if source == 'local':
                if not self.local_key or not self.local_ready():
                    return {'ok': False, 'error': 'local_unavailable'}
                # Qwen3 defaults to reasoning. Keep normal chat concise and
                # request non-thinking mode both via template and soft switch.
                # Copy the current turn; do not persist the control suffix.
                local_messages = messages[:-1] + [dict(messages[-1], content=messages[-1]['content'] + '\n/no_think')]
                payload = {'messages': [{'role': 'system', 'content': INSTRUCTIONS + ' Trả lời trực tiếp, ngắn gọn, không trình bày suy nghĩ nội bộ.'}] + local_messages,
                           'temperature': 0.7, 'max_tokens': LOCAL_MAX_TOKENS, 'stream': False,
                           'chat_template_kwargs': {'enable_thinking': False}}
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
            self.wfile.write(data)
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
            if not self.authenticated():
                return self.reply(401, {'ok': False, 'error': 'unauthorized'})
            if self.path != '/chat':
                return self.reply(404, {'ok': False, 'error': 'not_found'})
            try:
                if self.headers.get('Transfer-Encoding') or self.headers.get_content_type() != 'application/json':
                    raise ValueError('invalid encoding')
                length = int(self.headers.get('Content-Length', '0'))
                if not 1 <= length <= MAX_BODY:
                    raise ValueError('invalid length')
                raw = self.rfile.read(length)
                if len(raw) != length:
                    raise ValueError('truncated')
                result = gateway.chat(json.loads(raw.decode('utf-8')))
                self.reply(200, result)
            except (ValueError, UnicodeError, TimeoutError):
                self.reply(400, {'ok': False, 'error': 'invalid_request'})
    return Handler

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
    # Do not start or contact a model on an already occupied port.
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as probe:
        try:
            probe.bind(('127.0.0.1', 18788))
        except OSError:
            raise ValueError('Cổng 18788 đang được dùng; không can thiệp dịch vụ hiện có.') from None
    key = secrets.token_urlsafe(32)
    with tempfile.TemporaryDirectory(prefix='a03-llama-') as folder:
        keyfile = Path(folder) / 'key.txt'
        keyfile.write_text(key + '\n', encoding='utf-8'); keyfile.chmod(0o600)
        env = os.environ.copy()
        # Never pass API credentials or enable environment-provided tool/MCP/host options in the model child.
        env = {k: v for k, v in env.items() if not k.startswith(('LLAMA_', 'OPENAI_', 'GITHUB_', 'GH_'))}
        process = subprocess.Popen([executable, '-m', str(model), '--host', '127.0.0.1', '--port', '18788',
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
    args = p.parse_args()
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
        token = secrets.token_urlsafe(32)
        server = ThreadingHTTPServer((GATEWAY_HOST, GATEWAY_PORT), BaseHTTPRequestHandler, bind_and_activate=True)
        try:
            api_key = getpass.getpass('OpenAI API key (không hiện ký tự, chỉ giữ trong tiến trình): ').strip() if args.gpt else ''
            if args.gpt and not api_key:
                raise ValueError('Chưa có API key.')
            with local_model(args) as (local_key, ready):
                gateway = Gateway(token, local_key, ready, api_key, args.gpt_model, args.gpt_limit)
                server.RequestHandlerClass = handler_for(gateway)
                print('A03_GATEWAY_READY — 127.0.0.1:18787', flush=True)
                print('Mã ghép nối riêng (nhập trong A03, KHÔNG gửi vào chat): ' + token, flush=True)
                print('GGUF: ' + ('đang khởi động, kiểm tra qua A03' if local_key else 'chưa cấu hình') +
                      ' | GPT: ' + ('đã cấu hình, giới hạn ' + str(args.gpt_limit) + ' lượt' if api_key else 'tắt'), flush=True)
                print('Giữ phiên Termux này mở. Ctrl+C chỉ dừng cổng A03 và tiến trình llama do nó tạo.', flush=True)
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

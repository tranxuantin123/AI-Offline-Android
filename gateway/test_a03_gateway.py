import json
import threading
import unittest
import urllib.request
import urllib.error
from http.server import ThreadingHTTPServer
import a03_gateway
from a03_gateway import Gateway, handler_for, parse_messages, OPENAI_URL, LLAMA_BASE, LOCAL_MAX_TOKENS, sse_content, visible_deltas

class GatewayTests(unittest.TestCase):
    def make(self):
        self.calls = []
        def mock(url, payload, key):
            self.calls.append((url, payload, key))
            if url == OPENAI_URL:
                return {'output': [{'type':'message','content':[{'type':'output_text','text':'Trả lời GPT'}]}]}
            return {'choices': [{'message': {'content':'Trả lời GGUF'}}]}
        return Gateway('test-pairing-token', 'local-unit', lambda: True, 'gpt-unit', limit=1, transport=mock)
    def request(self, source='local', messages=None):
        return {'source':source, 'messages':messages or [{'role':'user','content':'Xin chào'}]}
    def test_local_context(self):
        g = self.make(); r = g.chat(self.request(messages=[{'role':'user','content':'Tên An'},{'role':'assistant','content':'Chào An'},{'role':'user','content':'Hỏi tiếp'}]))
        self.assertEqual(r['text'],'Trả lời GGUF'); self.assertEqual(self.calls[0][0], LLAMA_BASE+'/v1/chat/completions'); self.assertEqual(len(self.calls[0][1]['messages']),4)
    def test_system_prompt_knows_programming_app(self):
        g = self.make(); g.chat(self.request(messages=[{'role':'user','content':'sữa mã'}]))
        system = self.calls[0][1]['messages'][0]
        self.assertEqual(system['role'], 'system')
        self.assertIn('A XT AI', system['content']); self.assertIn('sửa mã', system['content'])
    def test_local_fast_mode_only_current_turn_and_bounded_response(self):
        g = self.make()
        body = self.request(messages=[{'role':'user','content':'Tên An'}, {'role':'assistant','content':'Chào An'}, {'role':'user','content':'Hỏi tiếp'}])
        self.assertTrue(g.chat(body)['ok'])
        payload = self.calls[0][1]
        self.assertEqual(payload['max_tokens'], LOCAL_MAX_TOKENS)
        self.assertLess(LOCAL_MAX_TOKENS, 512)
        self.assertEqual(payload['chat_template_kwargs'], {'enable_thinking': False})
        self.assertEqual(payload['messages'][-1]['content'], 'Hỏi tiếp\n/no_think')
        self.assertEqual(payload['messages'][1]['content'], 'Tên An')
        self.assertEqual(body['messages'][-1]['content'], 'Hỏi tiếp')
    def test_gpt_current_message_no_store_no_tools_limit(self):
        g = self.make(); self.assertEqual(g.chat(self.request('gpt'))['text'],'Trả lời GPT'); url, body, key = self.calls[0]
        self.assertEqual(url, OPENAI_URL); self.assertEqual(body['input'],'Xin chào'); self.assertFalse(body['store']); self.assertEqual(body['tools'],[]); self.assertNotIn('chat_template_kwargs', body)
        self.assertEqual(g.chat(self.request('gpt'))['error'],'gpt_limit'); self.assertEqual(len(self.calls),1)
    def test_unconfigured_models_no_network(self):
        g = Gateway('test'); self.assertEqual(g.chat(self.request())['error'],'local_unavailable'); self.assertEqual(g.chat(self.request('gpt'))['error'],'gpt_unconfigured'); self.assertFalse(g.status()['gpt_configured'])
    def test_no_cloud_history_or_tool_roles(self):
        for body in [self.request('gpt',[{'role':'user','content':'riêng'},{'role':'user','content':'mới'}]), self.request(messages=[{'role':'system','content':'run'}]), self.request('shell'),self.request(messages=[{'role':'assistant','content':'hi'}]),{'source':'gpt','messages':[{'role':'user','content':'hi'}],'url':'http://evil'}]:
            with self.assertRaises(ValueError): parse_messages(body)
    def test_oversized_input(self):
        with self.assertRaises(ValueError): parse_messages(self.request(messages=[{'role':'user','content':'x'*2001}]))
    def test_status_does_not_call_cloud(self):
        g=self.make(); self.assertTrue(g.status()['gpt_configured']); self.assertEqual(self.calls,[])
    def test_sse_filters_reasoning_and_split_tags(self):
        frames = [b'data: {"choices":[{"delta":{"reasoning_content":"hidden"}}]}\n',
                  b'data: {"choices":[{"delta":{"content":"<thi"}}]}\n',
                  b'data: {"choices":[{"delta":{"content":"nk>hidden</th"}}]}\n',
                  b'data: {"choices":[{"delta":{"content":"ink>Hello"}}]}\n',
                  b'data: {"choices":[{"delta":{"content":" world"}}]}\n', b'data: [DONE]\n']
        self.assertEqual(''.join(visible_deltas(sse_content(frames))), 'Hello world')
        with self.assertRaises(ValueError): list(sse_content(frames[:-1]))
    def test_stream_partial_http_before_completion(self):
        g = self.make(); release = threading.Event()
        def chunks(payload, key):
            self.assertTrue(payload['stream']); self.assertEqual(key, 'local-unit')
            yield 'Xin'
            if not release.wait(3): raise ValueError('client failed to consume first delta')
            yield ' chào'
        g.stream_transport = chunks
        server = ThreadingHTTPServer(('127.0.0.1', 0), handler_for(g))
        t = threading.Thread(target=server.serve_forever, daemon=True); t.start()
        base = f'http://127.0.0.1:{server.server_port}/chat-stream'
        try:
            headers = {'Authorization':'Bearer test-pairing-token','Content-Type':'application/json'}
            with self.assertRaises(urllib.error.HTTPError) as err:
                urllib.request.urlopen(urllib.request.Request(base, json.dumps(self.request()).encode(), {'Content-Type':'application/json'}), timeout=2)
            self.assertEqual(err.exception.code, 401)
            with self.assertRaises(urllib.error.HTTPError) as err:
                urllib.request.urlopen(urllib.request.Request(base, json.dumps(self.request('gpt')).encode(), headers), timeout=2)
            self.assertEqual(err.exception.code, 400)
            with urllib.request.urlopen(urllib.request.Request(base, json.dumps(self.request()).encode(), headers), timeout=2) as r:
                self.assertEqual(json.loads(r.readline()), {'delta':'Xin'})
                release.set()
                self.assertEqual(json.loads(r.readline()), {'delta':' chào'})
                self.assertEqual(json.loads(r.readline()), {'ok':True,'text':'Xin chào'})
            self.assertEqual(g.gpt_calls, 0)
        finally:
            release.set(); server.shutdown(); server.server_close(); t.join()
    def test_partial_stream_failure_does_not_retry_and_unlocks(self):
        g = self.make(); frames = []
        def chunks(payload, key):
            yield 'Một đoạn'; raise ValueError('interrupted')
        g.stream_transport = chunks
        self.assertEqual(g.chat_stream(self.request(), frames.append), {'ok':False,'error':'model_error'})
        self.assertEqual(frames, [{'delta':'Một đoạn'}])
        self.assertEqual(g.chat(self.request())['text'], 'Trả lời GGUF')
    def test_http_auth_fixed_paths(self):
        g=self.make(); server=ThreadingHTTPServer(('127.0.0.1',0),handler_for(g)); t=threading.Thread(target=server.serve_forever,daemon=True); t.start(); base=f'http://127.0.0.1:{server.server_port}'
        try:
            with self.assertRaises(urllib.error.HTTPError) as err: urllib.request.urlopen(base+'/status',timeout=2)
            self.assertEqual(err.exception.code,401)
            headers={'Authorization':'Bearer test-pairing-token','Content-Type':'application/json'}
            req=urllib.request.Request(base+'/chat',json.dumps(self.request()).encode(),headers)
            with urllib.request.urlopen(req,timeout=2) as r: self.assertEqual(json.load(r)['text'],'Trả lời GGUF')
            with self.assertRaises(urllib.error.HTTPError) as err: urllib.request.urlopen(urllib.request.Request(base+'/execute',b'{}',headers),timeout=2)
            self.assertEqual(err.exception.code,404)
        finally: server.shutdown(); server.server_close(); t.join()



class AutoPairTest(unittest.TestCase):
    def serve(self, gw):
        import http.server, threading as th
        srv = http.server.ThreadingHTTPServer(('127.0.0.1', 0), a03_gateway.handler_for(gw))
        th.Thread(target=srv.serve_forever, daemon=True).start()
        self.addCleanup(srv.shutdown)
        return srv.server_port

    def post_pair(self, port):
        import urllib.request, urllib.error
        req = urllib.request.Request('http://127.0.0.1:%d/pair' % port, data=b'{}', method='POST',
                                     headers={'Content-Type': 'application/json'})
        try:
            with urllib.request.build_opener(urllib.request.ProxyHandler({})).open(req, timeout=5) as r:
                return r.status, json.loads(r.read())
        except urllib.error.HTTPError as e:
            return e.code, json.loads(e.read())

    def test_pairs_once_within_window(self):
        port = self.serve(a03_gateway.Gateway('T' * 43, pair_window=60))
        code, body = self.post_pair(port)
        self.assertEqual((code, body['token']), (200, 'T' * 43))
        self.assertEqual(self.post_pair(port)[0], 403)

    def test_pair_released_when_client_hung_up(self):
        gw = a03_gateway.Gateway('T' * 43, pair_window=60)
        self.assertEqual(gw.pair(), 'T' * 43)
        self.assertIsNone(gw.pair())
        gw.release_pair()
        self.assertEqual(gw.pair(), 'T' * 43)

    def test_window_closed_by_default(self):
        port = self.serve(a03_gateway.Gateway('T' * 43))
        self.assertEqual(self.post_pair(port)[0], 403)

    def test_token_file_persists_and_rotates(self):
        import tempfile, os, stat
        with tempfile.TemporaryDirectory() as d:
            path = os.path.join(d, 'sub', 'token')
            first = a03_gateway.load_or_create_token(path)
            self.assertEqual(first, a03_gateway.load_or_create_token(path))
            self.assertEqual(stat.S_IMODE(os.stat(path).st_mode), 0o600)
            self.assertNotEqual(first, a03_gateway.load_or_create_token(path, rotate=True))

class RunCommandTest(AutoPairTest):
    TOKEN = 'R' * 43

    def post_run(self, port, body, token=None):
        import urllib.request, urllib.error
        req = urllib.request.Request('http://127.0.0.1:%d/run' % port, data=json.dumps(body).encode(), method='POST',
                                     headers={'Content-Type': 'application/json', 'Authorization': 'Bearer ' + (token or self.TOKEN)})
        try:
            with urllib.request.build_opener(urllib.request.ProxyHandler({})).open(req, timeout=10) as r:
                return r.status, json.loads(r.read())
        except urllib.error.HTTPError as e:
            return e.code, json.loads(e.read())

    def test_disabled_by_default(self):
        gw = a03_gateway.Gateway(self.TOKEN)
        self.assertFalse(gw.status()['run_enabled'])
        self.assertEqual(self.post_run(self.serve(gw), {'command': 'echo hi'}), (403, {'ok': False, 'error': 'run_disabled'}))

    def test_requires_token_and_valid_input(self):
        calls = []
        port = self.serve(a03_gateway.Gateway(self.TOKEN, allow_run=True, runner=lambda c, t, d, sh: calls.append((c, t, d)) or {'ok': True}))
        self.assertEqual(self.post_run(port, {'command': 'echo hi'}, token='X' * 43)[0], 401)
        for bad in ({'command': ''}, {'command': 'a' * 2001}, {'command': 'ls', 'timeout': 0}, {'command': 'ls', 'timeout': 1801}, {'command': 'ls', 'timeout': True}, {'command': 3}):
            self.assertEqual(self.post_run(port, bad)[0], 400, bad)
        self.assertEqual(self.post_run(port, {'command': 'ls', 'timeout': 30, 'cwd': '/tmp'}), (200, {'ok': True}))
        self.assertEqual(calls, [('ls', 30, '/tmp')])

    def test_one_command_at_a_time(self):
        gw = a03_gateway.Gateway(self.TOKEN, allow_run=True, runner=lambda c, t, d, sh: {'ok': True})
        gw.run_lock.acquire()
        self.assertEqual(self.post_run(self.serve(gw), {'command': 'ls'})[0], 409)

    def test_real_shell_exit_output_timeout_and_cap(self):
        r = a03_gateway.run_shell('echo "xin chào"; echo loi >&2; exit 3', 10)
        self.assertEqual((r['exit'], r['timed_out']), (3, False))
        self.assertIn('xin chào', r['output']); self.assertIn('loi', r['output'])
        import time as t
        start = t.monotonic(); r = a03_gateway.run_shell('sleep 30', 1)
        self.assertTrue(r['timed_out']); self.assertLess(t.monotonic() - start, 6)
        r = a03_gateway.run_shell("head -c 200000 /dev/zero | tr '\\0' a", 10)
        self.assertLessEqual(len(r['output']), a03_gateway.RUN_MAX_OUTPUT + 30)
        import tempfile, os
        with tempfile.TemporaryDirectory() as d:
            os.mkdir(os.path.join(d, 'sub'))
            r = a03_gateway.run_shell('cd sub && printf "\\033[31mdo\\033[0m"', 10, d)
            self.assertEqual((r['cwd'], r['output']), (os.path.join(os.path.realpath(d), 'sub'), 'do'))
            self.assertEqual(a03_gateway.run_shell('pwd', 10, '/khong/ton/tai')['output'].strip(), r['home'])

    def test_exports_carried_and_stop_interrupts(self):
        sh = a03_gateway.ShellSession()
        a03_gateway.run_shell('export A05_X=1 MY_KEY="a b"; cd /', 10, None, sh)
        r = a03_gateway.run_shell('echo "$MY_KEY|$A05_X"', 10, None, sh)
        self.assertEqual(r['output'].strip(), 'a b|')
        a03_gateway.run_shell('unset MY_KEY', 10, None, sh)
        self.assertEqual(a03_gateway.run_shell('echo "[$MY_KEY]"', 10, None, sh)['output'].strip(), '[]')
        import threading, time as t
        threading.Timer(0.5, sh.stop).start()
        start = t.monotonic(); r = a03_gateway.run_shell('sleep 30; echo khong', 60, None, sh)
        self.assertTrue(r['stopped']); self.assertLess(t.monotonic() - start, 5); self.assertNotIn('khong', r['output'])
        self.assertFalse(sh.stop())

    def test_stop_endpoint(self):
        gw = a03_gateway.Gateway(self.TOKEN, allow_run=True)
        port = self.serve(gw)
        import urllib.request
        req = urllib.request.Request('http://127.0.0.1:%d/run-stop' % port, data=b'{}', method='POST',
                                     headers={'Content-Type': 'application/json', 'Authorization': 'Bearer ' + self.TOKEN})
        with urllib.request.build_opener(urllib.request.ProxyHandler({})).open(req, timeout=5) as r:
            self.assertEqual(json.loads(r.read()), {'ok': True, 'stopped': False})
        self.assertEqual(self.post_run(self.serve(a03_gateway.Gateway(self.TOKEN)), {'command': 'ls'})[0], 403)

class LocalFilesTest(unittest.TestCase):
    def setUp(self):
        import tempfile, os
        self.tmp = tempfile.TemporaryDirectory(); self.addCleanup(self.tmp.cleanup)
        self.home = os.path.realpath(self.tmp.name)
        os.makedirs(os.path.join(self.home, 'proj', 'src'))
        with open(os.path.join(self.home, 'proj', 'src', 'a.kt'), 'w') as f:
            f.write('fun a() = 1\n')
        self.fs = a03_gateway.LocalFiles(self.home, extra_roots=())

    def test_list_read_write_with_backup(self):
        import os
        listing = self.fs.list({'path': '~/proj'})
        self.assertEqual([e['name'] for e in listing['entries']], ['src'])
        r = self.fs.read({'path': '~/proj/src/a.kt'})
        self.assertEqual(r['text'], 'fun a() = 1\n')
        w = self.fs.write({'path': '~/proj/src/a.kt', 'text': 'fun a() = 2\n', 'sha': r['sha']})
        self.assertEqual(self.fs.read({'path': 'proj/src/a.kt'})['text'], 'fun a() = 2\n')
        with open(w['backup']) as f:
            self.assertEqual(f.read(), 'fun a() = 1\n')
        with self.assertRaises(a03_gateway.FsConflict):
            self.fs.write({'path': '~/proj/src/a.kt', 'text': 'x', 'sha': r['sha']})
        w2 = self.fs.write({'path': '~/proj/src/a.kt', 'text': 'fun a() = 3\n', 'sha': self.fs.read({'path': '~/proj/src/a.kt'})['sha']})
        self.assertNotEqual(w['backup'], w2['backup'])
        with open(w['backup']) as f:
            self.assertEqual(f.read(), 'fun a() = 1\n')
        self.assertEqual(self.fs.write({'path': '~/proj/src/new.kt', 'text': 'moi', 'sha': ''})['backup'], '')
        with self.assertRaises(a03_gateway.FsConflict):
            self.fs.write({'path': '~/proj/src/new.kt', 'text': 'de', 'sha': ''})

    def test_stays_inside_roots_and_flags_binary(self):
        import os
        for bad in ('/etc/passwd', '~/../x', '../../etc'):
            with self.assertRaises(PermissionError):
                self.fs.read({'path': bad})
        os.symlink('/etc', os.path.join(self.home, 'link'))
        with self.assertRaises(PermissionError):
            self.fs.list({'path': '~/link'})
        with open(os.path.join(self.home, 'b.bin'), 'wb') as f:
            f.write(b'\x00\x01')
        self.assertTrue(self.fs.read({'path': '~/b.bin'})['binary'])

    def test_reads_files_up_to_one_megabyte(self):
        import os
        with open(os.path.join(self.home, 'tasks.md'), 'w') as f:
            f.write('# Nhiệm vụ\n' + 'x' * 350_000)
        r = self.fs.read({'path': '~/tasks.md'})
        self.assertFalse(r['too_large'])
        self.assertEqual(len(r['text']), 350_000 + len('# Nhiệm vụ\n'))
        with open(os.path.join(self.home, 'huge.log'), 'w') as f:
            f.write('y' * 1_100_000)
        self.assertTrue(self.fs.read({'path': '~/huge.log'})['too_large'])
        with self.assertRaises(FileNotFoundError):
            self.fs.list({'path': '~/khong-co'})

    def test_search_names_and_lines(self):
        import os
        os.makedirs(os.path.join(self.home, 'proj', 'node_modules'))
        os.makedirs(os.path.join(self.home, 'proj', '.git'))
        with open(os.path.join(self.home, 'proj', 'src', 'Main.kt'), 'w') as f:
            f.write('// Màn hình chính\nfun hienThi() = 1\n')
        for skip in ('node_modules/x.js', '.git/config'):
            with open(os.path.join(self.home, 'proj', skip), 'w') as f:
                f.write('hienThi\n')
        r = self.fs.search({'path': '~/proj', 'query': 'MAN HINH'})
        self.assertEqual([(os.path.basename(h['path']), h['line']) for h in r['hits']], [('Main.kt', 1)])
        r = self.fs.search({'path': '~/proj', 'query': 'hienthi'})
        self.assertEqual([os.path.basename(h['path']) for h in r['hits']], ['Main.kt'])
        self.assertEqual([os.path.basename(n) for n in self.fs.search({'path': '~/proj', 'query': 'main'})['names']], ['Main.kt'])
        with self.assertRaises(ValueError):
            self.fs.search({'path': '~/proj', 'query': '  '})
        with self.assertRaises(PermissionError):
            self.fs.search({'path': '/etc', 'query': 'root'})

    def test_mkdir_only_new_directory_inside_project(self):
        import os
        root = os.path.join(self.home, 'proj')
        result = self.fs.mkdir({'root': root, 'path': 'new'})
        self.assertTrue(os.path.isdir(result['path']))
        self.assertTrue(self.fs.mkdir({'root': root, 'path': 'new/src'})['ok'])
        with self.assertRaises(a03_gateway.FsConflict):
            self.fs.mkdir({'root': root, 'path': 'new'})
        for bad in ('../other', '/tmp/other', 'new/../other'):
            with self.assertRaises(ValueError):
                self.fs.mkdir({'root': root, 'path': bad})
        os.symlink(self.home, os.path.join(root, 'link'))
        with self.assertRaises(PermissionError):
            self.fs.mkdir({'root': root, 'path': 'link/escape'})
        self.assertFalse(os.path.exists(os.path.join(self.home, 'escape')))
        gw = a03_gateway.Gateway('F' * 43)
        with self.assertRaises(a03_gateway.RunDisabled):
            gw.fs('/fs/mkdir', {'root': root, 'path': 'disabled'})

    def test_endpoint_needs_allow_run(self):
        gw = a03_gateway.Gateway('F' * 43)
        with self.assertRaises(a03_gateway.RunDisabled):
            gw.fs('/fs/list', {'path': '~'})
        gw = a03_gateway.Gateway('F' * 43, allow_run=True); gw.files = self.fs
        self.assertTrue(gw.fs('/fs/list', {'path': '~'})['ok'])

class ModelPortTest(unittest.TestCase):
    def free_port(self):
        import socket
        with socket.socket() as s:
            s.bind(('127.0.0.1', 0)); return s.getsockname()[1]

    def test_time_wait_does_not_block_restart(self):
        import socket
        port = self.free_port()
        srv = socket.socket(); srv.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        srv.bind(('127.0.0.1', port)); srv.listen(1)
        cli = socket.create_connection(('127.0.0.1', port))
        conn, _ = srv.accept(); conn.close()   # server side closes first -> TIME_WAIT on the model port
        cli.recv(1); cli.close()
        self.assertTrue(a03_gateway.port_busy(port))
        srv.close()
        self.assertFalse(a03_gateway.port_busy(port))
        with socket.socket() as plain:          # what the old check did: fails while TIME_WAIT lasts
            with self.assertRaises(OSError):
                plain.bind(('127.0.0.1', port))

    def test_stops_only_our_leftover_model(self):
        import os, subprocess, sys, tempfile, textwrap
        port = self.free_port()
        folder = tempfile.mkdtemp()
        fake = os.path.join(folder, 'llama-server')
        with open(fake, 'w') as f:
            f.write(textwrap.dedent('''
                import socket, sys, time
                s = socket.socket(); s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
                s.bind(('127.0.0.1', int(sys.argv[sys.argv.index('--port') + 1]))); s.listen(1)
                print('ready', flush=True); time.sleep(60)
            '''))
        other = subprocess.Popen([sys.executable, fake, '--port', str(port)], stdout=subprocess.PIPE)
        self.addCleanup(lambda: (other.kill(), other.wait(), other.stdout.close()))
        other.stdout.readline()
        self.assertEqual(a03_gateway.leftover_models(port), [])        # not started by a gateway: left alone
        self.assertFalse(a03_gateway.free_model_port(port, wait=1))
        other.kill(); other.wait()
        ours = subprocess.Popen([sys.executable, fake, '--port', str(port), '--api-key-file', '/tmp/a03-llama-x/key.txt'], stdout=subprocess.PIPE)
        self.addCleanup(lambda: (ours.poll() is None and ours.kill(), ours.wait(), ours.stdout.close()))
        ours.stdout.readline()
        self.assertEqual(a03_gateway.leftover_models(port), [ours.pid])
        self.assertTrue(a03_gateway.free_model_port(port, wait=5))
        self.assertIsNotNone(ours.wait(timeout=5))

if __name__ == '__main__': unittest.main()

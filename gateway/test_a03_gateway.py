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

if __name__ == '__main__': unittest.main()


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

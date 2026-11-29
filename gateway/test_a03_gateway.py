import json
import threading
import unittest
import urllib.request
import urllib.error
from http.server import ThreadingHTTPServer
from a03_gateway import Gateway, handler_for, parse_messages, OPENAI_URL, LLAMA_BASE, LOCAL_MAX_TOKENS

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

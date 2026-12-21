import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import threading
import unittest
from unittest.mock import patch
import urllib.request
import urllib.error
from http.server import ThreadingHTTPServer

import a03_gateway as gateway


def request(channel='web', action='search', target='Python unittest'):
    return dict(channel=channel, action=action, target=target)


def envelope(channel='web', action='search', items=None):
    return dict(schema_version=1, ok=True, channel=channel, action=action,
                backend=gateway.REACH_BACKENDS[channel, action],
                items=items if items is not None else [
                    dict(title='[Python]', url='https://docs.python.org/3/?secret=bad',
                         text='Reference', raw={'token': 'never-copy'})])


class AgentReachTests(unittest.TestCase):
    def test_allowed_actions_and_fixed_args(self):
        for channel, action in gateway.REACH_BACKENDS:
            target = 'Tìm game Python' if action == 'search' else (
                'Panniantong/Agent-Reach' if channel == 'github' else 'jNQXAC9IVRw')
            self.assertEqual(gateway.reach_request(request(channel, action, target)), (channel, action, target))
            args = gateway.reach_args('/fixed/agent-reach', channel, action, target)
            self.assertEqual(args[:5], ['/fixed/agent-reach', channel, action, '--backend', gateway.REACH_BACKENDS[channel, action]])
            self.assertEqual(args[-2:], ['--', target])
            self.assertEqual(args[args.index('--timeout') + 1], '20')

    def test_rejects_commands_private_targets_and_options(self):
        bad = [request('web', 'read', 'https://example.com'),
               request('youtube', 'transcribe', 'jNQXAC9IVRw'),
               request('github', 'login', 'repo'),
               request('web', 'search', '--backend browser'),
               request('web', 'search', 'a; env'), request('web', 'search', '/tmp/file'),
               request('web', 'search', 'api key secret'), request('web', 'search', 'mật khẩu'),
               request('web', 'search', 'a\nb'), request('web', 'search', 'a'*33),
               request('github', 'read', 'owner/..'), request('github', 'read', 'https://example.com/a/b'),
               request('youtube', 'read', 'https://evil.example/123'),
               dict(request(), backend='browser'), dict(request(), target=None), []]
        for body in bad:
            with self.subTest(body=body), self.assertRaises(ValueError):
                gateway.reach_request(body)

    def test_result_projection_sanitizes_and_bounds(self):
        data = envelope(items=[dict(title='a[link]\n', text='x'*9000,
                                   url='https://example.com/path?q=private', raw={'token': 'not-returned'}),
                              dict(title='invalid', text='secret', url='http://127.0.0.1/admin'),
                              dict(title='invalid', text='secret', url='https://user:pass@example.com/'),
                              dict(title='fourth', text='not-returned', url='https://example.org')])
        result = gateway.reach_result(data, 'web', 'search')
        self.assertTrue(result['ok'])
        self.assertEqual(len(result['items']), 1)
        item = result['items'][0]
        self.assertEqual(set(item), {'title', 'url', 'text'})
        self.assertEqual(item['url'], 'https://example.com/path')
        self.assertEqual(len(item['text']), 700)
        self.assertNotIn('[', item['title'])
        self.assertNotIn('not-returned', json.dumps(result))

    def test_result_error_and_backend_not_trusted(self):
        source = envelope()
        source['backend'] = 'browser'
        self.assertEqual(gateway.reach_result(source, 'web', 'search')['error'], 'UPSTREAM_BROKEN')
        source.update(ok=False, error={'code': 'RATE_LIMITED', 'message': 'private'})
        self.assertEqual(gateway.reach_result(source, 'web', 'search'), {'ok': False, 'error': 'RATE_LIMITED'})
        source['error'] = {'code': ['unknown']}
        self.assertEqual(gateway.reach_result(source, 'web', 'search')['error'], 'UPSTREAM_BROKEN')

    def test_youtube_canonical_only(self):
        self.assertEqual(gateway.reach_url('jNQXAC9IVRw', 'youtube'),
                         'https://www.youtube.com/watch?v=jNQXAC9IVRw')
        self.assertEqual(gateway.reach_url('https://youtu.be/jNQXAC9IVRw?si=secret', 'youtube'),
                         'https://www.youtube.com/watch?v=jNQXAC9IVRw')
        self.assertEqual(gateway.reach_url('https://youtube.com.evil.org/watch?v=jNQXAC9IVRw', 'youtube'), '')
        self.assertEqual(gateway.reach_url('https://127.0.0.1/', 'web'), '')
        self.assertEqual(gateway.reach_url('https://example.com/repo', 'github'), '')

    def test_environment_and_child_process(self):
        with tempfile.TemporaryDirectory() as tmp, patch.dict(os.environ, {'GH_TOKEN':'secret', 'OPENAI_API_KEY':'secret', 'HTTP_PROXY':'evil', 'PYTHONPATH':'evil'}):
            root = Path(tmp)
            env = gateway.reach_environment(root, root/'bin'/'agent-reach')
            self.assertEqual(env['HOME'], str(root/'home'))
            self.assertFalse(set(env) & {'GH_TOKEN', 'OPENAI_API_KEY', 'HTTP_PROXY', 'PYTHONPATH'})
            value = gateway.reach_process([sys.executable, '-c', 'import json,os; print(json.dumps(dict(os.environ)))'], env, env['HOME'], timeout=3)
            self.assertNotIn('GH_TOKEN', value)
            self.assertEqual(value['HOME'], env['HOME'])

    def test_timeout_and_output_limit(self):
        with tempfile.TemporaryDirectory() as tmp:
            with self.assertRaises((TimeoutError, subprocess.TimeoutExpired)):
                gateway.reach_process([sys.executable, '-c', 'import time; time.sleep(10)'], {}, tmp, timeout=.15)
            with self.assertRaises(ValueError):
                gateway.reach_process([sys.executable, '-c', 'print("x"*2000000)'], {}, tmp, timeout=3)

    def test_missing_runtime(self):
        with tempfile.TemporaryDirectory() as tmp, patch.object(Path, 'home', return_value=Path(tmp)):
            self.assertEqual(gateway.run_reach('web', 'search', 'Python'), {'ok': False, 'error': 'NEED_SETUP'})
            self.assertFalse(gateway.Gateway('test').status()['reach_installed'])
            root = gateway.reach_root()
            exe = root / 'venv' / 'bin' / 'agent-reach'
            exe.parent.mkdir(parents=True)
            exe.write_text('# fake runtime')
            exe.chmod(0o700)
            self.assertFalse(gateway.reach_installed())
            (root / 'installed').touch()
            self.assertTrue(gateway.reach_installed())
            self.assertTrue(gateway.Gateway('test').status()['reach_installed'])

    def test_gateway_disabled_and_busy(self):
        calls = []
        def reader(*args):
            calls.append(args)
            return {'ok': True, 'items': []}
        g = gateway.Gateway('test', reach_runner=reader)
        self.assertEqual(g.reach(request())['error'], 'RUN_DISABLED')
        g.allow_run = True
        with g.reach_lock:
            self.assertEqual(g.reach(request())['error'], 'BUSY')
        self.assertEqual(calls, [])
        self.assertTrue(g.reach(request())['ok'])
        self.assertEqual(calls, [('web', 'search', 'Python unittest')])

    def test_http_auth_and_validation(self):
        seen = []
        def reader(*args):
            seen.append(args)
            return gateway.reach_result(envelope(), 'web', 'search')
        g = gateway.Gateway('pairing-test', allow_run=True, reach_runner=reader)
        server = ThreadingHTTPServer(('127.0.0.1', 0), gateway.handler_for(g))
        thread = threading.Thread(target=server.serve_forever, daemon=True)
        thread.start()
        def post(body, auth=True):
            headers = {'Content-Type': 'application/json'}
            if auth:
                headers['Authorization'] = 'Bearer pairing-test'
            req = urllib.request.Request(f'http://127.0.0.1:{server.server_port}/reach', json.dumps(body).encode(), headers)
            with urllib.request.urlopen(req, timeout=3) as resp:
                return json.load(resp)
        try:
            with self.assertRaises(urllib.error.HTTPError) as denied:
                post(request(), auth=False)
            self.assertEqual(denied.exception.code, 401)
            with self.assertRaises(urllib.error.HTTPError) as bad:
                post(dict(request(), command='anything'))
            self.assertEqual(bad.exception.code, 400)
            self.assertEqual(seen, [])
            self.assertTrue(post(request())['ok'])
            self.assertEqual(seen, [('web', 'search', 'Python unittest')])
            self.assertEqual(g.gpt_calls, 0)
        finally:
            server.shutdown()
            server.server_close()
            thread.join()


if __name__ == '__main__':
    unittest.main()

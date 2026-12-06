import io
import json
import os
import unittest
from unittest import mock
from urllib.error import HTTPError

import verify_public_updater as audit


class TestPublicAuditFallback(unittest.TestCase):
    def test_anonymous_success_does_not_use_credentials(self):
        with mock.patch.object(audit, 'get_json', return_value=[{'tag_name': 'v1'}]), \
                mock.patch.object(audit.urllib.request, 'urlopen') as urlopen, \
                mock.patch.dict(os.environ, {'GH_TOKEN': 'test-token'}):
            self.assertEqual([{'tag_name': 'v1'}], audit.release_list('owner/repo'))
            urlopen.assert_not_called()

    def test_rate_limit_uses_token_only_for_api_and_warns(self):
        error = HTTPError('https://api.github.com/test', 403, 'limited', {}, None)
        body = io.BytesIO(json.dumps([{'tag_name': 'v1'}]).encode())
        with mock.patch.object(audit, 'get_json', side_effect=error), \
                mock.patch.object(audit.urllib.request, 'urlopen', return_value=body) as urlopen, \
                mock.patch.dict(os.environ, {'GH_TOKEN': 'test-token'}), mock.patch('builtins.print') as print_mock:
            self.assertEqual([{'tag_name': 'v1'}], audit.release_list('owner/repo'))
            req = urlopen.call_args.args[0]
            self.assertTrue(req.full_url.startswith('https://api.github.com/'))
            self.assertEqual('Bearer test-token', req.get_header('Authorization'))
            self.assertIn('unverified', print_mock.call_args.args[0])

    def test_non_rate_error_and_missing_token_are_not_masked(self):
        for code, env in [(500, {'GH_TOKEN': 'test-token'}), (403, {'GH_TOKEN': ''})]:
            with self.subTest(code=code), mock.patch.object(audit, 'get_json', side_effect=HTTPError('url', code, 'fail', {}, None)), \
                    mock.patch.dict(os.environ, env), mock.patch.object(audit.urllib.request, 'urlopen') as urlopen:
                with self.assertRaises(HTTPError):
                    audit.release_list('owner/repo')
                urlopen.assert_not_called()


if __name__ == '__main__':
    unittest.main()

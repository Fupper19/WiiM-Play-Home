import tempfile, unittest, urllib.request, urllib.error
from pathlib import Path
from local_music import MusicServer, audio_files, folder_files

class LocalMusicTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory(); self.addCleanup(self.temp.cleanup)
        self.root=Path(self.temp.name); self.a=self.root/'01 Møsik.mp3'; self.a.write_bytes(b'0123456789'); self.b=self.root/'02.flac'; self.b.write_bytes(b'abcdef'); (self.root/'secret.txt').write_text('private')
        self.server=MusicServer('127.0.0.1'); self.addCleanup(self.server.close)
        self.urls,self.playlist=self.server.publish([self.a,self.b])
    def test_full_and_range(self):
        with urllib.request.urlopen(self.urls[0]) as r:
            self.assertEqual(r.headers['Content-Type'],'audio/mpeg'); self.assertEqual(r.read(),b'0123456789')
        for value,expected in [('bytes=2-5',b'2345'),('bytes=7-',b'789'),('bytes=-2',b'89')]:
            with urllib.request.urlopen(urllib.request.Request(self.urls[0],headers={'Range':value})) as r:
                self.assertEqual(r.status,206); self.assertEqual(r.read(),expected)
    def test_head_invalid_range(self):
        with urllib.request.urlopen(urllib.request.Request(self.urls[1],method='HEAD')) as r:
            self.assertEqual(r.headers['Content-Length'],'6'); self.assertEqual(r.read(),b'')
        with self.assertRaises(urllib.error.HTTPError) as err: urllib.request.urlopen(urllib.request.Request(self.urls[1],headers={'Range':'bytes=30-'}))
        self.assertEqual(err.exception.code,416)
    def test_playlist(self):
        with urllib.request.urlopen(self.playlist) as r: data=r.read().decode()
        self.assertIn('#EXTM3U',data); self.assertIn('Møsik',data); self.assertEqual([x for x in data.splitlines() if x.startswith('http')],self.urls)
    def test_private_and_revoke(self):
        for path in ('/secret.txt','/','/../secret.txt'):
            with self.assertRaises(urllib.error.HTTPError) as err: urllib.request.urlopen(self.server.base+path)
            self.assertEqual(err.exception.code,404)
        self.server.publish([self.b]);
        with self.assertRaises(urllib.error.HTTPError) as err: urllib.request.urlopen(self.urls[0])
        self.assertEqual(err.exception.code,404)
    def test_folder_and_duplicates(self):
        self.assertEqual(folder_files(self.root),[self.a,self.b]); self.assertEqual(audio_files([self.a,self.a,self.root/'secret.txt']),[self.a])
if __name__=='__main__': unittest.main()

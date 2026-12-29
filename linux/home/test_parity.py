import unittest, hashlib, tempfile, io, json
from unittest.mock import patch
import wiimhome as w
import extras as e
import spectrum

class Parity(unittest.TestCase):
    def test_group(self):
        self.assertEqual(w.shifted({'a':20,'b':55},60),{'a':25,'b':60})
        self.assertEqual(w.shifted({'a':20,'b':55},5),{'a':0,'b':5})
    def test_platform(self):
        name='wiimplay-home_0.18.0-1_all.deb'
        row=dict(tag_name='v0.18.0',assets=[dict(name=name,browser_download_url=e.REPO+'/releases/download/v0.18.0/'+name,size=4,digest='sha256:'+'1'*64)])
        self.assertEqual(e.select_release([dict(tag_name='android-2.0'),dict(tag_name='google-tv-3.0'),row],w.VERSION)[0],'0.18.0')
        self.assertIsNone(e.select_release([dict(row,prerelease=True),dict(row,draft=True)],w.VERSION))
        self.assertIsNone(e.select_release([row],'0.18.0'))
        obj=io.BytesIO(b'test');obj.geturl=lambda:'https://github.com/x'
        with patch.object(e,'urlopen',return_value=obj), self.assertRaises(ValueError):
            e.download_update(e.select_release([row],w.VERSION))
    def test_tone(self):
        with patch.object(w,'read_tone',side_effect=[('wifi',[10]*6),('wifi',[12]*3+[6]*3)]),patch.object(w,'checked') as send:
            w.write_tone('192.168.1.8',('wifi',[10]*6),(4,-4))
            payload=json.loads(send.call_args.args[1].split(':',1)[1])
            self.assertEqual([x['value'] for x in payload['EQBand']],[12]*3+[6]*3)
    def test_vu(self):
        self.assertLess(spectrum.needle(.1),spectrum.needle(.8))
        self.assertEqual(spectrum.needle(2),spectrum.needle(1))
    def test_auto(self):
        from unittest.mock import Mock
        a=Mock(closed=False,checking_updates=False,cfg={})
        a.auto_updates.get.return_value=True
        a.submit.side_effect=lambda work,done,fail:done(None)
        w.App.check_updates(a,True)
        w.App.check_updates(a,True)
        self.assertEqual(a.submit.call_count,1)
if __name__=='__main__':unittest.main()

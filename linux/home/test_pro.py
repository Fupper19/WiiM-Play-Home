import unittest,json,io
from unittest.mock import patch
from PIL import Image
import wiimhome as w
class ProTests(unittest.TestCase):
    def test_eq(self):
        values=list(range(45,55)); cmd=w.eq_command(values); self.assertEqual(w.eq_values(json.loads(cmd.split(':',1)[1])),values)
        with self.assertRaises(ValueError): w.eq_values({'EQBand':[]})
        with self.assertRaises(ValueError): w.eq_command([100]*10)
    def test_volume(self):
        with patch.object(w,'probe',return_value={'volume_control':'0'}),patch.object(w,'checked') as checked:
            w.room_volume('192.168.1.3',25); checked.assert_called_once_with('192.168.1.3','setPlayerCmd:vol:25')
        with patch.object(w,'probe',return_value={'volume_control':'1'}),patch.object(w,'checked') as checked:
            with self.assertRaises(RuntimeError): w.room_volume('192.168.1.3',25)
            checked.assert_not_called()
    def test_quality(self):
        self.assertIn('FLAC',w.audio_details({}, {'codec':'FLAC','sampleRate':44100,'bitDepth':16,'bitrate':900000})); self.assertIn('44100 Hz',w.audio_details({}, {'sampleRate':44100})); self.assertIn('900 kbit/s',w.audio_details({}, {'bitrate':900000})); self.assertIn('ikke oplyst',w.audio_details({},{}))
    def test_logo(self):
        out=io.BytesIO(); Image.new('RGB',(100,50),'red').save(out,format='PNG'); im=Image.open(io.BytesIO(w.image_bytes(out.getvalue()))); self.assertEqual(im.size,(256,256))
        with patch.object(w,'fetch',return_value=b'[]'):
            with self.assertRaises(ValueError): w.public_logo_for_station('NOVA','https://example.com')
if __name__=='__main__': unittest.main()

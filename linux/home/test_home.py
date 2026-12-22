import unittest
from unittest.mock import patch
import wiimhome as w
import xml.etree.ElementTree as ET
class Tests(unittest.TestCase):
    def test_api_url(self):
        with patch.object(w,'fetch',return_value=b'OK') as f:
            self.assertEqual(w.checked('192.168.1.10','setPlayerCmd:play:https://example.org/a?x=1&y=2'),'OK')
            self.assertIn('%26y%3D2',f.call_args.args[0])
    def test_error(self):
        with patch.object(w,'api',return_value='unknown command'):
            with self.assertRaises(RuntimeError): w.checked('127.0.0.1','bad')
    def test_metadata(self):
        self.assertEqual(w.decoded('4dc3b873696b'),'Møsik')
        self.assertEqual(w.fmt('123000'),'2:03')
    def test_browse(self):
        didl='<DIDL-Lite><container id="f"><title>Album</title></container><item id="1"><title>Song</title><artist>A</artist><class>object.item.audioItem.musicTrack</class><res protocolInfo="http-get:*:audio/flac:*">http://192.168.1.2/song.flac</res></item></DIDL-Lite>'
        root=ET.Element('BrowseResponse'); ET.SubElement(root,'Result').text=didl; ET.SubElement(root,'NumberReturned').text='2'; ET.SubElement(root,'TotalMatches').text='2'
        with patch.object(w,'soap',return_value=root):
            self.assertEqual(w.browse({},'0'),[('Album','',True,'f',''),('Song','A',False,'1','http://192.168.1.2/song.flac')])
    def test_radio_catalog(self):
        stations=w.find_radio()
        self.assertEqual(len(stations),len(w.RADIO_CATALOG))
        self.assertEqual(len({name for _,name,_,_ in stations}),len(stations))
        self.assertEqual(len({url for _,_,_,url in stations}),len(stations))
        self.assertTrue(all(w.U.urlsplit(url).scheme in ('http','https') and w.U.urlsplit(url).hostname for _,_,_,url in stations))
        self.assertEqual([x[1] for x in w.find_radio('RADIO als')],['Radio Als'])
        self.assertEqual([x[1] for x in w.find_radio('p4 syd')],['DR P4 Syd'])
        self.assertEqual(w.find_radio('nonexistent'),[])
    def test_radio_play_command(self):
        app=w.App.__new__(w.App)
        with patch.object(app,'selected_fixed_radio',return_value=w.DANISH_RADIO[0]), patch.object(app,'play_url') as send:
            app.play_fixed_radio()
            send.assert_called_once_with(w.DANISH_RADIO[0][2])
if __name__=='__main__': unittest.main()

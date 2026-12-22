# SPDX-License-Identifier: GPL-3.0-or-later
import tempfile, unittest, json
from pathlib import Path
from PIL import Image
from extras import *
import i18n

class ExtrasTest(unittest.TestCase):
    def test_release(self):
        tag='v0.14.0'; name='wiimplay-home_0.14.0-1_all.deb'; url=f'{REPO}/releases/download/{tag}/{name}'
        data={'tag_name':tag,'assets':[{'name':name,'browser_download_url':url}]}
        self.assertEqual(release_asset(data,'0.13.0'),('0.14.0',url)); self.assertIsNone(release_asset(data,'0.14.0'))
        self.assertIsNone(release_asset(dict(data,prerelease=True),'0.13.0'))
        data['assets'][0]['browser_download_url']='https://example.net/x.deb'
        with self.assertRaises(ValueError): release_asset(data,'0.13.0')
    def test_backup(self):
        self.assertEqual(radio_backup({'radio':[['a','https://example.com/a'],['b','https://example.com/a']]}),[['a','https://example.com/a']])
        for bad in ([['a','file:///etc/passwd']], [['a','https://user:pass@example.com/']], ['bad']):
            with self.assertRaises(ValueError): radio_backup(bad)
    def test_drop_cover(self):
        with tempfile.TemporaryDirectory() as t:
            folder=Path(t); track=folder/'my song.mp3'; track.touch(); (folder/'notes.txt').touch()
            self.assertEqual(dropped_audio([folder,track]),[track]); self.assertIsNone(folder_cover(track,328))
            Image.new('RGB',(800,400),'red').save(folder/'other.jpg'); Image.new('RGB',(400,400),'blue').save(folder/'cover.png')
            art=folder_cover(track,328); self.assertEqual(art.size,(328,328)); self.assertEqual(art.getpixel((1,1)),(0,0,255))
    def test_languages(self):
        try:
            for lang,text in [('de','Meine Wiedergabelisten'),('sv','Mina spellistor'),('en','My playlists'),('da','Mine afspilningslister')]:
                i18n.set_language(lang); self.assertEqual(i18n.tr('Mine afspilningslister'),text)
        finally: i18n.set_language('da')
if __name__=='__main__': unittest.main()

import tkinter as tk, tempfile,threading,html
from pathlib import Path
from unittest.mock import patch
from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
import wiimhome as w
from PIL import Image

class Handler(BaseHTTPRequestHandler):
    def do_POST(self):
        self.rfile.read(int(self.headers['content-length']))
        xml='''<DIDL-Lite xmlns:upnp="urn:upnp" xmlns:dc="urn:dc">
        <item id="1"><dc:title>Song</dc:title><upnp:artist>Band</upnp:artist><upnp:album>Album</upnp:album>
        <upnp:class>object.item.audioItem.musicTrack</upnp:class>
        <res protocolInfo="http-get:*:image/jpeg:*">/missing</res>
        <res protocolInfo="http-get:*:audio/flac:*">/song.flac</res>
        <upnp:albumArtURI>/art/Album Cover.png</upnp:albumArtURI></item></DIDL-Lite>'''
        data=('<BrowseResponse><Result>'+html.escape(xml)+'</Result><NumberReturned>1</NumberReturned><TotalMatches>1</TotalMatches></BrowseResponse>').encode()
        self.send_response(200); self.end_headers(); self.wfile.write(data)
    def do_GET(self):
        if self.path!='/art/Album%20Cover.png': self.send_error(404); return
        self.send_response(200); self.end_headers(); self.wfile.write(Path(w.__file__).with_name('wiim_logo.png').read_bytes())

server=ThreadingHTTPServer(('127.0.0.1',0),Handler)
threading.Thread(target=server.serve_forever,daemon=True).start()
base='http://127.0.0.1:%s/'%server.server_port
device={'services':{'urn:schemas-upnp-org:service:ContentDirectory:1':base+'ctl'}}
items=w.browse(device,'0',with_art=True)
assert items[0][4]==base+'song.flac' and items[0][5]=='Album'
with tempfile.TemporaryDirectory() as tmp, patch.object(w,'CFG',Path(tmp)/'config'),patch.object(w.App,'scan'),patch.object(w.App,'poll'),patch.object(w.App,'start_logos'),patch.object(w.App,'refresh_system_volume'),patch.object(w,'PCPlayer'):
    root=tk.Tk(); a=w.App(root); a.pc.mute=False; a.pc.volume=25; a.select_pc()
    a.items=items; a.tree.insert('','end',iid='0'); a.tree.selection_set('0')
    jobs=[]
    def finish():
        work,done=jobs.pop(0); done(work())
    with patch.object(a,'submit',side_effect=lambda work,done,fail=None:jobs.append((work,done))),patch.object(w.nowplaying,'lookup',return_value=Image.new('RGB',(200,200),'green')) as lookup:
        a.open_item(); finish(); assert a.art.width()==390 and not lookup.called
        a.pc.poll.return_value={'state':'playing','metadata':{}}
        a.pc_refresh(); assert a.track.cget('text')=='Song' and 'Band' in a.artist.cget('text')
        a.items=[items[0][:6]+((),)]
        a.path=[('x','Album',(base+'art/Album%20Cover.png',))]
        a.open_item(); finish(); assert a.art and not lookup.called
        a.path=[]; a.open_item(); finish(); lookup.assert_called_once_with('Band','Song')
        a.items=items; a.open_item(); a.play_url(w.DANISH_RADIO[0][2]); finish()
        assert a.cover_station=='DR P1'
        a.pc_mode=False; a.ip='192.0.2.1'
        with patch.object(w,'checked',return_value='OK'):
            a.open_item(); finish(); finish()
            a.update_player({'status':'play','currentURI':base+'song.flac'}, {})
            assert a.art and a.track.cget('text')=='Song'
    a.close()
server.shutdown(); server.server_close()
print('DLNA covers and playback OK')

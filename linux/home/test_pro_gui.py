import tempfile, tkinter as tk, io
from pathlib import Path
from unittest.mock import patch
from PIL import Image
import wiimhome as w
with tempfile.TemporaryDirectory() as temp, patch.object(w,'CFG',Path(temp)/'settings.json'), patch.object(w.App,'scan'), patch.object(w.App,'poll'):
    root=tk.Tk(); app=w.App(root); root.update()
    app.ip='192.168.1.10'; url=w.DANISH_RADIO[10][2]
    app.update_player({'status':'play','currentURI':url,'vol':'25'},{}); app.update_player({'status':'play','currentURI':url,'vol':'25'},{}); assert app.cfg['station_counts']['NOVA']==1
    assert app.cfg['history'][0]['title']=='NOVA'; assert app.personal.winfo_children()
    out=io.BytesIO(); Image.new('RGB',(40,40),'blue').save(out,format='PNG'); old=app.art; app.update_logo('NOVA',w.image_bytes(out.getvalue())); assert app.art is not old and app.logo_path('NOVA').exists()
    app.devices={'Main • 192.168.1.10':app.ip,'Mini • 192.168.1.11':'192.168.1.11'}; state={'follower':False,'master':app.ip,'members':{'192.168.1.11':{}},'info':{}}; app.render_group(state); app.room_level.set(17)
    with patch.object(w.messagebox,'askyesno',return_value=True),patch.object(app,'submit') as submit,patch.object(w,'group_state',return_value=state),patch.object(w,'room_volume') as volume:
        app.set_rooms(True); work,done,fail=submit.call_args.args; done(work()); assert volume.call_count==2; assert '2 enheder' in app.room_status.cget('text')
    with patch.object(w.simpledialog,'askstring',return_value='Huset'):
        app.save_group(); assert app.cfg['saved_groups']['Huset']['master']==app.ip
    with patch.object(app,'transport') as transport: app.tray_action('play'); transport.assert_called_once_with('onepause')
    app.tray_action('ready'); root.update(); assert root.state()=='withdrawn'; app.tray_action('show'); root.update(); assert root.state()=='normal'
    app.close()
print('Professional GUI tests OK')

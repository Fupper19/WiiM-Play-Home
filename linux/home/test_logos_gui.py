import tkinter as tk
import tempfile
from pathlib import Path
from unittest.mock import patch
import wiimhome as w

with tempfile.TemporaryDirectory() as temp, patch.object(w,'CFG',Path(temp)/'cfg.json'), patch.object(w.App,'scan'), patch.object(w.App,'poll'):
    root=tk.Tk()
    app=w.App(root)
    app.show_page('radio')
    root.update()
    assert len(set(w.DR_LOGOS.values()))==7
    with patch.object(w,'station_image',side_effect=AssertionError):
        for name in w.DR_LOGOS:
            for size in (48,76,328):
                assert app.logo_image(name,size).size==(size,size)
    name='Radio Als'
    app.fixed_radio.selection_set('9')
    app.show_station(name)
    old=app.art
    first=(w.LOGO_DIR/'DR_P1.png').read_bytes()
    second=(w.LOGO_DIR/'DR_P2.png').read_bytes()
    app.update_logo(name,first,automatic=True)
    assert app.art is not old and app.fixed_radio.selection()==('9',)
    app.update_logo(name,second)
    app.update_logo(name,first,automatic=True)
    assert app.logo_path(name).read_bytes()==second
    with patch.object(app,'submit') as submit:
        app.auto_logos.set(False)
        app.toggle_logos()
        submit.assert_not_called()
        app.auto_logos.set(True)
        app.toggle_logos()
        with patch.object(w,'public_logo_for_station',return_value=first) as lookup:
            work,done,fail=submit.call_args.args
            done(work())
            assert lookup.call_args.args[0]=='RADIO IIII'
    app.close()
print('Logo GUI tests OK')

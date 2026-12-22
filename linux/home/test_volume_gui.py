"""Regression tests with actual Tk controls and mocked device I/O."""
import tkinter as tk
from unittest.mock import patch
import wiimhome as w

root=tk.Tk()
with patch.object(w.App,'scan'), patch.object(w.App,'poll'):
    app=w.App(root); app.ip='192.168.1.10'; root.update()
    app.update_player({'vol':'25'}, {})
    assert app.vol.instate(['!disabled']) and round(app.vol.get())==25
    assert app.volume_pending is None
    old_revision=app.volume_revision
    jobs=[]
    def submit(work,done=None,fail=None): jobs.append((work,done,fail))
    def flush():
        if app.volume_timer is not None: root.after_cancel(app.volume_timer)
        app.send_volume()
    with patch.object(app,'submit',side_effect=submit), patch.object(w,'checked',return_value='OK') as checked:
        app.volplus.invoke(); assert app.voltext.cget('text')=='27 %'
        app.update_player({'vol':'25'}, {}, volume_revision=old_revision)
        assert round(app.vol.get())==27
        flush(); assert len(jobs)==1
        app.volplus.invoke(); app.volplus.invoke(); flush(); assert len(jobs)==1
        work,done,fail=jobs.pop(0); done(work()); checked.assert_called_once_with(app.ip,'setPlayerCmd:vol:27')
        assert len(jobs)==1
        work,done,fail=jobs.pop(0); done(work()); assert checked.call_args.args==(app.ip,'setPlayerCmd:vol:31')
        assert app.voltext.cget('text')=='31 %'
        app.update_player({'vol':'30'}, {}, volume_revision=app.volume_revision)
        assert round(app.vol.get())==30 and app.volume_pending is None
        app.vol.set(34); assert app.volume_pending==34
        flush(); work,done,fail=jobs.pop(0); done(work()); assert checked.call_args.args==(app.ip,'setPlayerCmd:vol:34')
        app.volminus.invoke(); flush(); work,done,fail=jobs.pop(0); done(work()); assert checked.call_args.args==(app.ip,'setPlayerCmd:vol:32')
        app.fixed_volume=True; app.volume_controls(); assert app.vol.instate(['disabled']) and 'Fast lydstyrke' in app.volume_hint.cget('text')
        app.volplus.invoke(); assert app.volume_pending is None and not jobs
        app.fixed_volume=False; app.volume_controls()
        app.renderers[app.ip]={'services':{'urn:schemas-upnp-org:service:RenderingControl:1':'http://192.168.1.10/control'}}
        app.volminus.invoke(); flush(); work,done,fail=jobs.pop(0)
        with patch.object(w,'checked',side_effect=RuntimeError('unsupported')), patch.object(w,'soap',return_value='OK') as soap:
            done(work()); soap.assert_called_once_with(app.renderers[app.ip],'RenderingControl','SetVolume',{'InstanceID':0,'Channel':'Master','DesiredVolume':30})
    app.close()
print('Volume regression tests OK')

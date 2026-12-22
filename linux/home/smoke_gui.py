import tkinter as tk
from unittest.mock import patch
import wiimhome as w
root=tk.Tk()
with patch.object(w.App,'scan'), patch.object(w.App,'poll'):
    app=w.App(root)
    app.update_player({'Title':'54657374','Artist':'417274697374','vol':'25','totlen':'120000','curpos':'30000','status':'play'}, {})
    root.update_idletasks()
    assert app.track.cget('text')=='Test'
    assert app.times.cget('text')=='0:30 / 2:00'
    assert app.voltext.cget('text')=='25 %'
    assert w.VERSION in root.title()
    with patch.object(w.messagebox,'showinfo') as show:
        app.show_about()
        about=show.call_args.args[1]
        assert 'Scott Shumate' in about and 'HDUUS' in about and 'GPL v3 eller nyere' in about
    app.cfg={'radio':[['Min gamle favorit','https://example.org/old.mp3']]}
    app.refresh_radio()
    assert len(app.fixed_radio.get_children())==len(w.RADIO_CATALOG)
    app.radio_search.set('radio als')
    assert len(app.fixed_radio.get_children())==1
    station=app.fixed_radio.get_children()[0]
    app.fixed_radio.selection_set(station)
    with patch.object(app,'play_url') as play:
        app.play_fixed_radio()
        play.assert_called_once_with('https://stream.maxpop.dk/radioals')
    with patch.object(app,'save') as save:
        app.favorite_fixed_radio(); app.favorite_fixed_radio()
        save.assert_called_once()
        assert len(app.cfg['radio'])==2
        assert app.cfg['radio'][0][0]=='Min gamle favorit'
        app.rlist.selection_set('1'); app.remove_radio()
        assert len(app.cfg['radio'])==1
        assert app.fixed_radio.exists(station)
    app.radio_search.set('')
    assert len(app.fixed_radio.get_children())==len(w.RADIO_CATALOG)
    for key, button in app.nav.items():
        button.invoke(); root.update_idletasks(); assert app.current_page==key
    app.show_page('home'); app.update_player({'status':'play'}, {})
    assert app.play_button.cget('text')=='Ⅱ' and 'Forbundet' in app.header_status.cget('text')
    app.connection('offline'); assert 'Ikke forbundet' in app.device_status.cget('text')
    root.geometry('1000x720'); root.update(); assert app.player.winfo_height()>=app.player.winfo_reqheight()
    app.close()
print('GUI smoke test OK')

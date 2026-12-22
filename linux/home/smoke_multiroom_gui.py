import tkinter as tk
from unittest.mock import patch
import wiimhome as w
from test_multiroom import MASTER, MINI, PRO
root=tk.Tk()
with patch.object(w.App,'scan'),patch.object(w.App,'poll'):
    app=w.App(root); app.ip=MASTER; app.devices={'Stue • '+MASTER:MASTER,'Mini • '+MINI:MINI,'Pro • '+PRO:PRO}; root.update_idletasks()
    jobs=[]
    def submit(work,done=None,fail=None): jobs.append((work,done,fail))
    def finish():
        work,done,fail=jobs.pop(0); done(work()); root.update_idletasks()
    empty={'follower':False,'master':MASTER,'members':{},'info':{}}
    group={'follower':False,'master':MASTER,'members':{MINI:{'name':'Mini'}},'info':{}}
    with patch.object(app,'submit',side_effect=submit),patch.object(w,'group_state',return_value=empty) as state:
        app.nav['multiroom'].invoke(); finish(); assert len(app.group_tree.get_children())==3
        app.group_tree.selection_set(MINI); app.group_controls(); assert app.group_add.instate(['!disabled'])
        with patch.object(w,'join_room') as join:
            app.group_add.invoke(); state.return_value=group; finish(); join.assert_called_once_with(MASTER,MINI)
        assert app.group_tree.set(MINI,'role')=='I gruppen'; assert '2 enheder' in app.group_summary.cget('text')
        assert app.group_remove.instate(['!disabled']) and app.group_disband.instate(['!disabled'])
        with patch.object(w,'remove_room') as remove:
            app.group_remove.invoke(); state.return_value=empty; finish(); remove.assert_called_once_with(MASTER,MINI)
        assert app.group_tree.set(MINI,'role')=='Ikke i denne gruppe'
        state.return_value={'follower':True,'master':PRO,'members':{},'info':{}}; app.refresh_group(); finish(); assert app.group_add.instate(['disabled']); assert 'Følger' in app.group_hint.cget('text')
    app.close()
print('Multiroom GUI tests OK')

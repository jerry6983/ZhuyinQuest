"""把兩位角色存成 Blender 檔和 GLB（靜態站姿）：python3 save_blend.py <輸出資料夾>（需要 pip install bpy）"""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
from stage import *
import teacher as T, kid as K
S = scene(64, (1200, 1000)); lights(S); C = (('鈴鈴老師', T, -1.9), ('小主角', K, 1.9))
for name, mod, x in C:
    m = mod.build(); O = put(S, m, name + '_'); col = bpy.data.collections.new(name); S.collection.children.link(col); e = bpy.data.objects.new(name, None); col.objects.link(e); e.location = (x, 0, 0)
    for n, o in O.items():
        S.collection.objects.unlink(o); col.objects.link(o); o.parent = e; o.hide_render = not mod.shown(n, 'smile'); o.hide_viewport = o.hide_render
camera(S, (0, 0, 3.0), 8.2, 0)
bpy.ops.wm.save_as_mainfile(filepath=os.path.join(sys.argv[1], 'zhuyin_characters.blend'), compress=True)
S.render.film_transparent = False; S.render.filepath = os.path.join(sys.argv[1], 'zhuyin_characters.png'); bpy.ops.render.render(write_still=True)

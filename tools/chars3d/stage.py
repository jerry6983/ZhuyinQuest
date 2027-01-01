"""把 Model 放進 Blender 算圖（跟柴柴同一組燈光）"""
import bpy, numpy as np, math
from mathutils import Vector
from kit import *


def scene(samples=24, size=(480, 960), scale=100):
    bpy.ops.wm.read_factory_settings(use_empty=True); S = bpy.context.scene
    S.render.engine = 'CYCLES'; S.cycles.samples = samples; S.cycles.use_denoising = True; S.render.film_transparent = True; S.view_settings.view_transform = 'Standard'; S.view_settings.exposure = .34; S.render.image_settings.color_mode = 'RGBA'
    S.cycles.max_bounces = 5; S.render.use_persistent_data = True
    W = bpy.data.worlds.new('w'); S.world = W; W.use_nodes = True; bg = next(n for n in W.node_tree.nodes if n.type == 'BACKGROUND'); bg.inputs[0].default_value = (1, .965, .91, 1); bg.inputs[1].default_value = .62
    S.render.resolution_x, S.render.resolution_y = size; S.render.resolution_percentage = scale
    return S


def lights(S, c=(0, 0, 3), k=1.0):
    def area(loc, e, s, col=(1, 1, 1)):
        l = bpy.data.lights.new('a', 'AREA'); l.energy = e * k; l.size = s; l.color = col; o = bpy.data.objects.new('a', l); S.collection.objects.link(o); o.location = Vector(c) + Vector(loc); o.rotation_euler = (-Vector(loc)).to_track_quat('-Z', 'Y').to_euler()
    area((-5, -7, 8), 540, 6, (1, .95, .87)); area((6, -6, 2), 120, 7); area((1, 6, 7), 200, 5)


def camera(S, center, width, yaw=0, el=6):
    """yaw 度：0 = 正面，90 = 從角色的左手邊看"""
    a, e = math.radians(yaw), math.radians(el); d = Vector((math.sin(a) * math.cos(e), -math.cos(a) * math.cos(e), math.sin(e)))
    cam = S.camera
    if not cam: cd = bpy.data.cameras.new('c'); cam = bpy.data.objects.new('c', cd); S.collection.objects.link(cam); S.camera = cam; cd.type = 'ORTHO'; cd.clip_end = 80
    cam.location = Vector(center) + d * 25; cam.rotation_euler = (-d).to_track_quat('-Z', 'Y').to_euler(); r = S.render
    cam.data.ortho_scale = width * max(1, r.resolution_y / r.resolution_x)


MATS = {}
def material(p):
    key = (p['hex'], p['rough'], p['coat'])
    if key in MATS and MATS[key].name in bpy.data.materials: return MATS[key]
    m = bpy.data.materials.new(p['hex']); m.use_nodes = True; b = next(n for n in m.node_tree.nodes if n.type == 'BSDF_PRINCIPLED')
    b.inputs['Base Color'].default_value = (*lin(p['hex']), 1); b.inputs['Roughness'].default_value = p['rough']; b.inputs['Coat Weight'].default_value = p['coat']; b.inputs['Coat Roughness'].default_value = .35
    if p['hex'] not in ('201817', 'FFFFFF'): b.inputs['Subsurface Weight'].default_value = .12; b.inputs['Subsurface Radius'].default_value = (.3, .15, .08); b.inputs['Subsurface Scale'].default_value = .2
    if p['hex'] == 'FFFFFF': b.inputs['Emission Color'].default_value = (1, 1, 1, 1); b.inputs['Emission Strength'].default_value = .6
    MATS[key] = m; return m


def put(S, model, prefix=''):
    O = {}; MATS.clear()
    for n, p in model.parts.items():
        me = bpy.data.meshes.new(prefix + n); me.from_pydata(p['v'].tolist(), [], p['f'].tolist()); me.shade_smooth(); me.materials.append(material(p)); o = bpy.data.objects.new(prefix + n, me); S.collection.objects.link(o); O[n] = o
    return O


def pose(model, O, bones, P, offset=(0, 0, 0)):
    M = solve(bones, P)
    for n, o in O.items():
        if o.hide_render: continue
        o.data.vertices.foreach_set('co', (skin(model.parts[n], M) + np.array(offset)).astype(np.float32).ravel()); o.data.update()

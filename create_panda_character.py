import bpy
import math
from mathutils import Vector


# Clean scene
bpy.ops.object.select_all(action='SELECT')
bpy.ops.object.delete(use_global=False)
for action in list(bpy.data.actions):
    bpy.data.actions.remove(action)


def mat(name, color, roughness=0.55, metallic=0.0):
    m = bpy.data.materials.get(name) or bpy.data.materials.new(name)
    m.diffuse_color = (*color, 1.0)
    m.use_nodes = True
    bsdf = m.node_tree.nodes.get('Principled BSDF')
    bsdf.inputs['Base Color'].default_value = (*color, 1.0)
    bsdf.inputs['Roughness'].default_value = roughness
    bsdf.inputs['Metallic'].default_value = metallic
    return m


WHITE = mat('Fur_White', (0.93, 0.84, 0.80), 0.82)
CREAM = mat('Muzzle_Cream', (1.0, 0.94, 0.90), 0.72)
DARK = mat('Fur_Dark', (0.16, 0.105, 0.10), 0.88)
PINK = mat('Hoodie_Pink', (0.96, 0.22, 0.31), 0.72)
PINK_LIGHT = mat('Hoodie_Highlight', (1.0, 0.40, 0.48), 0.6)
BLUSH = mat('Cheek_Blush', (1.0, 0.25, 0.32), 0.7)
BROWN = mat('Iris_Brown', (0.24, 0.075, 0.035), 0.4)
BLACK = mat('Eye_Black', (0.012, 0.008, 0.008), 0.35)
MOUTH = mat('Mouth_Interior', (0.25, 0.008, 0.012), 0.5)
TONGUE = mat('Tongue', (1.0, 0.18, 0.28), 0.58)
BOARD = mat('Clipboard_Frame', (1.0, 0.28, 0.35), 0.58)
PAPER = mat('Clipboard_Paper', (1.0, 0.94, 0.90), 0.68)
GREEN = mat('Check_Green', (0.08, 0.8, 0.06), 0.5)
GREY = mat('Line_Grey', (0.54, 0.42, 0.40), 0.65)


parts = {'body': [], 'head': [], 'arm.L': [], 'arm.R': [], 'leg.L': [], 'leg.R': [], 'clipboard': []}


def smooth(obj):
    if obj.type == 'MESH':
        for p in obj.data.polygons:
            p.use_smooth = True


def uv(name, loc, scale, material, group=None, rot=(0, 0, 0), seg=48, rings=32):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=seg, ring_count=rings, location=loc, rotation=rot)
    o = bpy.context.object
    o.name = name
    o.scale = scale
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    smooth(o)
    o.data.materials.append(material)
    if group:
        parts[group].append(o)
    return o


def rounded_cube(name, loc, scale, material, bevel=0.18, group=None, rot=(0, 0, 0)):
    bpy.ops.mesh.primitive_cube_add(location=loc, rotation=rot)
    o = bpy.context.object
    o.name = name
    o.scale = scale
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    bev = o.modifiers.new('Soft_Rounded_Edges', 'BEVEL')
    bev.width = bevel
    bev.segments = 5
    bpy.context.view_layer.objects.active = o
    bpy.ops.object.modifier_apply(modifier=bev.name)
    smooth(o)
    o.data.materials.append(material)
    if group:
        parts[group].append(o)
    return o


def curve_obj(name, points, bevel, material, group=None):
    c = bpy.data.curves.new(name, 'CURVE')
    c.dimensions = '3D'
    c.resolution_u = 2
    c.bevel_depth = bevel
    c.bevel_resolution = 4
    spl = c.splines.new('BEZIER')
    spl.bezier_points.add(len(points) - 1)
    for bp, co in zip(spl.bezier_points, points):
        bp.co = co
        bp.handle_left_type = 'AUTO'
        bp.handle_right_type = 'AUTO'
    o = bpy.data.objects.new(name, c)
    bpy.context.collection.objects.link(o)
    o.data.materials.append(material)
    if group:
        parts[group].append(o)
    return o


# Body under hoodie and belly
uv('Body_Base', (0, 0.25, 3.25), (2.1, 1.32, 2.45), WHITE, 'body')
uv('Hoodie_Torso', (0, -0.03, 4.15), (2.28, 1.45, 1.76), PINK, 'body')
uv('Belly_White', (0, -1.22, 2.72), (1.52, 0.34, 1.65), CREAM, 'body')

# Hood rim behind head
uv('Hood_Back', (0, 0.02, 5.15), (2.45, 1.40, 1.28), PINK_LIGHT, 'body')

# Head and ears
uv('Head', (0, -0.18, 6.55), (2.68, 1.72, 2.28), WHITE, 'head')
uv('Ear_L', (-1.93, 0.15, 8.05), (1.0, 0.62, 1.08), DARK, 'head', rot=(0.08, -0.18, -0.22))
uv('Ear_R', (1.93, 0.15, 8.05), (1.0, 0.62, 1.08), DARK, 'head', rot=(0.08, 0.18, 0.22))

# Hair tufts
uv('Hair_Tuft_A', (-0.28, -0.12, 8.82), (0.36, 0.22, 0.68), WHITE, 'head', rot=(0.0, -0.62, -0.12), seg=32, rings=24)
uv('Hair_Tuft_B', (0.18, -0.10, 8.92), (0.32, 0.20, 0.61), WHITE, 'head', rot=(0.0, 0.50, 0.10), seg=32, rings=24)

# Eye patches (front faces camera at -Y)
uv('EyePatch_L', (-0.92, -1.66, 6.85), (0.78, 0.18, 1.02), DARK, 'head', rot=(0.05, -0.05, -0.24))
uv('EyePatch_R', (0.95, -1.66, 6.95), (0.82, 0.18, 1.00), DARK, 'head', rot=(0.04, 0.04, 0.25))

# Open eye with layered glossy shapes
uv('EyeWhite_L', (-0.86, -1.86, 6.93), (0.47, 0.15, 0.62), CREAM, 'head')
uv('Iris_L', (-0.82, -2.02, 6.91), (0.31, 0.10, 0.42), BROWN, 'head')
uv('Pupil_L', (-0.80, -2.10, 6.92), (0.15, 0.07, 0.23), BLACK, 'head')
uv('EyeHighlight_L', (-0.70, -2.18, 7.16), (0.095, 0.035, 0.12), CREAM, 'head', seg=24, rings=16)

# Wink arc
curve_obj('Wink_R', [(0.55, -1.93, 7.05), (0.93, -2.03, 7.25), (1.31, -1.93, 7.08)], 0.075, BLACK, 'head')

# Muzzle, nose and smile
uv('Muzzle_L', (-0.40, -1.78, 5.93), (0.72, 0.24, 0.58), CREAM, 'head')
uv('Muzzle_R', (0.40, -1.78, 5.93), (0.72, 0.24, 0.58), CREAM, 'head')
uv('Nose', (0, -2.10, 6.30), (0.42, 0.20, 0.27), DARK, 'head')
uv('Open_Mouth', (0, -1.99, 5.63), (0.78, 0.15, 0.72), MOUTH, 'head')
uv('Tongue', (0, -2.13, 5.35), (0.54, 0.10, 0.35), TONGUE, 'head')
curve_obj('Smile_L', [(-0.05, -2.14, 6.08), (-0.25, -2.18, 5.86), (-0.48, -2.10, 5.93)], 0.038, DARK, 'head')
curve_obj('Smile_R', [(0.05, -2.14, 6.08), (0.25, -2.18, 5.86), (0.48, -2.10, 5.93)], 0.038, DARK, 'head')

# Blush
uv('Blush_L', (-1.72, -1.78, 5.95), (0.48, 0.08, 0.25), BLUSH, 'head')
uv('Blush_R', (1.72, -1.78, 5.95), (0.48, 0.08, 0.25), BLUSH, 'head')

# Legs and feet
uv('Leg_L', (-1.35, -0.30, 2.15), (0.95, 1.00, 1.32), DARK, 'leg.L', rot=(0.12, 0, -0.12))
uv('Leg_R', (1.35, -0.30, 2.15), (0.95, 1.00, 1.32), DARK, 'leg.R', rot=(0.12, 0, 0.12))

# Sleeves and hands
uv('Sleeve_L', (-1.72, -0.76, 4.10), (0.78, 0.72, 1.32), PINK, 'arm.L', rot=(0.15, -0.25, -0.38))
uv('Sleeve_R', (1.72, -0.76, 4.10), (0.78, 0.72, 1.32), PINK, 'arm.R', rot=(0.15, 0.25, 0.38))
uv('Cuff_L', (-1.55, -1.36, 3.65), (0.68, 0.25, 0.73), PINK_LIGHT, 'arm.L')
uv('Cuff_R', (1.55, -1.36, 3.65), (0.68, 0.25, 0.73), PINK_LIGHT, 'arm.R')
uv('Hand_L', (-1.32, -1.75, 3.62), (0.66, 0.50, 0.77), DARK, 'arm.L', rot=(0.15, 0, -0.25))
uv('Hand_R', (1.32, -1.75, 3.62), (0.66, 0.50, 0.77), DARK, 'arm.R', rot=(0.15, 0, 0.25))

# Clipboard frame, paper and clip
rounded_cube('Clipboard_Frame', (0, -2.12, 3.52), (1.62, 0.18, 1.66), BOARD, 0.25, 'clipboard')
rounded_cube('Clipboard_Paper', (0, -2.34, 3.50), (1.34, 0.055, 1.36), PAPER, 0.18, 'clipboard')
rounded_cube('Clipboard_Clip', (0, -2.45, 5.11), (0.65, 0.10, 0.27), PINK_LIGHT, 0.13, 'clipboard')
rounded_cube('Clipboard_Tab', (0, -2.33, 5.39), (0.38, 0.09, 0.18), PINK_LIGHT, 0.09, 'clipboard')

# Checklist details
curve_obj('Check_1', [(-0.94, -2.48, 4.10), (-0.72, -2.51, 3.84), (-0.35, -2.50, 4.30)], 0.075, GREEN, 'clipboard')
curve_obj('Check_2', [(-0.94, -2.48, 3.22), (-0.72, -2.51, 2.96), (-0.35, -2.50, 3.42)], 0.075, GREEN, 'clipboard')
rounded_cube('Line_1', (0.62, -2.48, 4.05), (0.58, 0.035, 0.09), GREY, 0.08, 'clipboard')
rounded_cube('Line_2', (0.62, -2.48, 3.18), (0.58, 0.035, 0.09), GREY, 0.08, 'clipboard')

# Armature for app animation
bpy.ops.object.armature_add(enter_editmode=True, location=(0, 0, 0))
rig = bpy.context.object
rig.name = 'Panda_Rig'
rig.data.name = 'Panda_Rig_Data'
base = rig.data.edit_bones[0]
base.name = 'root'
base.head = (0, 0, 0.55)
base.tail = (0, 0, 1.65)

def bone(name, head, tail, parent='root'):
    b = rig.data.edit_bones.new(name)
    b.head, b.tail = head, tail
    b.parent = rig.data.edit_bones.get(parent)
    return b

bone('body', (0, 0, 1.6), (0, 0, 4.8))
bone('head', (0, 0, 4.8), (0, 0, 7.3), 'body')
bone('arm.L', (-1.0, 0, 4.7), (-1.75, -0.35, 3.6), 'body')
bone('arm.R', (1.0, 0, 4.7), (1.75, -0.35, 3.6), 'body')
bone('leg.L', (-0.65, 0, 2.4), (-1.3, 0, 0.9), 'body')
bone('leg.R', (0.65, 0, 2.4), (1.3, 0, 0.9), 'body')
bone('clipboard', (0, -1.7, 4.6), (0, -1.7, 3.0), 'body')
bpy.ops.object.mode_set(mode='OBJECT')
rig.show_in_front = True
rig.data.display_type = 'OCTAHEDRAL'

def parent_to_bone(obj, bone_name):
    world_matrix = obj.matrix_world.copy()
    obj.parent = rig
    obj.parent_type = 'BONE'
    obj.parent_bone = bone_name
    obj.matrix_world = world_matrix

for group, objs in parts.items():
    for obj in objs:
        parent_to_bone(obj, group)

# Simple loopable idle + friendly wave action
bpy.context.view_layer.objects.active = rig
rig.select_set(True)
bpy.ops.object.mode_set(mode='POSE')
for pb in rig.pose.bones:
    pb.rotation_mode = 'XYZ'

def key(frame, root_z=0.0, head_z=0.0, head_x=0.0, arm_l=0.0, arm_r=0.0):
    rig.pose.bones['root'].location.z = root_z
    rig.pose.bones['root'].keyframe_insert('location', frame=frame)
    rig.pose.bones['head'].rotation_euler = (head_x, 0, head_z)
    rig.pose.bones['head'].keyframe_insert('rotation_euler', frame=frame)
    rig.pose.bones['arm.L'].rotation_euler = (0, 0, arm_l)
    rig.pose.bones['arm.L'].keyframe_insert('rotation_euler', frame=frame)
    rig.pose.bones['arm.R'].rotation_euler = (0, 0, arm_r)
    rig.pose.bones['arm.R'].keyframe_insert('rotation_euler', frame=frame)

key(1, 0.0, -0.04, 0.0, 0.0, 0.0)
key(20, 0.06, 0.06, -0.025, -0.10, 0.08)
key(35, 0.10, -0.08, 0.02, 0.18, -0.05)
key(50, 0.06, 0.07, -0.02, -0.13, 0.06)
key(70, 0.0, -0.04, 0.0, 0.0, 0.0)
bpy.ops.object.mode_set(mode='OBJECT')
if rig.animation_data and rig.animation_data.action:
    rig.animation_data.action.name = 'Panda_Idle_Wave'

# Ground, camera and soft studio lights
rounded_cube('Ground', (0, 1.0, 0.42), (4.6, 3.2, 0.28), mat('Ground_Mat', (0.92, 0.86, 0.91), 0.85), 0.28)

def point_camera(obj, target):
    direction = Vector(target) - obj.location
    obj.rotation_euler = direction.to_track_quat('-Z', 'Y').to_euler()

bpy.ops.object.camera_add(location=(0, -18.5, 5.25))
cam = bpy.context.object
cam.name = 'Camera_App_Portrait'
cam.data.lens = 55
point_camera(cam, (0, 0, 4.65))
bpy.context.scene.camera = cam

def area(name, loc, energy, size, color):
    bpy.ops.object.light_add(type='AREA', location=loc)
    l = bpy.context.object
    l.name = name
    l.data.energy = energy
    l.data.shape = 'DISK'
    l.data.size = size
    l.data.color = color
    point_camera(l, (0, 0, 4.6))

area('Key_Softbox', (-5.0, -7.0, 10.0), 1150, 5.0, (1.0, 0.78, 0.75))
area('Fill_Softbox', (5.0, -5.0, 7.0), 850, 4.0, (0.72, 0.82, 1.0))
area('Rim_Light', (0, 3.0, 9.0), 1000, 3.0, (1.0, 0.48, 0.52))

scene = bpy.context.scene
scene.frame_start = 1
scene.frame_end = 70
scene.frame_set(1)
scene.render.engine = 'BLENDER_EEVEE'
scene.render.resolution_x = 640
scene.render.resolution_y = 640
scene.render.resolution_percentage = 100
scene.render.image_settings.file_format = 'PNG'
scene.render.film_transparent = True
scene.render.filepath = r'C:\Users\shiva\Documents\pockit\panda_preview.png'
scene.world.color = (0.035, 0.025, 0.045)

# Color management for a polished app-character look
scene.view_settings.look = 'AgX - Medium High Contrast'

# Organize selection and save
bpy.ops.object.select_all(action='DESELECT')
rig.select_set(True)
bpy.context.view_layer.objects.active = rig
bpy.ops.wm.save_as_mainfile(filepath=r'C:\Users\shiva\Documents\pockit\panda_app_character.blend')
bpy.ops.render.render(write_still=True)
scene.frame_set(1)
bpy.ops.object.select_all(action='DESELECT')

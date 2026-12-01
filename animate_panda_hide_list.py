import bpy
import math
from mathutils import Vector


scene = bpy.context.scene
rig = bpy.data.objects.get('Panda_Rig')
if rig is None:
    raise RuntimeError('Panda_Rig not found')


def principled(material_name):
    material = bpy.data.materials.get(material_name)
    if not material or not material.use_nodes:
        return None
    return next((node for node in material.node_tree.nodes if node.type == 'BSDF_PRINCIPLED'), None)


def tune(material_name, color, roughness=0.58, coat=0.0):
    material = bpy.data.materials.get(material_name)
    node = principled(material_name)
    if not material or not node:
        return
    material.diffuse_color = (*color, 1.0)
    if 'Base Color' in node.inputs:
        node.inputs['Base Color'].default_value = (*color, 1.0)
    if 'Roughness' in node.inputs:
        node.inputs['Roughness'].default_value = roughness
    if 'Coat Weight' in node.inputs:
        node.inputs['Coat Weight'].default_value = coat
    if 'Coat Roughness' in node.inputs:
        node.inputs['Coat Roughness'].default_value = 0.32


# Richer app-friendly palette.
tune('Fur_White', (0.94, 0.78, 0.68), 0.72)
tune('Muzzle_Cream', (1.0, 0.90, 0.80), 0.64)
tune('Fur_Dark', (0.095, 0.035, 0.030), 0.76)
tune('Hoodie_Pink', (0.95, 0.055, 0.16), 0.52, 0.12)
tune('Hoodie_Highlight', (1.0, 0.20, 0.30), 0.46, 0.18)
tune('Cheek_Blush', (1.0, 0.12, 0.22), 0.58)
tune('Iris_Brown', (0.32, 0.055, 0.018), 0.30, 0.2)
tune('Eye_Black', (0.006, 0.003, 0.003), 0.25, 0.22)
tune('Mouth_Interior', (0.24, 0.003, 0.01), 0.42)
tune('Tongue', (1.0, 0.06, 0.16), 0.42, 0.08)
tune('Clipboard_Frame', (1.0, 0.075, 0.18), 0.44, 0.18)
tune('Clipboard_Paper', (1.0, 0.90, 0.79), 0.58)
tune('Check_Green', (0.03, 0.82, 0.08), 0.42, 0.08)
tune('Line_Grey', (0.48, 0.29, 0.27), 0.56)
tune('Ground_Mat', (0.26, 0.08, 0.18), 0.72)

# Preserve the earlier idle action for later reuse.
if rig.animation_data and rig.animation_data.action:
    rig.animation_data.action.use_fake_user = True
rig.animation_data_clear()

# Use a world-space controller for an easy-to-edit, readable clipboard arc.
ctrl = bpy.data.objects.get('Clipboard_CTRL')
if ctrl:
    bpy.data.objects.remove(ctrl, do_unlink=True)
ctrl = bpy.data.objects.new('Clipboard_CTRL', None)
bpy.context.collection.objects.link(ctrl)
ctrl.empty_display_type = 'CUBE'
ctrl.empty_display_size = 0.55
ctrl.hide_render = True

clipboard_names = [
    'Clipboard_Frame', 'Clipboard_Paper', 'Clipboard_Clip', 'Clipboard_Tab',
    'Check_1', 'Check_2', 'Line_1', 'Line_2'
]
for name in clipboard_names:
    obj = bpy.data.objects.get(name)
    if obj:
        world = obj.matrix_world.copy()
        obj.parent = ctrl
        obj.parent_type = 'OBJECT'
        obj.parent_bone = ''
        obj.matrix_world = world

# Rig animation: anticipate, lift, twist, follow-through, settle.
bpy.context.view_layer.objects.active = rig
rig.select_set(True)
for pb in rig.pose.bones:
    pb.rotation_mode = 'XYZ'

pose_names = ['root', 'body', 'head', 'arm.L', 'arm.R', 'leg.L', 'leg.R']
for name in pose_names:
    pb = rig.pose.bones.get(name)
    if pb:
        pb.location = (0, 0, 0)
        pb.rotation_euler = (0, 0, 0)
        pb.scale = (1, 1, 1)


def pose_key(frame, root_z=0.0, body=(0, 0, 0), head=(0, 0, 0), arm_l=(0, 0, 0), arm_r=(0, 0, 0), squash=(1, 1, 1)):
    root = rig.pose.bones['root']
    root.location = (0, 0, root_z)
    root.scale = squash
    root.keyframe_insert('location', frame=frame)
    root.keyframe_insert('scale', frame=frame)
    for bone_name, rotation in [('body', body), ('head', head), ('arm.L', arm_l), ('arm.R', arm_r)]:
        pb = rig.pose.bones[bone_name]
        pb.rotation_euler = rotation
        pb.keyframe_insert('rotation_euler', frame=frame)


pose_key(1)
pose_key(10)
pose_key(18, -0.10, body=(0.02, 0.0, -0.06), head=(-0.02, 0.0, 0.10), arm_l=(0.0, 0.0, 0.12), arm_r=(0.0, 0.0, -0.12), squash=(1.04, 1.04, 0.94))
pose_key(28, 0.10, body=(-0.03, 0.0, 0.08), head=(0.03, 0.0, -0.08), arm_l=(-0.08, 0.06, -0.22), arm_r=(-0.12, -0.08, 0.30), squash=(0.97, 0.97, 1.05))
pose_key(42, 0.04, body=(0.0, 0.10, -0.18), head=(0.0, -0.06, 0.18), arm_l=(0.05, 0.12, -0.55), arm_r=(-0.18, -0.18, 0.78))
pose_key(58, 0.02, body=(0.0, 0.12, -0.12), head=(0.0, -0.08, 0.12), arm_l=(0.10, 0.05, -0.28), arm_r=(-0.28, -0.22, 1.05))
pose_key(72, -0.04, body=(0.0, 0.02, 0.05), head=(0.0, 0.02, -0.08), arm_l=(0.02, 0.0, 0.08), arm_r=(-0.08, 0.0, 0.20), squash=(1.02, 1.02, 0.97))
pose_key(88, 0.0, body=(0, 0, 0), head=(0.0, 0.0, 0.04), arm_l=(0, 0, 0), arm_r=(0, 0, 0))
pose_key(104, 0.0, body=(0, 0, 0), head=(0, 0, 0), arm_l=(0, 0, 0), arm_r=(0, 0, 0))

if rig.animation_data and rig.animation_data.action:
    rig.animation_data.action.name = 'Panda_Hide_List'

# Clipboard controller arc: lift, pass around the right side, move behind the body.
ctrl.rotation_mode = 'XYZ'


def ctrl_key(frame, loc, rot, scale=(1, 1, 1)):
    ctrl.location = loc
    ctrl.rotation_euler = rot
    ctrl.scale = scale
    ctrl.keyframe_insert('location', frame=frame)
    ctrl.keyframe_insert('rotation_euler', frame=frame)
    ctrl.keyframe_insert('scale', frame=frame)


ctrl_key(1, (0, 0, 0), (0, 0, 0))
ctrl_key(10, (0, 0, 0), (0, 0, 0))
ctrl_key(20, (0.0, 0.05, 0.38), (-0.03, 0.0, 0.0), (0.98, 1.0, 1.03))
ctrl_key(34, (1.35, 0.95, 0.55), (-0.10, 0.18, -0.22), (0.94, 1.0, 1.02))
ctrl_key(48, (2.20, 2.35, 0.38), (-0.08, 0.42, -0.52), (0.93, 1.0, 0.98))
ctrl_key(62, (1.15, 3.72, 0.14), (0.02, 0.18, -0.18), (0.97, 1.0, 0.97))
ctrl_key(76, (0.18, 4.38, 0.05), (0, 0, 0.03))
ctrl_key(88, (0.0, 4.50, 0.02), (0, 0, 0))
ctrl_key(104, (0.0, 4.50, 0.02), (0, 0, 0))
if ctrl.animation_data and ctrl.animation_data.action:
    ctrl.animation_data.action.name = 'Clipboard_Hide_Behind_Back'

# One playful blink during the fast swing.
blink_objects = ['EyeWhite_L', 'Iris_L', 'Pupil_L', 'EyeHighlight_L']
for name in blink_objects:
    obj = bpy.data.objects.get(name)
    if not obj:
        continue
    obj.scale = (1, 1, 1)
    obj.keyframe_insert('scale', frame=36)
    obj.scale = (1, 1, 0.12)
    obj.keyframe_insert('scale', frame=40)
    obj.scale = (1, 1, 1)
    obj.keyframe_insert('scale', frame=45)
    if obj.animation_data and obj.animation_data.action:
        obj.animation_data.action.name = f'{name}_Blink'

scene.frame_start = 1
scene.frame_end = 104
scene.render.engine = 'BLENDER_EEVEE'
scene.render.resolution_x = 640
scene.render.resolution_y = 640
scene.render.resolution_percentage = 100
scene.render.image_settings.file_format = 'PNG'
scene.render.film_transparent = True
scene.render.filepath = r'C:\Users\shiva\Documents\pockit\panda_hide_list_preview.png'
scene.view_settings.look = 'AgX - Medium High Contrast'
scene.view_settings.exposure = 0.35
scene.frame_set(34)
bpy.ops.wm.save_as_mainfile(filepath=r'C:\Users\shiva\Documents\pockit\panda_app_character.blend')
bpy.ops.render.render(write_still=True)
scene.frame_set(1)
bpy.ops.wm.save_as_mainfile(filepath=r'C:\Users\shiva\Documents\pockit\panda_app_character.blend')
print('Panda_Hide_List ready:', scene.frame_start, scene.frame_end)

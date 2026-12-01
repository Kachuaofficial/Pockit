"""Generate the editable Pockit panda mascot, studio scene, preview and GLB export."""

import bpy
import math
import os
from mathutils import Vector


ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
OUT = os.path.join(ROOT, "artifacts", "blender")
os.makedirs(OUT, exist_ok=True)


def reset_scene():
    bpy.ops.object.select_all(action="SELECT")
    bpy.ops.object.delete(use_global=False)
    for datablocks in (bpy.data.curves, bpy.data.meshes, bpy.data.materials, bpy.data.cameras, bpy.data.lights):
        pass


def mat(name, color, roughness=0.5, metallic=0.0, sheen=0.0):
    material = bpy.data.materials.new(name)
    material.diffuse_color = (*color, 1.0)
    material.use_nodes = True
    bsdf = material.node_tree.nodes.get("Principled BSDF")
    bsdf.inputs["Base Color"].default_value = (*color, 1.0)
    bsdf.inputs["Roughness"].default_value = roughness
    bsdf.inputs["Metallic"].default_value = metallic
    if "Coat Weight" in bsdf.inputs:
        bsdf.inputs["Coat Weight"].default_value = 0.16
    if "Sheen Weight" in bsdf.inputs:
        bsdf.inputs["Sheen Weight"].default_value = sheen
    return material


def smooth(obj):
    if obj.type == "MESH":
        for polygon in obj.data.polygons:
            polygon.use_smooth = True
    return obj


def sphere(name, location, scale, material, parent=None, rotation=(0, 0, 0), segments=64, rings=32):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=segments, ring_count=rings, location=location, rotation=rotation)
    obj = bpy.context.object
    obj.name = name
    obj.scale = scale
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    smooth(obj)
    obj.data.materials.append(material)
    if parent:
        obj.parent = parent
    bevel = obj.modifiers.new("Soft surface", "BEVEL")
    bevel.width = 0.015
    bevel.segments = 2
    return obj


def torus(name, location, major_radius, minor_radius, material, parent=None, rotation=(0, 0, 0), scale=(1, 1, 1)):
    bpy.ops.mesh.primitive_torus_add(
        major_radius=major_radius,
        minor_radius=minor_radius,
        major_segments=64,
        minor_segments=24,
        location=location,
        rotation=rotation,
    )
    obj = bpy.context.object
    obj.name = name
    obj.scale = scale
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    smooth(obj)
    obj.data.materials.append(material)
    if parent:
        obj.parent = parent
    return obj


def cylinder(name, location, radius, depth, material, parent=None, rotation=(math.pi / 2, 0, 0), scale=(1, 1, 1)):
    bpy.ops.mesh.primitive_cylinder_add(vertices=48, radius=radius, depth=depth, location=location, rotation=rotation)
    obj = bpy.context.object
    obj.name = name
    obj.scale = scale
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    smooth(obj)
    obj.data.materials.append(material)
    if parent:
        obj.parent = parent
    return obj


def curve(name, points, bevel, material, parent=None, cyclic=False):
    data = bpy.data.curves.new(name, "CURVE")
    data.dimensions = "3D"
    data.resolution_u = 12
    data.bevel_depth = bevel
    data.bevel_resolution = 6
    spline = data.splines.new("BEZIER")
    spline.bezier_points.add(len(points) - 1)
    for bp, point in zip(spline.bezier_points, points):
        bp.co = point
        bp.handle_left_type = "AUTO"
        bp.handle_right_type = "AUTO"
    spline.use_cyclic_u = cyclic
    obj = bpy.data.objects.new(name, data)
    bpy.context.collection.objects.link(obj)
    data.materials.append(material)
    if parent:
        obj.parent = parent
    return obj


def empty(name, location=(0, 0, 0), parent=None, size=0.35):
    obj = bpy.data.objects.new(name, None)
    bpy.context.collection.objects.link(obj)
    obj.location = location
    obj.empty_display_type = "CIRCLE"
    obj.empty_display_size = size
    if parent:
        obj.parent = parent
    return obj


def text_object(name, body, location, scale, material, parent=None, rotation=(math.pi / 2, 0, 0)):
    data = bpy.data.curves.new(name, "FONT")
    data.body = body
    data.align_x = "CENTER"
    data.align_y = "CENTER"
    data.extrude = 0.025
    data.bevel_depth = 0.012
    obj = bpy.data.objects.new(name, data)
    bpy.context.collection.objects.link(obj)
    obj.location = location
    obj.rotation_euler = rotation
    obj.scale = (scale, scale, scale)
    data.materials.append(material)
    if parent:
        obj.parent = parent
    return obj


def look_at(obj, target):
    direction = Vector(target) - obj.location
    obj.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()


reset_scene()

# Brand materials
ivory = mat("Panda Ivory", (0.96, 0.91, 0.88), roughness=0.62, sheen=0.08)
ivory_high = mat("Panda Highlight", (1.0, 0.975, 0.95), roughness=0.5)
charcoal = mat("Warm Charcoal", (0.105, 0.075, 0.075), roughness=0.52, sheen=0.1)
coral = mat("Pockit Coral", (0.93, 0.18, 0.34), roughness=0.48, sheen=0.18)
coral_light = mat("Pockit Coral Light", (1.0, 0.42, 0.55), roughness=0.42)
white = mat("Headphone White", (0.96, 0.95, 0.94), roughness=0.3)
eye_brown = mat("Eye Brown", (0.24, 0.095, 0.04), roughness=0.2)
eye_black = mat("Eye Black", (0.018, 0.012, 0.012), roughness=0.16)
blush = mat("Cheek Blush", (1.0, 0.30, 0.38), roughness=0.65)
tongue = mat("Tongue", (1.0, 0.22, 0.30), roughness=0.4)
plum = mat("Pockit Plum", (0.19, 0.035, 0.17), roughness=0.5)

# Pose controls: rotate these empties to make ad poses.
rig = empty("RIG_PockitPanda", size=0.65)
rig["usage"] = "Rotate CTRL_HEAD / CTRL_ARM_L / CTRL_ARM_R for ad poses"
body_ctrl = empty("CTRL_BODY", (0, 0, 2.5), rig, 0.55)
head_ctrl = empty("CTRL_HEAD", (0, 0, 4.15), body_ctrl, 0.48)
arm_l = empty("CTRL_ARM_L", (-0.88, -0.1, 2.75), body_ctrl, 0.32)
arm_r = empty("CTRL_ARM_R", (0.88, -0.1, 2.75), body_ctrl, 0.32)
phones_ctrl = empty("CTRL_HEADPHONES", (0, 0, 3.55), head_ctrl, 0.3)

# Hoodie/body
sphere("Hoodie torso", (0, 0.22, 2.43), (1.17, 0.72, 1.28), coral, body_ctrl)
sphere("Hood shadow", (0, 0.02, 3.19), (1.14, 0.48, 0.50), plum, body_ctrl)
sphere("Belly panel", (0, -0.53, 2.38), (0.72, 0.18, 0.84), coral_light, body_ctrl)
torus("Hood rim", (0, -0.08, 3.34), 0.93, 0.13, coral_light, body_ctrl, rotation=(math.pi / 2, 0, 0), scale=(1.0, 1.0, 0.70))

# Head and ears
sphere("Head", (0, 0, 4.18), (1.43, 1.02, 1.25), ivory, head_ctrl)
sphere("Forehead tuft 1", (-0.18, -0.15, 5.28), (0.24, 0.18, 0.16), ivory_high, head_ctrl, rotation=(0.1, -0.45, 0.15))
sphere("Forehead tuft 2", (0.06, -0.14, 5.34), (0.23, 0.16, 0.14), ivory_high, head_ctrl, rotation=(-0.08, 0.3, -0.2))
sphere("Ear L", (-1.10, 0.02, 5.06), (0.50, 0.36, 0.55), charcoal, head_ctrl, rotation=(0.04, -0.22, 0.16))
sphere("Ear R", (1.10, 0.02, 5.06), (0.50, 0.36, 0.55), charcoal, head_ctrl, rotation=(0.04, 0.22, -0.16))

# Eye patches, open eye and wink
sphere("Eye patch L", (-0.53, -0.92, 4.46), (0.48, 0.12, 0.60), charcoal, head_ctrl, rotation=(0, 0.12, -0.38))
sphere("Eye patch R", (0.53, -0.92, 4.46), (0.48, 0.12, 0.60), charcoal, head_ctrl, rotation=(0, -0.12, 0.38))
sphere("Eye white L", (-0.51, -1.055, 4.50), (0.245, 0.075, 0.29), ivory_high, head_ctrl)
sphere("Iris L", (-0.49, -1.13, 4.49), (0.15, 0.04, 0.19), eye_brown, head_ctrl)
sphere("Pupil L", (-0.48, -1.17, 4.49), (0.085, 0.025, 0.12), eye_black, head_ctrl)
sphere("Eye sparkle L", (-0.43, -1.20, 4.58), (0.037, 0.012, 0.05), white, head_ctrl)
curve("Winking eye", [(0.30, -1.15, 4.53), (0.50, -1.22, 4.42), (0.73, -1.14, 4.55)], 0.045, eye_black, head_ctrl)

# Muzzle and happy mouth
sphere("Muzzle L", (-0.22, -1.00, 3.98), (0.39, 0.18, 0.31), ivory_high, head_ctrl)
sphere("Muzzle R", (0.22, -1.00, 3.98), (0.39, 0.18, 0.31), ivory_high, head_ctrl)
sphere("Nose", (0, -1.22, 4.16), (0.19, 0.095, 0.13), charcoal, head_ctrl)
sphere("Open smile", (0, -1.12, 3.79), (0.31, 0.075, 0.25), eye_black, head_ctrl)
sphere("Tongue", (0, -1.19, 3.67), (0.22, 0.035, 0.11), tongue, head_ctrl)
curve("Smile crease L", [(-0.04, -1.25, 4.06), (-0.16, -1.25, 3.96), (-0.28, -1.18, 3.95)], 0.024, charcoal, head_ctrl)
curve("Smile crease R", [(0.04, -1.25, 4.06), (0.16, -1.25, 3.96), (0.28, -1.18, 3.95)], 0.024, charcoal, head_ctrl)

# Blush discs
sphere("Blush L", (-0.91, -1.01, 3.93), (0.27, 0.035, 0.15), blush, head_ctrl)
sphere("Blush R", (0.91, -1.01, 3.93), (0.27, 0.035, 0.15), blush, head_ctrl)

# Sleeves and paws, parented to arm controls for posing
sphere("Sleeve L", (-0.94, -0.28, 2.70), (0.48, 0.48, 0.80), coral, arm_l, rotation=(0.12, -0.42, -0.16))
sphere("Paw L", (-1.03, -0.67, 2.13), (0.49, 0.37, 0.40), charcoal, arm_l, rotation=(0.12, 0.0, -0.08))
sphere("Sleeve R", (0.94, -0.28, 2.70), (0.48, 0.48, 0.80), coral, arm_r, rotation=(0.12, 0.42, 0.16))
sphere("Paw R", (1.03, -0.67, 2.13), (0.49, 0.37, 0.40), charcoal, arm_r, rotation=(0.12, 0.0, 0.08))

# Hoodie details
curve("Drawstring L", [(-0.30, -0.69, 3.18), (-0.34, -0.82, 2.90), (-0.30, -0.83, 2.62)], 0.035, white, body_ctrl)
curve("Drawstring R", [(0.30, -0.69, 3.18), (0.34, -0.82, 2.90), (0.30, -0.83, 2.62)], 0.035, white, body_ctrl)
sphere("String tip L", (-0.30, -0.84, 2.58), (0.065, 0.045, 0.09), white, body_ctrl)
sphere("String tip R", (0.30, -0.84, 2.58), (0.065, 0.045, 0.09), white, body_ctrl)
text_object("Pockit chest mark", "P", (0, -0.755, 2.42), 0.34, white, body_ctrl)

# Headphones: curved headband and layered ear cups
curve("Headphone band", [(-1.02, 0.02, 3.56), (-1.34, 0.20, 4.53), (0, 0.40, 5.50), (1.34, 0.20, 4.53), (1.02, 0.02, 3.56)], 0.105, white, phones_ctrl)
curve("Headphone coral stripe", [(-1.03, -0.02, 3.58), (-1.28, 0.13, 4.52), (0, 0.31, 5.40), (1.28, 0.13, 4.52), (1.03, -0.02, 3.58)], 0.035, coral, phones_ctrl)
for side in (-1, 1):
    x = 1.02 * side
    cylinder(f"Headphone cup {'L' if side < 0 else 'R'}", (x, -0.42, 3.42), 0.37, 0.22, white, phones_ctrl, rotation=(math.pi / 2, 0, 0), scale=(1.0, 1.0, 1.12))
    cylinder(f"Headphone pad {'L' if side < 0 else 'R'}", (x, -0.56, 3.42), 0.27, 0.10, coral, phones_ctrl, rotation=(math.pi / 2, 0, 0))

# Feet peeking beneath hoodie
sphere("Foot L", (-0.55, 0.0, 1.35), (0.55, 0.62, 0.42), charcoal, body_ctrl)
sphere("Foot R", (0.55, 0.0, 1.35), (0.55, 0.62, 0.42), charcoal, body_ctrl)

# Studio floor and pastel backdrop shapes
floor_mat = mat("Studio Ivory", (0.985, 0.955, 0.92), roughness=0.78)
bpy.ops.mesh.primitive_plane_add(size=30, location=(0, 0, 0.90))
floor = bpy.context.object
floor.name = "Studio Floor"
floor.data.materials.append(floor_mat)

# Camera
bpy.ops.object.camera_add(location=(0, -11.7, 4.15))
camera = bpy.context.object
camera.name = "Camera_Ad_Front"
camera.data.lens = 58
camera.data.sensor_width = 36
look_at(camera, (0, 0, 3.20))
bpy.context.scene.camera = camera

# Lighting
def area_light(name, location, energy, size, color, target=(0, 0, 3)):
    data = bpy.data.lights.new(name, "AREA")
    data.energy = energy
    data.shape = "DISK"
    data.size = size
    data.color = color
    obj = bpy.data.objects.new(name, data)
    bpy.context.collection.objects.link(obj)
    obj.location = location
    look_at(obj, target)
    return obj


area_light("Key Softbox", (-4.2, -5.2, 7.2), 1100, 4.0, (1.0, 0.78, 0.72))
area_light("Fill Softbox", (4.6, -3.4, 5.2), 850, 3.2, (0.80, 0.86, 1.0))
area_light("Rim Light", (0.5, 2.7, 6.6), 1250, 2.6, (1.0, 0.36, 0.48))

# World and render
world = bpy.context.scene.world
world.use_nodes = True
world.node_tree.nodes["Background"].inputs["Color"].default_value = (0.035, 0.02, 0.03, 1)
world.node_tree.nodes["Background"].inputs["Strength"].default_value = 0.20

scene = bpy.context.scene
scene.render.engine = "BLENDER_EEVEE_NEXT"
scene.render.resolution_x = 1080
scene.render.resolution_y = 1080
scene.render.resolution_percentage = 100
scene.render.image_settings.file_format = "PNG"
scene.render.image_settings.color_mode = "RGBA"
scene.render.film_transparent = False
scene.render.filepath = os.path.join(OUT, "pockit_panda_preview.png")
scene.render.image_settings.color_depth = "8"
scene.view_settings.look = "AgX - Medium High Contrast"

# Metadata and reusable ad pose markers
rig["character"] = "Pockit Panda"
rig["version"] = "1.0"
rig["license_note"] = "Original mascot geometry generated for the Pockit project"

# Save master before exports.
blend_path = os.path.join(OUT, "pockit_panda_master.blend")
bpy.ops.wm.save_as_mainfile(filepath=blend_path)

# Render preview.
bpy.ops.render.render(write_still=True)

# Export GLB without studio floor/lights/camera.
for obj in bpy.context.scene.objects:
    obj.select_set(False)
for obj in bpy.context.scene.objects:
    if obj == rig or rig in obj.parent_recursive:
        obj.select_set(True)
bpy.context.view_layer.objects.active = rig
glb_path = os.path.join(OUT, "pockit_panda.glb")
bpy.ops.export_scene.gltf(filepath=glb_path, export_format="GLB", use_selection=True, export_apply=True)

# Restore selection and save once more.
bpy.ops.wm.save_as_mainfile(filepath=blend_path)
print(f"CREATED_BLEND={blend_path}")
print(f"CREATED_GLB={glb_path}")
print(f"CREATED_PREVIEW={scene.render.filepath}")

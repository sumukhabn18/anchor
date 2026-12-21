"""Run inside Blender to import a generated v26 realm and prepare art direction.
Usage (from project root):
  blender -b --python blender/blender_art_direct_realm.py -- sakura

Generates an EDITABLE .blend file with the GLB geometry, cinematic sun / fill
lighting and camera. It is NOT required by Anchor at runtime. Manually sculpt
and replace procedural meshes to attain photoreal visuals; then reexport glTF.
"""
import bpy,sys,math
from mathutils import Vector
from pathlib import Path
args=sys.argv[sys.argv.index('--')+1:] if '--' in sys.argv else []
realm=args[0] if args else 'sakura'
if realm not in ['sakura','sol','jade','chola','emerald','lotus','arcane','moonlit','celestial','skyglass','bazaar','infinity']:
    raise ValueError('Unknown realm: '+realm)
root=Path(__file__).resolve().parents[1]
path=root/'app/src/main/assets/worlds'/realm/(realm+'_master.glb')
if not path.exists():raise FileNotFoundError(path)
bpy.ops.object.select_all(action='SELECT');bpy.ops.object.delete(use_global=False)
bpy.ops.import_scene.gltf(filepath=str(path))
# The exported glb master is scaled and centered at -4 for Android's camera.
# A scene-level import retains glTF animations and PBR texture references.
bpy.context.scene.render.engine='CYCLES'
bpy.context.scene.cycles.samples=64
bpy.context.scene.render.resolution_x=1440
bpy.context.scene.render.resolution_y=1080
bpy.context.scene.render.resolution_percentage=100
scene=bpy.context.scene
scene.world.color=(.2,.23,.30)
# Filmic/AgX look suitable for comparing improved material work.
try:scene.view_settings.view_transform='AgX'
except Exception:pass
light_data=bpy.data.lights.new('Golden-hour sun',type='SUN')
light_data.energy=2.2;light_data.angle=math.radians(5)
sun=bpy.data.objects.new('Golden-hour sun',light_data)
scene.collection.objects.link(sun)
sun.rotation_euler=(math.radians(35),math.radians(-24),math.radians(-22))
for name,location,power,size in (
    ('Sky softbox',(-3,5,5),1900,7),
    ('Warm bounce',(4,-3,1),700,5)):
    light=bpy.data.lights.new(name,type='AREA')
    light.energy=power;light.shape='DISK';light.size=size
    obj=bpy.data.objects.new(name,light)
    scene.collection.objects.link(obj);obj.location=location
    direction=Vector((0,0,-4))-obj.location
    obj.rotation_euler=direction.to_track_quat('-Z','Y').to_euler()
camera_data=bpy.data.cameras.new('Cinematic orbit camera')
camera=bpy.data.objects.new('Cinematic orbit camera',camera_data)
scene.collection.objects.link(camera)
camera.location=(2.5,-2.9,-2.2)
look=Vector((0,0,-4))-camera.location
camera.rotation_euler=look.to_track_quat('-Z','Y').to_euler()
camera_data.lens=38
scene.camera=camera
out=root/'blender'/'editable_realms';out.mkdir(parents=True,exist_ok=True)
project=out/(realm+'_art_direction.blend')
bpy.ops.wm.save_as_mainfile(filepath=str(project))
print('Saved EDITABLE Blender project:',project)

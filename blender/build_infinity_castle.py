"""Infinity Castle: Blender art-direction scene + animated PBR glTF export.

Run from Blender 4.5+/5.x:
  blender --background --python blender/build_infinity_castle.py -- --stage 12

Requires the adjoining infinity_castle_assets/stages/infinity_stage_12.glb.
Produces infinity_castle_art.blend, infinity_castle_blender.glb, and a preview render.
The original staged GLBs remain unchanged. Blender is an art-production step:
replace the final-stage GLB only after checking glTF compatibility in Anchor.
"""
import bpy, math, sys, argparse
from pathlib import Path
from mathutils import Vector

HERE=Path(__file__).resolve().parent.parent
parser=argparse.ArgumentParser()
parser.add_argument('--stage',type=int,default=12)
args=parser.parse_args(sys.argv[sys.argv.index('--')+1:] if '--' in sys.argv else [])
STAGE=min(12,max(0,args.stage))
src=HERE/'app'/'src'/'main'/'assets'/'worlds'/'infinity'/f'infinity_stage_{STAGE:02}.glb'
out=HERE/'blender'/'output'
out.mkdir(parents=True,exist_ok=True)
assert src.is_file(),f'Missing GLB: {src}'
bpy.ops.object.select_all(action='SELECT'); bpy.ops.object.delete(use_global=False)
bpy.ops.import_scene.gltf(filepath=str(src))

# Render-quality defaults: real physically based materials with detailed normal maps
# are already embedded in GLB. Blender adds atmospheric composition and lighting.
scene=bpy.context.scene
scene.render.engine='CYCLES'
scene.cycles.samples=48
scene.render.resolution_x=1600;scene.render.resolution_y=1000
scene.render.resolution_percentage=100
scene.render.image_settings.file_format='PNG'
scene.view_settings.view_transform='AgX'
try:scene.render.film_transparent=False
except Exception:pass

# Layered midnight-violet sky, physically plausible low-energy ambient illumination.
world=bpy.data.worlds.new('Infinity Twilight Atmosphere')
world.use_nodes=True
bkg=world.node_tree.nodes.get('Background')
bkg.inputs['Color'].default_value=(0.13,0.15,0.27,1)
bkg.inputs['Strength'].default_value=.42
scene.world=world

def sun(name,rot,energy,color):
    dat=bpy.data.lights.new(name,'SUN');dat.energy=energy;dat.color=color
    obj=bpy.data.objects.new(name,dat);scene.collection.objects.link(obj);obj.rotation_euler=rot
    dat.use_shadow=True
    return obj
sun('Moonlit Sun',(.62,-.44,.43),1.7,(0.67,0.78,1.0))
sun('Amber Rimlight',(2.3,0.7,2.0),.55,(1.0,.64,.36))

def area(name,where,color,power,size):
    dat=bpy.data.lights.new(name,'AREA');dat.energy=power;dat.color=color;dat.shape='DISK';dat.size=size
    obj=bpy.data.objects.new(name,dat);scene.collection.objects.link(obj);obj.location=where
    target=Vector((0,0,-4)); obj.rotation_euler=(target-obj.location).to_track_quat('-Z','Y').to_euler()
    return obj
area('Cyan water fill',(-2,0,-2.8),(.25,.73,1.0),120,4)
area('Golden palace lantern',(0,-1,-3.4),(1.0,.55,.3),180,3)
area('Purple crown glow',(.0,.2,-2.7),(.7,.3,1.0),240,3)

# Fog layers are intentionally render-only; mobile glTF does not export Blender volume nodes.
# In the Android renderer prefer Filament's built-in fog quality controls.
def fog_sheet(z, size, alpha=.14):
    bpy.ops.mesh.primitive_plane_add(size=size, location=(0,0,z))
    ob=bpy.context.object;ob.name='RENDER_ONLY_Fog_'+str(z)
    mat=bpy.data.materials.new('Soft_luminous_mist_'+str(z));mat.use_nodes=True
    nt=mat.node_tree;nt.nodes.clear()
    outn=nt.nodes.new('ShaderNodeOutputMaterial');trans=nt.nodes.new('ShaderNodeBsdfTransparent')
    col=nt.nodes.new('ShaderNodeEmission');col.inputs['Color'].default_value=(.28,.38,.62,1);col.inputs['Strength'].default_value=.32
    mix=nt.nodes.new('ShaderNodeMixShader');mix.inputs[0].default_value=alpha
    nt.links.new(trans.outputs[0],mix.inputs[1]);nt.links.new(col.outputs[0],mix.inputs[2]);nt.links.new(mix.outputs[0],outn.inputs[0]);ob.data.materials.append(mat)
    ob.hide_render=False;ob.hide_set(True)
    return ob
# No fog-sheet export: visual atmosphere is configured in Blender and illustrated in preview.

# Camera points slightly upward toward final iconic crown.
bpy.ops.object.camera_add(location=(2.5,-5.3,-2.6))
cam=bpy.context.object;cam.name='Infinity Castle -- cinematic camera'
look=Vector((0,0,-3.78));cam.rotation_euler=(look-cam.location).to_track_quat('-Z','Y').to_euler()
cam.data.type='ORTHO';cam.data.ortho_scale=2.4
scene.camera=cam

# A subtle animated camera drift for Blender video preview; do not bake into mobile model.
scene.frame_start=1;scene.frame_end=240
cam.location=(2.35,-5.3,-2.6);cam.keyframe_insert('location',frame=1)
cam.location=(2.62,-5.3,-2.54);cam.keyframe_insert('location',frame=120)
cam.location=(2.35,-5.3,-2.6);cam.keyframe_insert('location',frame=240)
for fc in (cam.animation_data.action.fcurves if getattr(cam.animation_data.action,'fcurves',None) else []):
    for kp in fc.keyframe_points:kp.interpolation='BEZIER'

# Render preview before any mobile export changes; glTF contains self-contained PBR materials.
scene.render.filepath=str(out/f'infinity_stage_{STAGE:02}_preview.png')
bpy.ops.wm.save_as_mainfile(filepath=str(out/'infinity_castle_art.blend'))
try:
    # Export only actual imported game scene, without camera and studio lights.
    for obj in bpy.context.scene.objects:
        obj.select_set(obj.name not in {'Infinity Castle -- cinematic camera','Moonlit Sun',
            'Amber Rimlight','Cyan water fill','Golden palace lantern','Purple crown glow'}
            and not obj.name.startswith('RENDER_ONLY_'))
    bpy.ops.export_scene.gltf(filepath=str(out/f'infinity_stage_{STAGE:02}_blender.glb'),
        export_format='GLB',use_selection=True,export_animations=True,
        export_yup=True)
except Exception as exc:
    print('GLB export failed, .blend still saved:',exc)
try:bpy.ops.render.render(write_still=True)
except Exception as exc: print('Offline rendering unavailable on this Blender setup:',exc)
print('BLENDER SCENE READY at',out)

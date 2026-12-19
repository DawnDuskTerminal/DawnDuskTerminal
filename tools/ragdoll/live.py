from pathlib import Path
from game_test import dependencies, launch_test, parse_test_engine, program_args, vm_args
from placement import SCENES, resolve_side, local_scene
import tempfile, subprocess, sys, os, shutil
base=Path(__file__).resolve().parent
root=base.parents[1]; build=Path(os.environ.get('CHECK_OUT',root)).resolve()/'build'; dev=root/'src/ragdollDev'
argv=sys.argv[1:]
restricted='--restricted' in argv
motion='--motion' in argv
death='--death' in argv
argv=[a for a in argv if a not in ('--restricted','--motion','--death')]
md=build/'moddev' if restricted else root/'build/moddev'
if restricted:
 from audit import network_options
 if build==root/'build': raise ValueError('受限复测缺少独立构建目录。')
out_arg=next((a.split('=',1)[1] for a in argv if a.startswith('--out=')), None)
argv=[a for a in argv if not a.startswith('--out=')]
sides=[a.split('=',1)[1] for a in argv if a.startswith('--side=')]
argv=[a for a in argv if not a.startswith('--side=')]
test_backend=parse_test_engine(argv,'live.py')
if len(sides)>1 or (not test_backend and len(argv)>1): raise ValueError('每轮只能选择一个引擎和一个求解端。')
mode=argv[0]
engine=mode if mode in SCENES else None
if engine:
 side=resolve_side(engine, sides[0] if sides else None)
 if death:
  if not restricted or motion: raise ValueError('真实死亡场景要求独立受限轮次。')
 else:
  local_scene(engine, side)
elif sides or (restricted and mode != 'prepare') or motion or death or mode not in ('test','prepare','compile','contacts','drag'):
 raise ValueError(f'模式或求解端不符：{mode}')
out_root=Path(out_arg or os.environ.get('RAGDOLL_OUT') or root/'tmp/ragdoll').resolve()
out_root.mkdir(parents=True, exist_ok=True)
out=Path(tempfile.mkdtemp(prefix='live-',dir=out_root)); print(out,flush=True)
os.chdir(out); os.environ['TMPDIR']=str(out)
cache,twilight,extra=dependencies(md)
main=build/'classes/java/main'
# 使用独立的单一类目录，避免模组加载器优先选取未插桩的同名类。
classes=shutil.copytree(main,out/'classes')
folders=[classes,build/'resources/main',dev/'resources',build/'resources/ragdollDev']
for path in folders+extra: assert path.exists(),path
cp=lambda target: list(dict.fromkeys((md/f'{target}LegacyClasspath.txt').read_text().splitlines()+list(map(str,extra))))
src=[]
contacts=mode=='contacts'
drag=mode=='drag'
if engine or contacts or drag: mode='prepare'
if mode=='test':
 src=list((dev/'java').rglob('*.java'))
else:
 corpse=root/'src/main/java/com/dawnduskterminal/modules/creature/entity/RagdollCorpseEntity.java'
 probe=out/corpse.name
 marker='current = frame;'
 assert corpse.read_text().count(marker)==1
 probe.write_text(corpse.read_text().replace(marker, marker+'''
                Live.poses.println(frame.source()+","+level().getGameTime()+","+frame.encode().hashCode());
                Live.frames.println(frame.source()+"\\t"+level().getGameTime()+"\\t"+tickCount+"\\t"+frame.skeleton().id()+"\\t"+entityData.get(POSE)+"\\t"+frame.encode());'''))
 for name in ('Live.java','Driver.java'):
  (out/name).write_text((base/(name+'.inc')).read_text())
 src.extend([out/'Live.java',out/'Driver.java',probe])
compile_cp=cp('gameTestServer')+[str(main)]
if engine:
 (out/'route.txt').write_text(f'{engine} {side}')
 if death:
  from death import instrument
 elif motion:
  from motion import instrument
 else:
  from placement import instrument
 compile_cp.append(str(next(cache.glob('org.jetbrains/annotations/*/*/annotations-*.jar'))))
 src.extend(instrument(root,out,engine,side))
if contacts or drag:
 if drag:
  from drag_probe import instrument
 else:
  from contact_probe import instrument
 src.extend(instrument(root,out))
 # Jolt 的 API 只加入隔离编译路径，运行时仍由模组校验并加载内置依赖。
 api,=(build/'resources/main/META-INF/dawnduskterminal/jolt').glob('jolt-jni-Linux64-*[0-9].jar')
 compile_cp.append(str(api))
subprocess.run(['javac','-J-XX:-UsePerfData',f'-J-Djava.io.tmpdir={out}','-proc:none','-cp',':'.join(compile_cp),'-d',classes,*src],check=True,stderr=(out/'compile.log').open('w'))
if mode=='compile': sys.exit()
# 母体的相机与屏障相距 40 格，两个客户端都须能追踪远侧对照生物。
view=4 if death else 2
for name in (['gameTestServer'] if mode=='test' else ['server','client1','client2']):
 target='client' if name.startswith('client') else name
 runtime=[p for p in cp(target) if p!=str(twilight)]
 d=out/name; d.mkdir(); legacy=d/'legacy.txt'; legacy.write_text('\n'.join(runtime)+'\n')
 (d/"config").mkdir(); (d/"config/fml.toml").write_text("versionCheck = false\n")
 (d/"mods").mkdir(); (d/"mods"/twilight.name).symlink_to(twilight)
 args=vm_args(md,target,legacy,test_backend)
 args+='\n-XX:-UsePerfData\n-Djava.io.tmpdir='+str(d)+'\n'
 if not restricted and '-Dddt.ragdoll.serverDefault=true' not in args: args+='-Dddt.ragdoll.serverDefault=true\n'
 args+='-Dfml.modFolders='+':'.join('dawnduskterminal%%'+str(f) for f in folders)+'\n'
 if restricted: args+='\n'.join(network_options(os.environ['DDT_PORT']))+'\n'
 args+='-cp\n'+':'.join(runtime)+'\n'
 args+=program_args(md,target,name)
 (d/'launch.args').write_text(args)
 if mode=='test':
  launch_test(d,test_backend,48)
  continue
 if target=='client':
  (d/'options.txt').write_text(f'version:3955\nrenderDistance:{view}\nsimulationDistance:5\nenableVsync:false\nmaxFps:35\ngraphicsMode:0\nparticles:0\nrenderClouds:"false"\nforceUnicodeFont:false\nlang:en_us\nlastServer:\nskipMultiplayerWarning:true\nonboardAccessibility:false\npauseOnLostFocus:false\n')
  with (d/'launch.args').open('a') as f:f.write('--quickPlayMultiplayer\n127.0.0.1:25586\n--width\n480\n--height\n320\n')
 else:
  (d/'server.properties').write_text(f'server-ip=127.0.0.1\nserver-port=25586\nonline-mode=false\nenforce-secure-profile=false\nview-distance={view+1}\nsimulation-distance=3\nallow-flight=true\nlevel-type=minecraft:flat\ngenerate-structures=false\nspawn-animals=true\nspawn-monsters=false\nspawn-protection=0\ndifficulty=normal\n')
